# biliLive 移动监看 (`biliLive-mobile`)

[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)

面向 [`biliLive-tools`](https://github.com/renmu123/biliLive-tools) HTTP 后端的原生 Android 全功能移动监看客户端，基于 **Kotlin + Jetpack Compose + [`compose-miuix-ui/miuix`](https://github.com/compose-miuix-ui/miuix) + Rust 核心引擎** 构建。

## 核心亮点

- **Miuix HyperOS 风格与紧凑空间布局**：
  - 接入 `compose-miuix-ui/miuix` (`0.9.5-rc06`)，提供 Squircle 圆角卡片、流畅交互与紧凑顶栏/底栏。
  - 长列表向下滚动时，顶栏高度平滑收缩至 **42dp** 且标题自然缩至**左上角**，最大化列表可视面积。
- **双主题配色实时切换**：
  - 内置 **HyperOS 小米蓝 (`#3482FF`)** 与 **biliLive 品牌绿 (`#18A058`)** 两套完整配色方案，并支持浅色 / 深色 / 跟随系统，可在「系统设置中心 → UI界面」与「我的 → 主题与双配色方案」即时切换。
- **Rust 原生核心引擎 (`rust-core` / JNI)**：
  - 基于 Tokio + `reqwest` (rustls) + `tokio-tungstenite` + HMAC-SHA256 + JNI (`libbililive_rust_core.so`)，支持 `arm64-v8a` / `x86_64`。
  - 负责全部 HTTP API 请求、multipart 上传/流式下载、监控室多房间 WebSocket (`/recorder/ws/monitor-danma`)、SSE 实时流（任务数角标、直播弹幕、实时服务端日志、YAMNet 歌切波形分析）、高速 XML 弹幕解析与热力图、SRT 字幕合并及监控室 3×3 网格排版校验。
- **全功能覆盖（23 页面 + 13 项系统设置）**：
  - **监看与直播**：直播间列表/筛选/轮询、单间与批量开停录、手动分段、URL 自动解析与批量导入、九宫格多画面监控室、Media3 直播/点播播放器 + 实时弹幕/SC 叠层、主播详情（场次统计/月度录制日历/同场快捷合并/最近片段）、录制历史。
  - **看板与队列**：数据看板（运行时长/30天录制/磁盘空间告警/上传诊断/Webhook 修复）、任务队列（父子任务分组/暂停/优雅中断/重试/追加分P/改分P名）、服务器文件浏览器、XML 弹幕预览分析。
  - **工具箱**：弹幕压制工作台、视频切片工作室（波形/I-O 打点/弹幕搜索/快速歌切/AI 识曲与字幕/导出上传）、B站上传与续传、批量转码、视频合并、FLV 修复、弹幕转换 (DanmakuFactory)、多平台录播下载、录播订阅、五大网盘文件同步。
  - **账户与设置**：B站 / 斗鱼原生二维码扫码登录与 Cookie 管理、实时服务端日志与导出、全部 13 项系统配置实时同步。

## 界面预览

| 直播监看（小米蓝 · 紧凑顶栏） | 滚动折叠至左上角 | 直播监看（品牌绿） | 数据看板 |
|---|---|---|---|
| ![Monitor Blue](previews/09_compact_monitor_blue_expanded.png) | ![Monitor Collapsed](previews/10_compact_monitor_blue_scrolled_collapsed.png) | ![Monitor Green](previews/11_compact_monitor_green_expanded.png) | ![Dashboard](previews/12_compact_dashboard_blue.png) |

| 浅色（蓝） | 浅色（绿） | 深色（蓝） | 深色（绿） |
|---|---|---|---|
| ![Blue Light](previews/01_monitor_blue_light.png) | ![Green Light](previews/02_monitor_green_light.png) | ![Blue Dark](previews/03_monitor_blue_dark.png) | ![Green Dark](previews/04_monitor_green_dark.png) |

## 从源码构建

### 环境要求

- JDK 17+
- Android SDK (compileSdk `37.2`, build-tools `37.0.0`, NDK `27+`)
- Rust toolchain + Android targets (`aarch64-linux-android`, `x86_64-linux-android`)

### 1. 编译并测试 Rust 核心引擎

```bash
cd rust-core && cargo test
cd .. && ./scripts/build-rust.sh release
```

### 2. 构建 Android APK

```bash
# Debug 版本
./gradlew :app:assembleDebug

# Release 发行版（支持通过环境变量或 local.properties 指定签名证书 KEYSTORE_PATH / KEYSTORE_PASS / KEY_ALIAS / KEY_PASSWORD）
./gradlew :app:assembleRelease
```

## 许可协议

本项目采用 **[MIT + NO CLAUDE License (`MITNC-1.0`)](LICENSE)**（`SPDX-License-Identifier: LicenseRef-MITNC-1.0`）。详情请参阅 [LICENSE](LICENSE)。
