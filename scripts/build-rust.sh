#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RUST_DIR="$ROOT_DIR/rust-core"
JNILIBS_DIR="$ROOT_DIR/app/src/main/jniLibs"

export PATH="$HOME/.cargo/bin:$PATH"

NDK_HOME="${ANDROID_NDK_HOME:-}"
if [ -z "$NDK_HOME" ]; then
  if [ -d "/codex/moren/android-sdk/ndk/27.1.12297006" ]; then
    NDK_HOME="/codex/moren/android-sdk/ndk/27.1.12297006"
  elif [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/ndk" ]; then
    NDK_HOME="$(find "$ANDROID_HOME/ndk" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)"
  fi
fi

if [ -z "$NDK_HOME" ] || [ ! -d "$NDK_HOME" ]; then
  echo "ERROR: Android NDK not found. Set ANDROID_NDK_HOME." >&2
  exit 1
fi

TOOLCHAIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
API=26

export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$TOOLCHAIN/aarch64-linux-android${API}-clang"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_AR="$TOOLCHAIN/llvm-ar"
export CC_aarch64_linux_android="$TOOLCHAIN/aarch64-linux-android${API}-clang"
export AR_aarch64_linux_android="$TOOLCHAIN/llvm-ar"

export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$TOOLCHAIN/x86_64-linux-android${API}-clang"
export CARGO_TARGET_X86_64_LINUX_ANDROID_AR="$TOOLCHAIN/llvm-ar"
export CC_x86_64_linux_android="$TOOLCHAIN/x86_64-linux-android${API}-clang"
export AR_x86_64_linux_android="$TOOLCHAIN/llvm-ar"

PROFILE="${1:-release}"
CARGO_FLAG=""
OUT_PROFILE="debug"
if [ "$PROFILE" = "release" ]; then
  CARGO_FLAG="--release"
  OUT_PROFILE="release"
fi

cd "$RUST_DIR"

echo "==> Building Rust core for aarch64-linux-android ($OUT_PROFILE)..."
cargo build --target aarch64-linux-android $CARGO_FLAG
mkdir -p "$JNILIBS_DIR/arm64-v8a"
cp "target/aarch64-linux-android/$OUT_PROFILE/libbililive_rust_core.so" "$JNILIBS_DIR/arm64-v8a/"

echo "==> Building Rust core for x86_64-linux-android ($OUT_PROFILE)..."
cargo build --target x86_64-linux-android $CARGO_FLAG
mkdir -p "$JNILIBS_DIR/x86_64"
cp "target/x86_64-linux-android/$OUT_PROFILE/libbililive_rust_core.so" "$JNILIBS_DIR/x86_64/"

echo "==> Rust JNI libraries copied to $JNILIBS_DIR"
ls -lh "$JNILIBS_DIR/arm64-v8a/libbililive_rust_core.so" "$JNILIBS_DIR/x86_64/libbililive_rust_core.so"
