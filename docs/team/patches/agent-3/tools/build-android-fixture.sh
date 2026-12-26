#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "\${BASH_SOURCE[0]}")" && pwd)"
PATCH_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../../.." && pwd)"
FIXTURE_DIR="$PATCH_DIR/fixture"
NDK="\${ANDROID_NDK_HOME:-\${ANDROID_NDK_ROOT:-}}"
GLFW_SOURCE_DIR="\${GLFW_SOURCE_DIR:-}"

if [[ -z "$NDK" || ! -f "$NDK/build/cmake/android.toolchain.cmake" ]]; then
  echo "ERROR: Android NDK toolchain not found; set ANDROID_NDK_HOME or ANDROID_NDK_ROOT." >&2
  exit 2
fi
if [[ -z "$GLFW_SOURCE_DIR" || ! -f "$GLFW_SOURCE_DIR/CMakeLists.txt" ]]; then
  echo "ERROR: GLFW_SOURCE_DIR must point to the patched GLFW source tree." >&2
  exit 2
fi

RUNTIME_INCLUDE="\${VOID_RUNTIME_INCLUDE_DIR:-$REPO_ROOT/app_void/src/main/jni/voidruntime}"
if [[ ! -f "$RUNTIME_INCLUDE/void_runtime_display.h" ]]; then
  echo "ERROR: VOID runtime headers not found at $RUNTIME_INCLUDE." >&2
  exit 2
fi

BUILD_ROOT="\${BUILD_ROOT:-$(mktemp -d "\${TMPDIR:-/tmp}/void-glfw-ndk.XXXXXX")}"
KEEP_BUILD="\${KEEP_BUILD:-0}"
if [[ "$KEEP_BUILD" != "1" ]]; then
  trap 'rm -rf "$BUILD_ROOT"' EXIT
fi

ABIS="\${ANDROID_ABIS:-arm64-v8a,armeabi-v7a,x86,x86_64}"
PLATFORM="\${ANDROID_PLATFORM:-android-24}"
IFS=',' read -r -a ABI_LIST <<< "$ABIS"

for abi in "\${ABI_LIST[@]}"; do
  build_dir="$BUILD_ROOT/$abi"
  echo "Configuring GLFW Android fixture: ABI=$abi API=$PLATFORM"
  cmake -S "$FIXTURE_DIR" -B "$build_dir" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" \
    -DANDROID_PLATFORM="$PLATFORM" \
    -DGLFW_SOURCE_DIR="$GLFW_SOURCE_DIR" \
    -DVOID_RUNTIME_INCLUDE_DIR="$RUNTIME_INCLUDE"
  cmake --build "$build_dir" --parallel
  echo "NDK_ABI_BUILD_OK: $abi"
done
