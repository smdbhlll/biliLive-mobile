use std::collections::HashMap;
use std::path::Path;
use std::time::Duration;

use anyhow::{anyhow, Result};
use futures_util::StreamExt;
use hmac::{Hmac, Mac};
use once_cell::sync::Lazy;
use parking_lot::RwLock;
use percent_encoding::{utf8_percent_encode, NON_ALPHANUMERIC};
use reqwest::header::{HeaderMap, HeaderValue, AUTHORIZATION, CONTENT_TYPE};
use reqwest::{Client, Method};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use tokio::io::AsyncWriteExt;

type HmacSha256 = Hmac<Sha256>;

const COOKIE_HMAC_SECRET: &str = "r96gkr8ahc34fsrewr34";

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ClientConfig {
    pub base_url: String,
    pub pass_key: String,
}

impl Default for ClientConfig {
    fn default() -> Self {
        Self {
            base_url: "http://127.0.0.1:18010".to_string(),
            pass_key: String::new(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ApiEnvelope {
    pub ok: bool,
    pub status: u16,
    pub data: Value,
    pub raw_text: Option<String>,
    pub error: Option<String>,
}

pub struct BiliLiveHttpCore {
    config: RwLock<ClientConfig>,
    http: Client,
}

pub static HTTP_CORE: Lazy<BiliLiveHttpCore> = Lazy::new(BiliLiveHttpCore::new);

impl BiliLiveHttpCore {
    pub fn new() -> Self {
        let http = Client::builder()
            .connect_timeout(Duration::from_secs(10))
            .timeout(Duration::from_secs(60))
            .pool_max_idle_per_host(8)
            .build()
            .expect("Failed to initialize reqwest Client");
        Self {
            config: RwLock::new(ClientConfig::default()),
            http,
        }
    }

    pub fn http_client(&self) -> Client {
        self.http.clone()
    }

    pub fn set_config(&self, base_url: String, pass_key: String) {
        let normalized = normalize_base_url(&base_url);
        let mut guard = self.config.write();
        guard.base_url = normalized;
        guard.pass_key = pass_key;
    }

    pub fn get_config(&self) -> ClientConfig {
        self.config.read().clone()
    }

    pub fn build_url(&self, path: &str, query: Option<&HashMap<String, String>>) -> Result<String> {
        let cfg = self.get_config();
        build_full_url(&cfg.base_url, path, query)
    }

    pub fn video_stream_url(&self, video_id: &str) -> String {
        let cfg = self.get_config();
        format!("{}/common/video/{}", cfg.base_url, encode_component(video_id))
    }

    pub fn bili_hls_url(&self, recorder_id: &str) -> String {
        let cfg = self.get_config();
        format!(
            "{}/bili/stream?id={}",
            cfg.base_url,
            encode_component(recorder_id)
        )
    }

    pub fn cover_url(&self, filename_or_path: &str) -> String {
        if filename_or_path.starts_with("http://") || filename_or_path.starts_with("https://") {
            return filename_or_path.to_string();
        }
        let cfg = self.get_config();
        if filename_or_path.starts_with("/assets/cover/") {
            format!("{}{}", cfg.base_url, filename_or_path)
        } else {
            format!(
                "{}/assets/cover/{}",
                cfg.base_url,
                encode_component(filename_or_path)
            )
        }
    }

    pub fn download_url(&self, file_id: &str) -> String {
        let cfg = self.get_config();
        format!("{}/assets/download/{}", cfg.base_url, encode_component(file_id))
    }

    pub fn sse_url(&self, path: &str, extra_params: &[(String, String)]) -> String {
        let cfg = self.get_config();
        let mut params = Vec::with_capacity(extra_params.len() + 1);
        if !cfg.pass_key.is_empty() {
            params.push(format!("auth={}", encode_component(&cfg.pass_key)));
        }
        for (k, v) in extra_params {
            params.push(format!("{}={}", encode_component(k), encode_component(v)));
        }
        let clean_path = if path.starts_with('/') {
            path.to_string()
        } else {
            format!("/{}", path)
        };
        if params.is_empty() {
            format!("{}{}", cfg.base_url, clean_path)
        } else {
            format!("{}{}?{}", cfg.base_url, clean_path, params.join("&"))
        }
    }

    pub fn ws_monitor_url(&self) -> String {
        let cfg = self.get_config();
        let ws_base = if let Some(rest) = cfg.base_url.strip_prefix("https://") {
            format!("wss://{}", rest)
        } else if let Some(rest) = cfg.base_url.strip_prefix("http://") {
            format!("ws://{}", rest)
        } else {
            format!("ws://{}", cfg.base_url)
        };
        if cfg.pass_key.is_empty() {
            format!("{}/recorder/ws/monitor-danma", ws_base)
        } else {
            format!(
                "{}/recorder/ws/monitor-danma?auth={}",
                ws_base,
                encode_component(&cfg.pass_key)
            )
        }
    }

    pub async fn test_connection(&self, base_url: &str, pass_key: &str) -> ApiEnvelope {
        let normalized = normalize_base_url(base_url);
        let url = format!("{}/common/version", normalized);
        let mut headers = HeaderMap::new();
        if !pass_key.is_empty() {
            if let Ok(val) = HeaderValue::from_str(pass_key) {
                headers.insert(AUTHORIZATION, val);
            }
        }
        match self.http.get(&url).headers(headers).send().await {
            Ok(resp) => parse_response(resp).await,
            Err(e) => ApiEnvelope {
                ok: false,
                status: 0,
                data: Value::Null,
                raw_text: None,
                error: Some(e.to_string()),
            },
        }
    }

    pub async fn request(
        &self,
        method: &str,
        path: &str,
        query_json: Option<&str>,
        body_json: Option<&str>,
    ) -> ApiEnvelope {
        let cfg = self.get_config();
        let parsed_method = match Method::from_bytes(method.trim().to_uppercase().as_bytes()) {
            Ok(m) => m,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status: 0,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(format!("Invalid HTTP method: {}", e)),
                };
            }
        };

        let query_map: Option<HashMap<String, String>> = match query_json {
            Some(q) if !q.trim().is_empty() && q.trim() != "null" => {
                match serde_json::from_str::<HashMap<String, Value>>(q) {
                    Ok(map) => {
                        let mut str_map = HashMap::new();
                        for (k, v) in map {
                            match v {
                                Value::Null => {}
                                Value::String(s) => {
                                    str_map.insert(k, s);
                                }
                                other => {
                                    str_map.insert(k, other.to_string());
                                }
                            }
                        }
                        Some(str_map)
                    }
                    Err(e) => {
                        return ApiEnvelope {
                            ok: false,
                            status: 0,
                            data: Value::Null,
                            raw_text: None,
                            error: Some(format!("Invalid query JSON: {}", e)),
                        };
                    }
                }
            }
            _ => None,
        };

        let full_url = match build_full_url(&cfg.base_url, path, query_map.as_ref()) {
            Ok(u) => u,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status: 0,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(e.to_string()),
                };
            }
        };

        let mut headers = HeaderMap::new();
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        if !cfg.pass_key.is_empty() {
            if let Ok(val) = HeaderValue::from_str(&cfg.pass_key) {
                headers.insert(AUTHORIZATION, val);
            }
        }

        let mut req = self.http.request(parsed_method, &full_url).headers(headers);
        if let Some(body) = body_json {
            if !body.trim().is_empty() && body.trim() != "null" {
                req = req.body(body.to_string());
            }
        }

        match req.send().await {
            Ok(resp) => parse_response(resp).await,
            Err(e) => ApiEnvelope {
                ok: false,
                status: 0,
                data: Value::Null,
                raw_text: None,
                error: Some(e.to_string()),
            },
        }
    }

