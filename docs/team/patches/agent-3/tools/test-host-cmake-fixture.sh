#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PATCH_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
GLFW_SOURCE_DIR="${GLFW_SOURCE_DIR:-}"
CC="${CC:-clang}"

if [[ -z "$GLFW_SOURCE_DIR" || ! -f "$GLFW_SOURCE_DIR/src/android_input_queue.c" ]]; then
  echo "ERROR: GLFW_SOURCE_DIR must point to a tree containing src/android_input_queue.c." >&2
  exit 2
fi

BUILD_ROOT="${BUILD_ROOT:-$(mktemp -d "${TMPDIR:-/tmp}/void-glfw-host-cmake.XXXXXX")}"
KEEP_BUILD="${KEEP_BUILD:-0}"
if [[ "$KEEP_BUILD" != "1" ]]; then
  trap 'rm -rf "$BUILD_ROOT"' EXIT
fi

cmake -S "$PATCH_DIR/fixture" -B "$BUILD_ROOT" -G Ninja \
  -DCMAKE_C_COMPILER="$CC" \
  -DGLFW_SOURCE_DIR="$GLFW_SOURCE_DIR" \
  -DVOID_HOST_QUEUE_TEST_ONLY=ON
cmake --build "$BUILD_ROOT" --parallel
ctest --test-dir "$BUILD_ROOT" --output-on-failure
