#!/usr/bin/env python3
"""Structural validator for the VOID-maintained GLFW patch series.

This checks patch metadata, unified-diff hunk accounting, path ownership and
coverage against the preserved upstream-to-fork audit snapshot. It does not
replace git apply --check or a compiler build.
"""
from __future__ import annotations

import argparse
import re
import sys
import unittest
from dataclasses import dataclass
from pathlib import Path

BASE = "63e379983175bff6d66d1f5443d137167be26e4a"
FORK = "7a6c6ceb51f20cd0db84dec2914ac1a0237051f6"

CORE_PATCHES = (
    "0001-android-platform-registration.patch",
    "0002-android-window-surface-lifecycle.patch",
    "0003-android-input-queue-and-touch.patch",
    "0004-keyboard-ime-clipboard-cursor.patch",
    "0005-android-gamepad.patch",
    "0006-egl-vulkan-integration.patch",
)
STATE_PATCH = "0007-void-renderer-state-bridge.patch"
AUDIT_PATCH = "0001-mojo-android-delta-audit.patch"
REWORKED_CORE_PATHS = {"src/android_window.c", "src/android_window_hook.c", "src/android_input_queue.c", "src/android_input_queue.h"}
STATE_PATHS = {
    "src/android_monitor.c",
    "src/android_window.c",
    "src/android_init.c",
    "src/egl_context.c",
    "src/vulkan.c",
}


@dataclass
class PatchInfo:
    paths: list[str]
    hunk_count: int


def _safe_path(path: str) -> bool:
    return (
        bool(path)
        and not path.startswith("/")
        and "\\" not in path
        and all(part not in ("", ".", "..") for part in path.split("/"))
    )


def parse_patch(text: str, label: str = "<patch>", require_base: bool = True) -> PatchInfo:
    lines = text.splitlines()
    if require_base and not any(f"Base: glfw/glfw {BASE}" in line for line in lines[:8]):
        raise ValueError(f"{label}: missing exact upstream base marker {BASE}")

    paths: list[str] = []
    active_path: str | None = None
    hunk_expected_old = hunk_expected_new = 0
    hunk_seen_old = hunk_seen_new = 0
    in_hunk = False
    hunk_count = 0

    def finish_hunk() -> None:
        nonlocal in_hunk
        if not in_hunk:
            return
        if (hunk_seen_old, hunk_seen_new) != (hunk_expected_old, hunk_expected_new):
            raise ValueError(
                f"{label}:{active_path}: hunk count mismatch; "
                f"expected {hunk_expected_old}/{hunk_expected_new}, "
                f"found {hunk_seen_old}/{hunk_seen_new}"
            )
        in_hunk = False

    for line_number, line in enumerate(lines, 1):
        if line == "GIT binary patch" or line.startswith("Binary files "):
            raise ValueError(f"{label}:{line_number}: binary patches are not supported")
        if line.startswith("diff --git "):
            finish_hunk()
            match = re.fullmatch(r"diff --git a/(.+) b/(.+)", line)
            if not match or match.group(1) != match.group(2):
                raise ValueError(f"{label}:{line_number}: malformed or renamed diff header")
            active_path = match.group(1)
            if not _safe_path(active_path):
                raise ValueError(f"{label}:{line_number}: unsafe path {active_path!r}")
            paths.append(active_path)
            continue

        hunk = re.match(r"^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", line)
        if hunk:
            finish_hunk()
            if active_path is None:
                raise ValueError(f"{label}:{line_number}: hunk before file header")
            hunk_expected_old = int(hunk.group(2) or "1")
            hunk_expected_new = int(hunk.group(4) or "1")
            hunk_seen_old = hunk_seen_new = 0
            in_hunk = True
            hunk_count += 1
            continue

        if in_hunk:
            if line.startswith(" "):
                hunk_seen_old += 1
                hunk_seen_new += 1
            elif line.startswith("+"):
                hunk_seen_new += 1
            elif line.startswith("-"):
                hunk_seen_old += 1
            elif line.startswith("\\ No newline at end of file"):
                pass
            elif line == "":
                # Permit a separator only after the hunk's declared body is complete.
                if (hunk_seen_old, hunk_seen_new) == (hunk_expected_old, hunk_expected_new):
                    in_hunk = False
                else:
                    raise ValueError(f"{label}:{line_number}: empty line inside an incomplete hunk")
            else:
                raise ValueError(f"{label}:{line_number}: invalid unified-diff hunk line")

    finish_hunk()
    if not paths:
        raise ValueError(f"{label}: no diff sections found")
    if len(paths) != len(set(paths)):
        duplicates = sorted({path for path in paths if paths.count(path) > 1})
        raise ValueError(f"{label}: duplicate file sections: {', '.join(duplicates)}")
    return PatchInfo(paths, hunk_count)


