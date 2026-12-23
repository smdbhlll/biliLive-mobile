use std::collections::{HashMap, VecDeque};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;
use std::time::Duration;

use futures_util::{SinkExt, StreamExt};
use once_cell::sync::Lazy;
use parking_lot::Mutex;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use tokio::sync::mpsc;
use tokio::task::JoinHandle;
use tokio_tungstenite::tungstenite::Message as WsMessage;

use crate::client::HTTP_CORE;
use crate::RUNTIME;

const MAX_QUEUE_EVENTS: usize = 2000;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StreamEvent {
    pub stream_id: u64,
    pub event_type: String,
    pub payload: Value,
}

struct ActiveStream {
    handle: JoinHandle<()>,
    events: Arc<Mutex<VecDeque<StreamEvent>>>,
    ws_cmd_tx: Option<mpsc::UnboundedSender<Vec<String>>>,
}

pub struct RealtimeManager {
    next_id: AtomicU64,
    streams: Mutex<HashMap<u64, ActiveStream>>,
}

pub static REALTIME: Lazy<RealtimeManager> = Lazy::new(RealtimeManager::new);

impl RealtimeManager {
    pub fn new() -> Self {
        Self {
            next_id: AtomicU64::new(1),
            streams: Mutex::new(HashMap::new()),
        }
    }

    pub fn start_sse(&self, path: String, extra_params: Vec<(String, String)>, reconnect: bool) -> u64 {
        let stream_id = self.next_id.fetch_add(1, Ordering::Relaxed);
        let events = Arc::new(Mutex::new(VecDeque::with_capacity(128)));
        let events_clone = Arc::clone(&events);
        let url = HTTP_CORE.sse_url(&path, &extra_params);

        let handle = RUNTIME.spawn(async move {
            run_sse_loop(stream_id, url, reconnect, events_clone).await;
        });

        self.streams.lock().insert(
            stream_id,
            ActiveStream {
                handle,
                events,
                ws_cmd_tx: None,
            },
        );
        stream_id
    }

    pub fn start_monitor_ws(&self, initial_ids: Vec<String>) -> u64 {
        let stream_id = self.next_id.fetch_add(1, Ordering::Relaxed);
        let events = Arc::new(Mutex::new(VecDeque::with_capacity(256)));
        let events_clone = Arc::clone(&events);
        let ws_url = HTTP_CORE.ws_monitor_url();
        let (tx, rx) = mpsc::unbounded_channel();

        let handle = RUNTIME.spawn(async move {
            run_monitor_ws_loop(stream_id, ws_url, initial_ids, rx, events_clone).await;
        });

        self.streams.lock().insert(
            stream_id,
            ActiveStream {
                handle,
                events,
                ws_cmd_tx: Some(tx),
            },
        );
        stream_id
    }

    pub fn update_monitor_ws_rooms(&self, stream_id: u64, room_ids: Vec<String>) -> bool {
        let guard = self.streams.lock();
        if let Some(stream) = guard.get(&stream_id) {
            if let Some(tx) = &stream.ws_cmd_tx {
                return tx.send(room_ids).is_ok();
            }
        }
        false
    }

    pub fn poll_events(&self, stream_id: u64, max_count: usize) -> Vec<StreamEvent> {
        let guard = self.streams.lock();
        if let Some(stream) = guard.get(&stream_id) {
            let mut q = stream.events.lock();
            let take = max_count.min(q.len());
            let mut out = Vec::with_capacity(take);
            for _ in 0..take {
                if let Some(ev) = q.pop_front() {
                    out.push(ev);
                }
            }
            return out;
        }
        Vec::new()
    }

    pub fn stop_stream(&self, stream_id: u64) {
        if let Some(active) = self.streams.lock().remove(&stream_id) {
            active.handle.abort();
        }
    }

    pub fn stop_all(&self) {
        let mut guard = self.streams.lock();
        for (_, active) in guard.drain() {
            active.handle.abort();
        }
    }
}

