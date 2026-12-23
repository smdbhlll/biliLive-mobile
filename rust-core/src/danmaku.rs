use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
pub struct DanmakuMetadata {
    pub video_start_time: Option<i64>,
    pub streamer: Option<String>,
    pub room_id: Option<String>,
    pub live_title: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DanmakuComment {
    pub time: f64,
    pub mode: i32,
    pub font_size: i32,
    pub color: u32,
    pub timestamp: i64,
    pub user: String,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SuperChatItem {
    pub time: f64,
    pub user: String,
    pub price: f64,
    pub text: String,
    pub duration: f64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GiftItem {
    pub time: f64,
    pub user: String,
    pub gift_name: String,
    pub count: i32,
    pub price: f64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GuardItem {
    pub time: f64,
    pub user: String,
    pub guard_level: i32,
    pub gift_name: String,
    pub price: f64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ParsedDanmakuResult {
    pub metadata: DanmakuMetadata,
    pub danmu: Vec<DanmakuComment>,
    pub sc: Vec<SuperChatItem>,
    pub gift: Vec<GiftItem>,
    pub guard: Vec<GuardItem>,
    pub heatmap: Vec<u32>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct SrtCue {
    pub id: usize,
    pub start_time: f64,
    pub end_time: f64,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SegmentSubtitleOverride {
    pub start: f64,
    pub end: f64,
    pub cues: Vec<SrtCue>,
}

/// Fast Rust XML Danmaku parser compatible with Bilibili / BililiveRecorder / blrec XML files.
pub fn parse_danmaku_xml(xml: &str) -> ParsedDanmakuResult {
    let mut metadata = DanmakuMetadata::default();
    let mut danmu = Vec::new();
    let mut sc = Vec::new();
    let mut gift = Vec::new();
    let mut guard = Vec::new();

    // Parse BililiveRecorderRecordInfo metadata if present
    if let Some(pos) = xml.find("<BililiveRecorderRecordInfo") {
        if let Some(end) = xml[pos..].find("/>").or_else(|| xml[pos..].find('>')) {
            let tag = &xml[pos..pos + end];
            metadata.room_id = extract_attr(tag, "roomid");
            metadata.streamer = extract_attr(tag, "name");
            metadata.live_title = extract_attr(tag, "title");
            if let Some(st) = extract_attr(tag, "start_time") {
                if let Ok(dt) = chrono::DateTime::parse_from_rfc3339(&st) {
                    metadata.video_start_time = Some(dt.timestamp_millis());
                } else if let Ok(ts) = st.parse::<i64>() {
                    metadata.video_start_time = Some(ts);
                }
            }
        }
    }

    let bytes = xml.as_bytes();
    let mut i = 0usize;
    while i < bytes.len() {
        if bytes[i] == b'<' {
            if xml[i..].starts_with("<d ") {
                if let Some((attrs, body, next_idx)) = read_element(xml, i, "d") {
                    if let Some(p_attr) = extract_attr(attrs, "p") {
                        let parts: Vec<&str> = p_attr.split(',').collect();
                        if parts.len() >= 4 {
                            let time = parts[0].parse::<f64>().unwrap_or(0.0);
                            let mode = parts[1].parse::<i32>().unwrap_or(1);
                            let font_size = parts[2].parse::<i32>().unwrap_or(25);
                            let color = parts[3].parse::<u32>().unwrap_or(0xFFFFFF);
                            let timestamp = parts
                                .get(4)
                                .and_then(|s| s.parse::<i64>().ok())
                                .unwrap_or(0);
                            let user = extract_attr(attrs, "user").unwrap_or_default();
                            danmu.push(DanmakuComment {
                                time,
                                mode,
                                font_size,
                                color,
                                timestamp,
                                user: unescape_xml(&user),
                                text: unescape_xml(body),
                            });
                        }
                    }
                    i = next_idx;
                    continue;
                }
            } else if xml[i..].starts_with("<sc ") {
                if let Some((attrs, body, next_idx)) = read_element(xml, i, "sc") {
                    let time = extract_attr(attrs, "ts")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0);
                    let user = extract_attr(attrs, "user").unwrap_or_default();
                    let price = extract_attr(attrs, "price")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0);
                    let duration = extract_attr(attrs, "time")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(30.0);
                    sc.push(SuperChatItem {
                        time,
                        user: unescape_xml(&user),
                        price,
                        text: unescape_xml(body),
                        duration,
                    });
                    i = next_idx;
                    continue;
                }
            } else if xml[i..].starts_with("<gift ") {
                if let Some((attrs, _, next_idx)) = read_element(xml, i, "gift") {
                    let time = extract_attr(attrs, "ts")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0);
                    let user = extract_attr(attrs, "user").unwrap_or_default();
                    let gift_name = extract_attr(attrs, "giftname").unwrap_or_default();
                    let count = extract_attr(attrs, "giftcount")
                        .and_then(|s| s.parse::<i32>().ok())
                        .unwrap_or(1);
                    let price = extract_attr(attrs, "price")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0)
                        / 1000.0;
                    gift.push(GiftItem {
                        time,
                        user: unescape_xml(&user),
                        gift_name: unescape_xml(&gift_name),
                        count,
                        price,
                    });
                    i = next_idx;
                    continue;
                }
            } else if xml[i..].starts_with("<guard ") {
                if let Some((attrs, _, next_idx)) = read_element(xml, i, "guard") {
                    let time = extract_attr(attrs, "ts")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0);
                    let user = extract_attr(attrs, "user").unwrap_or_default();
                    let guard_level = extract_attr(attrs, "level")
                        .and_then(|s| s.parse::<i32>().ok())
                        .unwrap_or(3);
                    let gift_name = extract_attr(attrs, "giftname").unwrap_or_else(|| "舰长".into());
                    let price = extract_attr(attrs, "price")
                        .and_then(|s| s.parse::<f64>().ok())
                        .unwrap_or(0.0)
                        / 1000.0;
                    guard.push(GuardItem {
                        time,
                        user: unescape_xml(&user),
                        guard_level,
                        gift_name: unescape_xml(&gift_name),
                        price,
                    });
                    i = next_idx;
                    continue;
                }
            }
        }
        i += 1;
    }

    let max_time = danmu
        .iter()
        .map(|d| d.time)
        .fold(0.0_f64, f64::max)
        .max(sc.iter().map(|s| s.time).fold(0.0_f64, f64::max));

    let heatmap = compute_heatmap(&danmu, max_time, 60);

    ParsedDanmakuResult {
        metadata,
        danmu,
        sc,
        gift,
        guard,
        heatmap,
    }
}

pub fn compute_heatmap(danmu: &[DanmakuComment], max_time: f64, buckets: usize) -> Vec<u32> {
    if buckets == 0 || max_time <= 0.0 || danmu.is_empty() {
        return vec![0; buckets];
    }
    let mut counts = vec![0u32; buckets];
    let step = max_time / buckets as f64;
    for item in danmu {
        let idx = ((item.time / step) as usize).min(buckets - 1);
        counts[idx] += 1;
    }
    counts
}

fn read_element<'a>(xml: &'a str, start: usize, tag_name: &str) -> Option<(&'a str, &'a str, usize)> {
    let open_end_rel = xml[start..].find('>')?;
    let open_end = start + open_end_rel;
    let attrs = &xml[start + tag_name.len() + 1..open_end];
    if attrs.ends_with('/') {
        return Some((&attrs[..attrs.len() - 1], "", open_end + 1));
    }
    let close_tag = format!("</{}>", tag_name);
    let close_rel = xml[open_end + 1..].find(&close_tag)?;
    let body = &xml[open_end + 1..open_end + 1 + close_rel];
    Some((attrs, body, open_end + 1 + close_rel + close_tag.len()))
}

fn extract_attr(attrs: &str, name: &str) -> Option<String> {
    let double_pat = format!("{}=\"", name);
    if let Some(pos) = attrs.find(&double_pat) {
        let rest = &attrs[pos + double_pat.len()..];
        if let Some(end) = rest.find('"') {
            return Some(rest[..end].to_string());
        }
    }
    let single_pat = format!("{}='", name);
    if let Some(pos) = attrs.find(&single_pat) {
        let rest = &attrs[pos + single_pat.len()..];
        if let Some(end) = rest.find('\'') {
            return Some(rest[..end].to_string());
        }
    }
    None
}

fn unescape_xml(s: &str) -> String {
    s.replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}

/// Parses standard SRT subtitle content into structured cues.
pub fn parse_srt(srt: &str) -> Vec<SrtCue> {
    let normalized = srt.replace("\r\n", "\n");
    let mut cues = Vec::new();
    for block in normalized.split("\n\n") {
        let lines: Vec<&str> = block
            .lines()
            .map(|l| l.trim())
            .filter(|l| !l.is_empty())
            .collect();
        if lines.len() < 2 {
            continue;
        }
        let time_idx = if lines[0].contains("-->") { 0 } else { 1 };
        if time_idx >= lines.len() || !lines[time_idx].contains("-->") {
            continue;
        }
        let mut parts = lines[time_idx].split("-->");
        let start = parts.next().map(parse_srt_time).unwrap_or(0.0);
        let end = parts.next().map(parse_srt_time).unwrap_or(start);
        let text = lines[time_idx + 1..].join("\n");
        cues.push(SrtCue {
            id: cues.len() + 1,
            start_time: start,
            end_time: end,
            text,
        });
    }
    cues
}

pub fn serialize_srt(cues: &[SrtCue]) -> String {
    cues.iter()
        .enumerate()
        .map(|(idx, cue)| {
            format!(
                "{}\n{} --> {}\n{}",
                idx + 1,
                format_srt_time(cue.start_time),
                format_srt_time(cue.end_time),
                cue.text
            )
        })
        .collect::<Vec<_>>()
        .join("\n\n")
}

/// Merges global SRT cues with segment-specific overrides by clipping overlapping global cues.
/// Port of `useSubtitles.getCombinedForSegments()`.
pub fn merge_subtitles(global_cues: &[SrtCue], overrides: &[SegmentSubtitleOverride]) -> Vec<SrtCue> {
    let mut result = Vec::new();
    for cue in global_cues {
        let mut fragments = vec![(cue.start_time, cue.end_time)];
        for ov in overrides {
            let mut next_fragments = Vec::new();
            for (s, e) in fragments {
                if e <= ov.start || s >= ov.end {
                    next_fragments.push((s, e));
                } else {
                    if s < ov.start {
                        next_fragments.push((s, ov.start));
                    }
                    if e > ov.end {
                        next_fragments.push((ov.end, e));
                    }
                }
            }
            fragments = next_fragments;
        }
        for (s, e) in fragments {
            if e - s > 0.05 {
                result.push(SrtCue {
                    id: 0,
                    start_time: s,
                    end_time: e,
                    text: cue.text.clone(),
                });
            }
        }
    }

    for ov in overrides {
        for cue in &ov.cues {
            result.push(cue.clone());
        }
    }

    result.sort_by(|a, b| {
        a.start_time
            .partial_cmp(&b.start_time)
            .unwrap_or(std::cmp::Ordering::Equal)
    });
    for (idx, cue) in result.iter_mut().enumerate() {
        cue.id = idx + 1;
    }
    result
}

fn parse_srt_time(raw: &str) -> f64 {
    let cleaned = raw.trim().replace(',', ".");
    let parts: Vec<&str> = cleaned.split(':').collect();
    if parts.len() != 3 {
        return 0.0;
    }
    let h = parts[0].parse::<f64>().unwrap_or(0.0);
    let m = parts[1].parse::<f64>().unwrap_or(0.0);
    let s = parts[2].parse::<f64>().unwrap_or(0.0);
    h * 3600.0 + m * 60.0 + s
}

fn format_srt_time(seconds: f64) -> String {
    let total_ms = (seconds.max(0.0) * 1000.0).round() as u64;
    let ms = total_ms % 1000;
    let total_s = total_ms / 1000;
    let s = total_s % 60;
    let m = (total_s / 60) % 60;
    let h = total_s / 3600;
    format!("{:02}:{:02}:{:02},{:03}", h, m, s, ms)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_danmaku_xml() {
        let xml = r#"<?xml version="1.0" encoding="utf-8"?>
<i>
<BililiveRecorderRecordInfo roomid="21452505" name="测试主播" title="今晚歌回" start_time="2026-12-23T12:00:00Z" />
<d p="12.5,1,25,16777215,1700000012,0,abc,0" user="观众A">好听！&amp;加油</d>
<sc ts="30.0" user="老板B" price="50" time="60">点一首歌</sc>
<gift ts="45.2" user="观众C" giftname="小花花" giftcount="3" price="300" />
<guard ts="55.0" user="舰长D" level="3" giftname="舰长" price="198000" />
</i>"#;
        let parsed = parse_danmaku_xml(xml);
        assert_eq!(parsed.metadata.room_id.as_deref(), Some("21452505"));
        assert_eq!(parsed.metadata.streamer.as_deref(), Some("测试主播"));
        assert_eq!(parsed.danmu.len(), 1);
        assert_eq!(parsed.danmu[0].text, "好听！&加油");
        assert_eq!(parsed.sc.len(), 1);
        assert_eq!(parsed.sc[0].price, 50.0);
        assert_eq!(parsed.gift.len(), 1);
        assert_eq!(parsed.guard.len(), 1);
        assert_eq!(parsed.guard[0].price, 198.0);
    }

    #[test]
    fn test_srt_roundtrip_and_merge() {
        let srt = "1\n00:00:01,000 --> 00:00:10,000\n全局字幕\n\n2\n00:00:12,000 --> 00:00:15,000\n第二句";
        let cues = parse_srt(srt);
        assert_eq!(cues.len(), 2);
        let merged = merge_subtitles(
            &cues,
            &[SegmentSubtitleOverride {
                start: 4.0,
                end: 8.0,
                cues: vec![SrtCue {
                    id: 1,
                    start_time: 4.5,
                    end_time: 7.5,
                    text: "切片歌词".into(),
                }],
            }],
        );
        assert_eq!(merged.len(), 4);
        assert_eq!(merged[1].text, "切片歌词");
        let serialized = serialize_srt(&merged);
        assert!(serialized.contains("00:00:04,500 --> 00:00:07,500"));
    }
}