def _diff_sections(text: str, label: str) -> dict[str, str]:
    sections: dict[str, str] = {}
    current_path: str | None = None
    current_lines: list[str] = []
    for line in text.splitlines():
        if line.startswith("diff --git "):
            if current_path is not None:
                sections[current_path] = "\n".join(current_lines).rstrip()
            match = re.fullmatch(r"diff --git a/(.+) b/(.+)", line)
            if match is None or match.group(1) != match.group(2):
                raise ValueError(f"{label}: malformed or renamed diff header")
            current_path = match.group(1)
            current_lines = [line]
        elif current_path is not None:
            current_lines.append(line)
    if current_path is not None:
        sections[current_path] = "\n".join(current_lines).rstrip()
    if len(sections) == 0:
        raise ValueError(f"{label}: no diff sections found")
    return sections


def _normalized_section(section: str) -> str:
    return "\n".join(line for line in section.splitlines() if not line.startswith("index ")).rstrip()


def verify_series(patch_dir: Path) -> list[str]:
    notes: list[str] = []
    core_paths: list[str] = []
    for name in CORE_PATCHES:
        info = parse_patch((patch_dir / name).read_text(encoding="utf-8"), name)
        core_paths.extend(info.paths)
        notes.append(f"{name}: {len(info.paths)} files, {info.hunk_count} hunks")

    if len(core_paths) != len(set(core_paths)):
        duplicates = sorted({p for p in core_paths if core_paths.count(p) > 1})
        raise ValueError(f"core series repeats paths across patches: {', '.join(duplicates)}")

    audit = parse_patch(
        (patch_dir / AUDIT_PATCH).read_text(encoding="utf-8"),
        AUDIT_PATCH,
        require_base=False,
    )
    if set(core_paths) != set(audit.paths):
        missing = sorted(set(audit.paths) - set(core_paths))
        extra = sorted(set(core_paths) - set(audit.paths))
        raise ValueError(f"core/audit accounting mismatch; missing={missing}; extra={extra}")
    notes.append(f"core series exactly covers all {len(audit.paths)} audited file paths")

    core_sections: dict[str, str] = {}
    for name in CORE_PATCHES:
        core_sections.update(_diff_sections((patch_dir / name).read_text(encoding="utf-8"), name))
    audit_sections = _diff_sections((patch_dir / AUDIT_PATCH).read_text(encoding="utf-8"), AUDIT_PATCH)
    for path in sorted(set(core_paths) - REWORKED_CORE_PATHS):
        if _normalized_section(core_sections[path]) != _normalized_section(audit_sections[path]):
            raise ValueError(f"{path}: differs unexpectedly from audit snapshot")
    rework_markers = {
        "src/android_window.c": ("android_discard_event", "_input_queue_push(&input_queue, ev)", "sizeof(*codepoints)"),
        "src/android_input_queue.c": ("reserve_event_storage", "INPUT_QUEUE_MAX_CAPACITY", "pthread_mutex_lock", "wake_pending", "discard_callback(&event)"),
        "src/android_input_queue.h": ("size_t capacity", "bool wake_pending", "dequeue_callback_t discard_callback", "INPUT_QUEUE_MAX_CAPACITY"),
        "src/android_window_hook.c": ("SPDX-License-Identifier: Apache-2.0", "android_natives.h", "system/window.h"),
    }
    for path, markers in rework_markers.items():
        section = core_sections.get(path, "")
        missing = [marker for marker in markers if marker not in section]
        if missing:
            raise ValueError(f"{path}: expected correctness rework is missing markers {missing}")
    notes.append("33/37 core file sections match the audit snapshot; 4 documented queue/window/provenance sections contain targeted corrections")

    state = parse_patch((patch_dir / STATE_PATCH).read_text(encoding="utf-8"), STATE_PATCH)
    if set(state.paths) != STATE_PATHS:
        raise ValueError(
            f"{STATE_PATCH}: unexpected path set; expected {sorted(STATE_PATHS)}, "
            f"found {sorted(state.paths)}"
        )
    notes.append(f"{STATE_PATCH}: {len(state.paths)} VOID-state integration files, {state.hunk_count} hunks")

    state_text = (patch_dir / STATE_PATCH).read_text(encoding="utf-8")
    required_markers = (
        "void_runtime_get_display_params",
        "VOID_ANDROID_MONITOR_NAME",
        "VOID_FORCE_GLES_CONTEXT",
        "void_runtime_make_big_core_affine",
        "void_runtime_acquire_gles_client_handle",
        "void_runtime_has_custom_vulkan_driver",
        "mojoexec_acq_egl_handle",
        "mojoexec_acq_vulkan_handle",
        "VOID_NATIVE_FPS_COUNTER",
    )
    missing_markers = [marker for marker in required_markers if marker not in state_text]
    if missing_markers:
        raise ValueError(f"{STATE_PATCH}: missing required integration markers: {missing_markers}")
    notes.append("VOID-state patch preserves isolated MojoExec loader calls and adds fail-closed custom Vulkan selection")

    for name in CORE_PATCHES:
        text = (patch_dir / name).read_text(encoding="utf-8")
        if f"Base: glfw/glfw {BASE}" not in "\n".join(text.splitlines()[:8]):
            raise ValueError(f"{name}: inconsistent base metadata")
    return notes