fn push_event(events: &Arc<Mutex<VecDeque<StreamEvent>>>, event: StreamEvent) {
    let mut q = events.lock();
    if q.len() >= MAX_QUEUE_EVENTS {
        q.pop_front();
    }
    q.push_back(event);
}

pub fn parse_sse_frames(buffer: &mut String) -> Vec<String> {
    let mut frames = Vec::new();
    let normalized = buffer.replace("\r\n", "\n");
    *buffer = normalized;
    while let Some(idx) = buffer.find("\n\n") {
        let block = buffer[..idx].to_string();
        buffer.drain(..idx + 2);
        let mut data_lines = Vec::new();
        for line in block.lines() {
            if let Some(rest) = line.strip_prefix("data:") {
                data_lines.push(rest.trim_start_matches(' '));
            }
        }
        if !data_lines.is_empty() {
            frames.push(data_lines.join("\n"));
        }
    }
    frames
}

async fn run_sse_loop(
    stream_id: u64,
    url: String,
    reconnect: bool,
    events: Arc<Mutex<VecDeque<StreamEvent>>>,
) {
    let client = reqwest::Client::builder()
        .connect_timeout(Duration::from_secs(10))
        .build()
        .unwrap_or_else(|_| HTTP_CORE.http_client());

    let mut backoff_secs = 1u64;

    loop {
        push_event(
            &events,
            StreamEvent {
                stream_id,
                event_type: "connecting".to_string(),
                payload: json!({ "url": url }),
            },
        );

        let resp_res = client
            .get(&url)
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .send()
            .await;

        match resp_res {
            Ok(resp) => {
                let status = resp.status().as_u16();
                if status == 401 {
                    push_event(
                        &events,
                        StreamEvent {
                            stream_id,
                            event_type: "unauthorized".to_string(),
                            payload: json!({ "status": 401 }),
                        },
                    );
                    return;
                }
                if !resp.status().is_success() {
                    push_event(
                        &events,
                        StreamEvent {
                            stream_id,
                            event_type: "error".to_string(),
                            payload: json!({ "status": status, "message": format!("HTTP {}", status) }),
                        },
                    );
                } else {
                    backoff_secs = 1;
                    push_event(
                        &events,
                        StreamEvent {
                            stream_id,
                            event_type: "open".to_string(),
                            payload: json!({}),
                        },
                    );

                    let mut buffer = String::new();
                    let mut stream = resp.bytes_stream();
                    while let Some(chunk) = stream.next().await {
                        match chunk {
                            Ok(bytes) => {
                                let text = String::from_utf8_lossy(&bytes);
                                buffer.push_str(&text);
                                for data in parse_sse_frames(&mut buffer) {
                                    let parsed = serde_json::from_str::<Value>(&data)
                                        .unwrap_or_else(|_| Value::String(data));
                                    let is_terminal = parsed
                                        .get("type")
                                        .and_then(|v| v.as_str())
                                        .map(|t| t == "complete")
                                        .unwrap_or(false);
                                    push_event(
                                        &events,
                                        StreamEvent {
                                            stream_id,
                                            event_type: "message".to_string(),
                                            payload: parsed,
                                        },
                                    );
                                    if is_terminal && !reconnect {
                                        push_event(
                                            &events,
                                            StreamEvent {
                                                stream_id,
                                                event_type: "closed".to_string(),
                                                payload: json!({}),
                                            },
                                        );
                                        return;
                                    }
                                }
                            }
                            Err(e) => {
                                push_event(
                                    &events,
                                    StreamEvent {
                                        stream_id,
                                        event_type: "error".to_string(),
                                        payload: json!({ "message": e.to_string() }),
                                    },
                                );
                                break;
                            }
                        }
                    }
                }
            }
            Err(e) => {
                push_event(
                    &events,
                    StreamEvent {
                        stream_id,
                        event_type: "error".to_string(),
                        payload: json!({ "message": e.to_string() }),
                    },
                );
            }
        }

        if !reconnect {
            push_event(
                &events,
                StreamEvent {
                    stream_id,
                    event_type: "closed".to_string(),
                    payload: json!({}),
                },
            );
            return;
        }

        tokio::time::sleep(Duration::from_secs(backoff_secs)).await;
        backoff_secs = (backoff_secs * 2).min(30);
    }
}

