#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PATCH_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../../.." && pwd)"
BASE_SHA="63e379983175bff6d66d1f5443d137167be26e4a"
PATCHES=(
  "0001-android-platform-registration.patch"
  "0002-android-window-surface-lifecycle.patch"
  "0003-android-input-queue-and-touch.patch"
  "0004-keyboard-ime-clipboard-cursor.patch"
  "0005-android-gamepad.patch"
  "0006-egl-vulkan-integration.patch"
  "0007-void-renderer-state-bridge.patch"
)

WORK_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/void-glfw-round2.XXXXXX")"
WORKTREE="$WORK_ROOT/glfw"
cleanup() { rm -rf "$WORK_ROOT"; }
trap cleanup EXIT

for script in "$SCRIPT_DIR/validate-series.sh" "$SCRIPT_DIR/build-android-fixture.sh" "$SCRIPT_DIR/test_android_input_queue.sh" "$SCRIPT_DIR/test-host-cmake-fixture.sh"; do
  bash -n "$script"
done
python3 -m py_compile "$SCRIPT_DIR/verify_patch_series.py" "$SCRIPT_DIR/verify_android_sources.py"

python3 "$SCRIPT_DIR/verify_patch_series.py" --patch-dir "$PATCH_DIR" --self-test

if [[ -n "${GLFW_SOURCE_DIR:-}" ]]; then
  if [[ ! -e "$GLFW_SOURCE_DIR/.git" ]]; then
    echo "ERROR: GLFW_SOURCE_DIR must be a Git checkout" >&2
    exit 2
  fi
  if ! git -C "$GLFW_SOURCE_DIR" cat-file -e "$BASE_SHA^{commit}" 2>/dev/null; then
    echo "ERROR: supplied checkout does not contain exact base $BASE_SHA" >&2
    exit 2
  fi
  git clone --quiet --no-hardlinks "$GLFW_SOURCE_DIR" "$WORKTREE"
else
  git clone --quiet https://github.com/glfw/glfw.git "$WORKTREE"
fi

git -C "$WORKTREE" checkout --quiet --detach "$BASE_SHA"
actual="$(git -C "$WORKTREE" rev-parse HEAD)"
if [[ "$actual" != "$BASE_SHA" ]]; then
  echo "ERROR: clean checkout mismatch: expected $BASE_SHA, got $actual" >&2
  exit 2
fi
if [[ -n "$(git -C "$WORKTREE" status --porcelain)" ]]; then
  echo "ERROR: checkout is not clean before patch application" >&2
  exit 2
fi

echo "Base verified: $actual"
for patch in "${PATCHES[@]}"; do
  echo "Checking $patch"
  git -C "$WORKTREE" apply --check "$PATCH_DIR/$patch"
  git -C "$WORKTREE" apply "$PATCH_DIR/$patch"
done

python3 "$SCRIPT_DIR/verify_android_sources.py" "$WORKTREE"
GLFW_SOURCE_DIR="$WORKTREE" bash "$SCRIPT_DIR/test_android_input_queue.sh"
GLFW_SOURCE_DIR="$WORKTREE" CC=clang bash "$SCRIPT_DIR/test-host-cmake-fixture.sh"
git -C "$WORKTREE" diff --check
echo "Applied source summary:"
git -C "$WORKTREE" diff --stat

for ((i=${#PATCHES[@]}-1; i>=0; i--)); do
  patch="${PATCHES[$i]}"
  echo "Reverse-checking $patch"
  git -C "$WORKTREE" apply --reverse --check "$PATCH_DIR/$patch"
  git -C "$WORKTREE" apply --reverse "$PATCH_DIR/$patch"
done

if [[ -n "$(git -C "$WORKTREE" status --porcelain)" ]]; then
  echo "ERROR: reverse application did not restore the clean upstream tree" >&2
  git -C "$WORKTREE" status --short >&2
  exit 1
fi

echo "PATCH_SERIES_APPLY_AND_REVERSE_OK"

NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -n "$NDK" && -f "$NDK/build/cmake/android.toolchain.cmake" ]]; then
  echo "Android NDK found; running isolated compile fixture."
  for patch in "${PATCHES[@]}"; do
    git -C "$WORKTREE" apply "$PATCH_DIR/$patch"
  done
  GLFW_SOURCE_DIR="$WORKTREE" ANDROID_NDK_HOME="$NDK" \
    bash "$SCRIPT_DIR/build-android-fixture.sh"
else
  echo "NDK_BUILD_SKIPPED: ANDROID_NDK_HOME/ANDROID_NDK_ROOT is unavailable."
fi

echo "Validation workflow completed. This script does not perform device/runtime tests."
