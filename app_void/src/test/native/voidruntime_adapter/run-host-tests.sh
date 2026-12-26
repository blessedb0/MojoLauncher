#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../../../../.." && pwd)
TMP_DIR=$(mktemp -d)
trap 'rm -rf "$TMP_DIR"' EXIT HUP INT TERM
CC=${CC:-cc}
CFLAGS="-std=c11 -Wall -Wextra -Werror -pedantic"
mkdir -p "$TMP_DIR/lib"
"$CC" -shared -fPIC "$ROOT/app_void/src/test/native/voidruntime_adapter/fake_loader.c" -o "$TMP_DIR/lib/libEGL-test.so"
"$CC" -shared -fPIC "$ROOT/app_void/src/test/native/voidruntime_adapter/fake_loader.c" -o "$TMP_DIR/lib/libvulkan.so"
"$CC" $CFLAGS -I"$ROOT/app_void/src/main/jni/voidruntime" \
  "$ROOT/app_void/src/main/jni/voidruntime/void_runtime_provider.c" \
  "$ROOT/app_void/src/test/native/void_runtime_provider_test.c" \
  -o "$TMP_DIR/provider-test"
"$TMP_DIR/provider-test"
"$CC" $CFLAGS -pthread \
  -I"$ROOT/app_void/src/main/jni/voidruntime" \
  "$ROOT/app_void/src/main/jni/voidruntime/void_runtime_provider.c" \
  "$ROOT/app_void/src/main/jni/voidruntime/void_runtime_loader_backend.c" \
  "$ROOT/app_void/src/main/jni/voidruntime/void_glfw_loader_adapter.c" \
  "$ROOT/app_void/src/test/native/voidruntime_adapter/void_glfw_loader_adapter_test.c" \
  -ldl -o "$TMP_DIR/adapter-test"
LD_LIBRARY_PATH="$TMP_DIR/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
  "$TMP_DIR/adapter-test" "$TMP_DIR/lib/libEGL-test.so"