    pub async fn upload_multipart(
        &self,
        path: &str,
        field_name: &str,
        file_path: &str,
        file_name: &str,
    ) -> ApiEnvelope {
        let cfg = self.get_config();
        let full_url = match build_full_url(&cfg.base_url, path, None) {
            Ok(u) => u,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status: 0,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(e.to_string()),
                };
            }
        };

        let bytes = match tokio::fs::read(file_path).await {
            Ok(b) => b,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status: 0,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(format!("Failed to read file {}: {}", file_path, e)),
                };
            }
        };

        let resolved_name = if file_name.is_empty() {
            Path::new(file_path)
                .file_name()
                .and_then(|s| s.to_str())
                .unwrap_or("upload.bin")
                .to_string()
        } else {
            file_name.to_string()
        };

        let part = reqwest::multipart::Part::bytes(bytes).file_name(resolved_name);
        let form = reqwest::multipart::Form::new().part(field_name.to_string(), part);

        let mut headers = HeaderMap::new();
        if !cfg.pass_key.is_empty() {
            if let Ok(val) = HeaderValue::from_str(&cfg.pass_key) {
                headers.insert(AUTHORIZATION, val);
            }
        }

        match self.http.post(&full_url).headers(headers).multipart(form).send().await {
            Ok(resp) => parse_response(resp).await,
            Err(e) => ApiEnvelope {
                ok: false,
                status: 0,
                data: Value::Null,
                raw_text: None,
                error: Some(e.to_string()),
            },
        }
    }

    pub async fn download_to_file(&self, path_or_url: &str, dest_path: &str) -> ApiEnvelope {
        let cfg = self.get_config();
        let full_url = if path_or_url.starts_with("http://") || path_or_url.starts_with("https://") {
            path_or_url.to_string()
        } else {
            match build_full_url(&cfg.base_url, path_or_url, None) {
                Ok(u) => u,
                Err(e) => {
                    return ApiEnvelope {
                        ok: false,
                        status: 0,
                        data: Value::Null,
                        raw_text: None,
                        error: Some(e.to_string()),
                    };
                }
            }
        };

        let mut headers = HeaderMap::new();
        if !cfg.pass_key.is_empty() {
            if let Ok(val) = HeaderValue::from_str(&cfg.pass_key) {
                headers.insert(AUTHORIZATION, val);
            }
        }

        let resp = match self.http.get(&full_url).headers(headers).send().await {
            Ok(r) => r,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status: 0,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(e.to_string()),
                };
            }
        };

        let status = resp.status().as_u16();
        if !resp.status().is_success() {
            let err_text = resp.text().await.unwrap_or_default();
            return ApiEnvelope {
                ok: false,
                status,
                data: Value::Null,
                raw_text: Some(err_text.clone()),
                error: Some(err_text),
            };
        }

        if let Some(parent) = Path::new(dest_path).parent() {
            let _ = tokio::fs::create_dir_all(parent).await;
        }

        let mut file = match tokio::fs::File::create(dest_path).await {
            Ok(f) => f,
            Err(e) => {
                return ApiEnvelope {
                    ok: false,
                    status,
                    data: Value::Null,
                    raw_text: None,
                    error: Some(format!("Failed to create {}: {}", dest_path, e)),
                };
            }
        };

        let mut written: u64 = 0;
        let mut stream = resp.bytes_stream();
        while let Some(chunk) = stream.next().await {
            match chunk {
                Ok(bytes) => {
                    if let Err(e) = file.write_all(&bytes).await {
                        return ApiEnvelope {
                            ok: false,
                            status,
                            data: Value::Null,
                            raw_text: None,
                            error: Some(e.to_string()),
                        };
                    }
                    written += bytes.len() as u64;
                }
                Err(e) => {
                    return ApiEnvelope {
                        ok: false,
                        status,
                        data: Value::Null,
                        raw_text: None,
                        error: Some(e.to_string()),
                    };
                }
            }
        }
        let _ = file.flush().await;

        ApiEnvelope {
            ok: true,
            status,
            data: json!({ "path": dest_path, "bytes": written }),
            raw_text: None,
            error: None,
        }
    }
}