async fn run_monitor_ws_loop(
    stream_id: u64,
    ws_url: String,
    initial_ids: Vec<String>,
    mut cmd_rx: mpsc::UnboundedReceiver<Vec<String>>,
    events: Arc<Mutex<VecDeque<StreamEvent>>>,
) {
    let mut current_ids = initial_ids;
    let mut backoff_secs = 1u64;

    loop {
        while let Ok(latest) = cmd_rx.try_recv() {
            current_ids = latest;
        }

        push_event(
            &events,
            StreamEvent {
                stream_id,
                event_type: "connecting".to_string(),
                payload: json!({ "ids": current_ids }),
            },
        );

        match tokio_tungstenite::connect_async(&ws_url).await {
            Ok((ws_stream, _)) => {
                backoff_secs = 1;
                push_event(
                    &events,
                    StreamEvent {
                        stream_id,
                        event_type: "open".to_string(),
                        payload: json!({}),
                    },
                );

                let (mut write, mut read) = ws_stream.split();
                let sub_msg = json!({ "type": "set_rooms", "ids": current_ids }).to_string();
                let _ = write.send(WsMessage::Text(sub_msg)).await;

                let mut unauthorized = false;

                loop {
                    tokio::select! {
                        maybe_ids = cmd_rx.recv() => {
                            match maybe_ids {
                                Some(ids) => {
                                    current_ids = ids;
                                    let msg = json!({ "type": "set_rooms", "ids": current_ids }).to_string();
                                    if write.send(WsMessage::Text(msg)).await.is_err() {
                                        break;
                                    }
                                }
                                None => return,
                            }
                        }
                        maybe_frame = read.next() => {
                            match maybe_frame {
                                Some(Ok(WsMessage::Text(text))) => {
                                    let parsed = serde_json::from_str::<Value>(&text)
                                        .unwrap_or_else(|_| Value::String(text));
                                    push_event(
                                        &events,
                                        StreamEvent {
                                            stream_id,
                                            event_type: "message".to_string(),
                                            payload: parsed,
                                        },
                                    );
                                }
                                Some(Ok(WsMessage::Ping(p))) => {
                                    let _ = write.send(WsMessage::Pong(p)).await;
                                }
                                Some(Ok(WsMessage::Close(frame))) => {
                                    let code = frame.as_ref().map(|f| u16::from(f.code)).unwrap_or(1000);
                                    if code == 1008 {
                                        unauthorized = true;
                                        push_event(
                                            &events,
                                            StreamEvent {
                                                stream_id,
                                                event_type: "unauthorized".to_string(),
                                                payload: json!({ "code": code }),
                                            },
                                        );
                                    }
                                    break;
                                }
                                Some(Err(e)) => {
                                    push_event(
                                        &events,
                                        StreamEvent {
                                            stream_id,
                                            event_type: "error".to_string(),
                                            payload: json!({ "message": e.to_string() }),
                                        },
                                    );
                                    break;
                                }
                                None => break,
                                _ => {}
                            }
                        }
                    }
                }

                if unauthorized {
                    return;
                }
            }
            Err(e) => {
                push_event(
                    &events,
                    StreamEvent {
                        stream_id,
                        event_type: "error".to_string(),
                        payload: json!({ "message": e.to_string() }),
                    },
                );
            }
        }

        tokio::time::sleep(Duration::from_secs(backoff_secs)).await;
        backoff_secs = (backoff_secs * 2).min(30);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_sse_frames() {
        let mut buf = "data: {\"num\": 3}\n\ndata: line1\ndata: line2\n\ndata: partial".to_string();
        let frames = parse_sse_frames(&mut buf);
        assert_eq!(frames.len(), 2);
        assert_eq!(frames[0], "{\"num\": 3}");
        assert_eq!(frames[1], "line1\nline2");
        assert_eq!(buf, "data: partial");
    }
}