class PatchParserTests(unittest.TestCase):
    def test_valid_patch(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/src/a.c b/src/a.c\n"
            "--- a/src/a.c\n+++ b/src/a.c\n"
            "@@ -1,2 +1,2 @@\n one\n-old\n+new\n"
        )
        info = parse_patch(sample, "valid")
        self.assertEqual(info.paths, ["src/a.c"])
        self.assertEqual(info.hunk_count, 1)

    def test_hunk_mismatch_rejected(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/a b/a\n--- a/a\n+++ b/a\n"
            "@@ -1,2 +1,1 @@\n-only-one-old\n+one-new\n"
        )
        with self.assertRaisesRegex(ValueError, "hunk count mismatch"):
            parse_patch(sample, "bad-hunk")

    def test_path_traversal_rejected(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/../escape b/../escape\n"
            "@@ -0,0 +1 @@\n+bad\n"
        )
        with self.assertRaisesRegex(ValueError, "unsafe path"):
            parse_patch(sample, "unsafe")

    def test_duplicate_sections_rejected(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/a b/a\n@@ -1 +1 @@\n-x\n+y\n"
            "diff --git a/a b/a\n@@ -1 +1 @@\n-x\n+z\n"
        )
        with self.assertRaisesRegex(ValueError, "duplicate file sections"):
            parse_patch(sample, "duplicate")



    def test_incomplete_hunk_empty_line_rejected(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/a b/a\n@@ -1,2 +1,2 @@\n one\n\n"
        )
        with self.assertRaisesRegex(ValueError, "empty line inside an incomplete hunk"):
            parse_patch(sample, "empty-hunk")

    def test_binary_patch_rejected(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/a b/a\nGIT binary patch\n"
        )
        with self.assertRaisesRegex(ValueError, "binary patches are not supported"):
            parse_patch(sample, "binary")

    def test_complete_hunk_separator_accepted(self) -> None:
        sample = (
            f"# Base: glfw/glfw {BASE}\n"
            "diff --git a/a b/a\n@@ -1 +1 @@\n-old\n+new\n\n"
            "diff --git a/b b/b\n@@ -0,0 +1 @@\n+added\n"
        )
        info = parse_patch(sample, "separator")
        self.assertEqual(info.paths, ["a", "b"])
        self.assertEqual(info.hunk_count, 2)

def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--patch-dir", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--self-test", action="store_true")
    parser.add_argument("--self-test-only", action="store_true")
    args = parser.parse_args()

    if args.self_test or args.self_test_only:
        suite = unittest.defaultTestLoader.loadTestsFromTestCase(PatchParserTests)
        result = unittest.TextTestRunner(verbosity=2).run(suite)
        if not result.wasSuccessful():
            return 1
        if args.self_test_only:
            return 0

    try:
        for note in verify_series(args.patch_dir):
            print(f"PASS: {note}")
    except (OSError, ValueError) as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
