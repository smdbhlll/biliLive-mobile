pub mod client;
pub mod danmaku;
pub mod grid;
pub mod jni_bridge;
pub mod realtime;

use once_cell::sync::Lazy;
use tokio::runtime::Runtime;

pub static RUNTIME: Lazy<Runtime> = Lazy::new(|| {
    tokio::runtime::Builder::new_multi_thread()
        .worker_threads(4)
        .enable_all()
        .thread_name("bililive-rust")
        .build()
        .expect("Failed to create Tokio runtime")
});
