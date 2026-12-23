use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use serde_json::json;

use crate::client::{sha256_hex, sign_cookie_request, HTTP_CORE};
use crate::danmaku::{merge_subtitles, parse_danmaku_xml, parse_srt, serialize_srt, SegmentSubtitleOverride, SrtCue};
use crate::grid::{pack_monitor_grid, MonitorRoomTileInput};
use crate::realtime::REALTIME;
use crate::RUNTIME;

fn jstr_to_string(env: &mut JNIEnv, input: JString) -> String {
    if input.is_null() {
        return String::new();
    }
    env.get_string(&input)
        .map(|s| s.into())
        .unwrap_or_default()
}

fn string_to_jstr(env: &JNIEnv, s: &str) -> jstring {
    env.new_string(s)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    string_to_jstr(&env, env!("CARGO_PKG_VERSION"))
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeConfigure(
    mut env: JNIEnv,
    _class: JClass,
    base_url: JString,
    pass_key: JString,
) {
    let url = jstr_to_string(&mut env, base_url);
    let key = jstr_to_string(&mut env, pass_key);
    HTTP_CORE.set_config(url, key);
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeTestConnection(
    mut env: JNIEnv,
    _class: JClass,
    base_url: JString,
    pass_key: JString,
) -> jstring {
    let url = jstr_to_string(&mut env, base_url);
    let key = jstr_to_string(&mut env, pass_key);
    let result = RUNTIME.block_on(HTTP_CORE.test_connection(&url, &key));
    let out = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeHttpRequest(
    mut env: JNIEnv,
    _class: JClass,
    method: JString,
    path: JString,
    query_json: JString,
    body_json: JString,
) -> jstring {
    let m = jstr_to_string(&mut env, method);
    let p = jstr_to_string(&mut env, path);
    let q = jstr_to_string(&mut env, query_json);
    let b = jstr_to_string(&mut env, body_json);

    let q_opt = if q.is_empty() { None } else { Some(q.as_str()) };
    let b_opt = if b.is_empty() { None } else { Some(b.as_str()) };

    let result = RUNTIME.block_on(HTTP_CORE.request(&m, &p, q_opt, b_opt));
    let out = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeUploadMultipart(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
    field_name: JString,
    file_path: JString,
    file_name: JString,
) -> jstring {
    let p = jstr_to_string(&mut env, path);
    let field = jstr_to_string(&mut env, field_name);
    let fp = jstr_to_string(&mut env, file_path);
    let fnm = jstr_to_string(&mut env, file_name);
    let result = RUNTIME.block_on(HTTP_CORE.upload_multipart(&p, &field, &fp, &fnm));
    let out = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeDownloadFile(
    mut env: JNIEnv,
    _class: JClass,
    path_or_url: JString,
    dest_path: JString,
) -> jstring {
    let url = jstr_to_string(&mut env, path_or_url);
    let dest = jstr_to_string(&mut env, dest_path);
    let result = RUNTIME.block_on(HTTP_CORE.download_to_file(&url, &dest));
    let out = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeBuildMediaUrls(
    mut env: JNIEnv,
    _class: JClass,
    kind: JString,
    id: JString,
) -> jstring {
    let k = jstr_to_string(&mut env, kind);
    let target = jstr_to_string(&mut env, id);
    let url = match k.as_str() {
        "video" => HTTP_CORE.video_stream_url(&target),
        "bili_hls" => HTTP_CORE.bili_hls_url(&target),
        "cover" => HTTP_CORE.cover_url(&target),
        "download" => HTTP_CORE.download_url(&target),
        "ws_monitor" => HTTP_CORE.ws_monitor_url(),
        _ => target,
    };
    string_to_jstr(&env, &url)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeSignCookieRequest(
    env: JNIEnv,
    _class: JClass,
    uid: jlong,
    timestamp: jlong,
) -> jstring {
    let sig = sign_cookie_request(uid, timestamp);
    string_to_jstr(&env, &sig)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeSha256Hex(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let text = jstr_to_string(&mut env, input);
    let digest = sha256_hex(&text);
    string_to_jstr(&env, &digest)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeStartSse(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
    params_json: JString,
    reconnect: jboolean,
) -> jlong {
    let p = jstr_to_string(&mut env, path);
    let pj = jstr_to_string(&mut env, params_json);
    let mut params = Vec::new();
    if let Ok(map) = serde_json::from_str::<serde_json::Map<String, serde_json::Value>>(&pj) {
        for (k, v) in map {
            match v {
                serde_json::Value::String(s) => params.push((k, s)),
                serde_json::Value::Null => {}
                other => params.push((k, other.to_string())),
            }
        }
    }
    REALTIME.start_sse(p, params, reconnect != JNI_FALSE) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeStartMonitorWs(
    mut env: JNIEnv,
    _class: JClass,
    room_ids_json: JString,
) -> jlong {
    let raw = jstr_to_string(&mut env, room_ids_json);
    let ids: Vec<String> = serde_json::from_str(&raw).unwrap_or_default();
    REALTIME.start_monitor_ws(ids) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeUpdateMonitorWsRooms(
    mut env: JNIEnv,
    _class: JClass,
    stream_id: jlong,
    room_ids_json: JString,
) -> jboolean {
    let raw = jstr_to_string(&mut env, room_ids_json);
    let ids: Vec<String> = serde_json::from_str(&raw).unwrap_or_default();
    if REALTIME.update_monitor_ws_rooms(stream_id as u64, ids) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativePollStreamEvents(
    env: JNIEnv,
    _class: JClass,
    stream_id: jlong,
    max_count: jint,
) -> jstring {
    let events = REALTIME.poll_events(stream_id as u64, max_count.max(1) as usize);
    let out = serde_json::to_string(&events).unwrap_or_else(|_| "[]".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeStopStream(
    _env: JNIEnv,
    _class: JClass,
    stream_id: jlong,
) {
    REALTIME.stop_stream(stream_id as u64);
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeParseDanmakuXml(
    mut env: JNIEnv,
    _class: JClass,
    xml_content: JString,
) -> jstring {
    let xml = jstr_to_string(&mut env, xml_content);
    let parsed = parse_danmaku_xml(&xml);
    let out = serde_json::to_string(&parsed).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativePackMonitorGrid(
    mut env: JNIEnv,
    _class: JClass,
    rooms_json: JString,
) -> jstring {
    let raw = jstr_to_string(&mut env, rooms_json);
    let rooms: Vec<MonitorRoomTileInput> = serde_json::from_str(&raw).unwrap_or_default();
    let result = pack_monitor_grid(&rooms);
    let out = serde_json::to_string(&result).unwrap_or_else(|_| "{}".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeParseSrt(
    mut env: JNIEnv,
    _class: JClass,
    srt_content: JString,
) -> jstring {
    let srt = jstr_to_string(&mut env, srt_content);
    let cues = parse_srt(&srt);
    let out = serde_json::to_string(&cues).unwrap_or_else(|_| "[]".to_string());
    string_to_jstr(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_bililive_mobile_core_RustCore_nativeMergeSrt(
    mut env: JNIEnv,
    _class: JClass,
    global_cues_json: JString,
    overrides_json: JString,
) -> jstring {
    let g_raw = jstr_to_string(&mut env, global_cues_json);
    let o_raw = jstr_to_string(&mut env, overrides_json);
    let global_cues: Vec<SrtCue> = serde_json::from_str(&g_raw).unwrap_or_default();
    let overrides: Vec<SegmentSubtitleOverride> = serde_json::from_str(&o_raw).unwrap_or_default();
    let merged = merge_subtitles(&global_cues, &overrides);
    let srt_text = serialize_srt(&merged);
    let out = json!({ "cues": merged, "srt": srt_text }).to_string();
    string_to_jstr(&env, &out)
}