async fn parse_response(resp: reqwest::Response) -> ApiEnvelope {
    let status = resp.status().as_u16();
    let ok = resp.status().is_success();
    let text = match resp.text().await {
        Ok(t) => t,
        Err(e) => {
            return ApiEnvelope {
                ok: false,
                status,
                data: Value::Null,
                raw_text: None,
                error: Some(e.to_string()),
            };
        }
    };

    if ok {
        let data = serde_json::from_str::<Value>(&text)
            .unwrap_or_else(|_| Value::String(text.clone()));
        ApiEnvelope {
            ok: true,
            status,
            data,
            raw_text: Some(text),
            error: None,
        }
    } else {
        let data = serde_json::from_str::<Value>(&text).unwrap_or(Value::Null);
        let err_msg = if text.is_empty() {
            format!("HTTP {}", status)
        } else {
            text.clone()
        };
        ApiEnvelope {
            ok: false,
            status,
            data,
            raw_text: Some(text),
            error: Some(err_msg),
        }
    }
}

pub fn normalize_base_url(input: &str) -> String {
    let trimmed = input.trim().trim_end_matches('/');
    if trimmed.is_empty() {
        return "http://127.0.0.1:18010".to_string();
    }
    if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
        trimmed.to_string()
    } else {
        format!("http://{}", trimmed)
    }
}

