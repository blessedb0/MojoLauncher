#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PATCH_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
GLFW_SOURCE_DIR="${GLFW_SOURCE_DIR:-}"

if [[ -z "$GLFW_SOURCE_DIR" || ! -f "$GLFW_SOURCE_DIR/src/android_input_queue.c" ]]; then
    echo "ERROR: GLFW_SOURCE_DIR must point to the patched GLFW source tree." >&2
    exit 2
fi

CC="${CC:-cc}"
BUILD_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/void-glfw-queue-test.XXXXXX")"
trap 'rm -rf "$BUILD_ROOT"' EXIT

"$CC" -std=c11 -D_POSIX_C_SOURCE=200809L -Wall -Wextra -Werror -pedantic \
    -pthread -I"$GLFW_SOURCE_DIR/src" \
    "$GLFW_SOURCE_DIR/src/android_input_queue.c" \
    "$PATCH_DIR/tests/android_input_queue_test.c" \
    -o "$BUILD_ROOT/android_input_queue_test"

"$BUILD_ROOT/android_input_queue_test"