pub fn encode_component(input: &str) -> String {
    utf8_percent_encode(input, NON_ALPHANUMERIC).to_string()
}

pub fn build_full_url(
    base_url: &str,
    path: &str,
    query: Option<&HashMap<String, String>>,
) -> Result<String> {
    let normalized = normalize_base_url(base_url);
    let clean_path = if path.starts_with('/') {
        path.to_string()
    } else {
        format!("/{}", path)
    };
    let mut url = url::Url::parse(&format!("{}{}", normalized, clean_path))
        .map_err(|e| anyhow!("URL parse error: {}", e))?;
    if let Some(params) = query {
        let mut pairs = url.query_pairs_mut();
        let mut keys: Vec<&String> = params.keys().collect();
        keys.sort();
        for k in keys {
            if let Some(v) = params.get(k) {
                pairs.append_pair(k, v);
            }
        }
    }
    Ok(url.to_string())
}

/// Computes HMAC-SHA256("${uid}${timestamp}", "r96gkr8ahc34fsrewr34") hex digest
/// required by `POST /user/get_cookie`.
pub fn sign_cookie_request(uid: i64, timestamp: i64) -> String {
    let payload = format!("{}{}", uid, timestamp);
    let mut mac =
        HmacSha256::new_from_slice(COOKIE_HMAC_SECRET.as_bytes()).expect("HMAC accepts any key");
    mac.update(payload.as_bytes());
    hex::encode(mac.finalize().into_bytes())
}

/// Computes SHA-256 hex digest (used for AList password hashing in SyncSetting).
pub fn sha256_hex(input: &str) -> String {
    let mut hasher = Sha256::new();
    hasher.update(input.as_bytes());
    hex::encode(hasher.finalize())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_normalize_base_url() {
        assert_eq!(normalize_base_url("192.168.1.10:18010/"), "http://192.168.1.10:18010");
        assert_eq!(normalize_base_url("https://live.example.com///"), "https://live.example.com");
        assert_eq!(normalize_base_url("  "), "http://127.0.0.1:18010");
    }

    #[test]
    fn test_build_full_url_with_query() {
        let mut q = HashMap::new();
        q.insert("platform".to_string(), "Bilibili".to_string());
        q.insert("page".to_string(), "1".to_string());
        let url = build_full_url("http://127.0.0.1:18010", "/recorder/list", Some(&q)).unwrap();
        assert_eq!(url, "http://127.0.0.1:18010/recorder/list?page=1&platform=Bilibili");
    }

    #[test]
    fn test_cookie_hmac_signature() {
        let sig = sign_cookie_request(123456, 1700000000);
        assert_eq!(sig.len(), 64);
        // Deterministic verification
        assert_eq!(sig, sign_cookie_request(123456, 1700000000));
        assert_ne!(sig, sign_cookie_request(123456, 1700000001));
    }

    #[test]
    fn test_ws_and_sse_urls() {
        let core = BiliLiveHttpCore::new();
        core.set_config("https://demo.local:18010/".to_string(), "my key".to_string());
        assert_eq!(
            core.ws_monitor_url(),
            "wss://demo.local:18010/recorder/ws/monitor-danma?auth=my%20key"
        );
        assert_eq!(
            core.sse_url("/sse/recorder/danma", &[("id".into(), "rec-1".into())]),
            "https://demo.local:18010/sse/recorder/danma?auth=my%20key&id=rec%2D1"
        );
    }
}
