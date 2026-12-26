#!/usr/bin/env python3
"""Static regression assertions for an applied VOID Android GLFW source tree.

These checks establish source presence and selected fail-closed control flow;
they are not substitutes for runtime, renderer or device tests.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

REQUIRED = {
    "src/android_init.c": (
        "_glfwConnectAndroid",
        "_glfwLoadEglAndroid",
        "_glfwLoadVulkanDriverAndroid",
        "mojoexec_acq_egl_handle",
        "mojoexec_acq_vulkan_handle",
    ),
    "src/android_window.c": (
        "surfaceOwner",
        "surfaceDestroyed",
        "surfaceUpdated",
        "ownedByVulkan",
        "surfaceInUse",
        "ANativeWindow_fromSurface",
        "ANativeWindow_release",
        "nativeSurfaceCreated",
        "nativeSurfaceDestroyed",
        "nativeSurfaceUpdated",
        "_glfwManageEglSurfaceAndroid",
        "_glfwSwapBuffersAttentionEglAndroid",
        "_glfwSetIMEStatusAndroid",
        "_glfwGetIMEStatusAndroid",
        "VOID_FORCE_GLES_CONTEXT",
        "VOID_GLES_VERSION",
        "FLAG_MOUSE_POS (1u << 0)",
        "FLAG_APP_FOCUS (1u << 1)",
        "atomic_exchange(&update_flags, 0)",
        "pthread_mutex_lock(&mouse_pos_mutex)",
        "pthread_mutex_unlock(&mouse_pos_mutex)",
        "if (!_input_queue_push(&input_queue, ev)",
        "free(ev->u.codepoints)",
        "android_discard_event",
        "_input_queue_destroy(&input_queue, android_discard_event)",
        "sizeof(*codepoints)",
    ),
    "src/android_input_queue.h": (
        "queue_top_t",
        "_input_queue_timedwait",
        "input_event_t *events",
        "size_t capacity",
        "bool wake_pending",
        "dequeue_callback_t discard_callback",
    ),
    "src/android_input_queue.c": (
        "reserve_event_storage",
        "INPUT_QUEUE_MAX_CAPACITY",
        "pthread_mutex_lock",
        "pthread_cond_signal",
        "pthread_cond_timedwait",
        "wake_pending",
    ),
    "src/android_joystick.c": (
        "_glfwInitJoysticksAndroid",
        "_glfwTerminateJoysticksAndroid",
        "_glfwPollJoystickAndroid",
        "_glfwInputJoystick",
        "_glfwEnableGamepadAndroid",
        "nativeNotifyGamepadConnected",
    ),
    "src/android_monitor.c": (
        "Void Laucher",
        "void_runtime_get_display_params",
        "mode.width",
        "mode.height",
        "mode.refreshRate",
    ),
    "src/egl_context.c": (
        "_glfwManageEglSurfaceAndroid",
        "_glfwSwapBuffersAttentionEglAndroid",
        "void_runtime_make_big_core_affine",
        "void_runtime_acquire_gles_client_handle",
        "mojoexec_acq_egl_handle",
        "VOID_LTW_GLES3_CONFIG",
        "VOID_LTW_GLES_FC_CONTEXT",
        "VOID_NATIVE_FPS_COUNTER",
    ),
    "src/vulkan.c": (
        "_glfwLoadVulkanDriverAndroid",
        "void_runtime_has_custom_vulkan_driver",
        "VK_KHR_android_surface",
        "libvulkan.so",
    ),
    "jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFW.java": (
        "nativeSurfaceCreated",
        "nativeSurfaceDestroyed",
        "nativeSurfaceUpdated",
        "sendRawKeyEvent",
        "nativeNotifyGamepadConnected",
    ),
    "jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFWClipboard.java": (
        "getClipboardString",
        "setClipboardString",
    ),
    "jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GLFWCursor.java": (
        "class GLFWCursor",
        "Bitmap",
    ),
    "jni_bindings/src/main/java/git/artdeell/dnbootstrap/glfw/GamepadEnableHandler.java": (
        "interface GamepadEnableHandler",
        "onEnableGamepad",
    ),
}

FORBIDDEN = {
    "src/android_monitor.c": ("mojoexec_renderspec", "#include <mojoexec.h>"),
    "src/android_window.c": ("mojoexec_renderspec", "#include <mojoexec.h>"),
    "src/egl_context.c": ("mojoexec_make_bigcore_affine",),
}


def _function_body(source: str, name: str) -> str:
    match = re.search(r"\b(?:bool|void)\s+(?:[A-Za-z_][A-Za-z0-9_]*\s+)*" + re.escape(name) + r"\s*\([^)]*\)\s*\{", source)
    if match is None:
        raise ValueError(f"missing function definition: {name}")
    start = source.find("{", match.start())
    depth = 0
    for index in range(start, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return source[start + 1:index]
    raise ValueError(f"unterminated function body: {name}")


def _require_order(body: str, function: str, tokens: tuple[str, ...]) -> None:
    positions = [body.find(token) for token in tokens]
    if any(position < 0 for position in positions) or positions != sorted(positions):
        raise ValueError(f"{function}: required synchronization order missing: {tokens}")


def verify_queue_semantics(source: Path) -> list[str]:
    queue_c = (source / "src/android_input_queue.c").read_text(encoding="utf-8")
    queue_h = (source / "src/android_input_queue.h").read_text(encoding="utf-8")
    push = _function_body(queue_c, "_input_queue_push")
    push_positions = [
        push.find("pthread_mutex_lock"),
        push.find("reserve_event_storage"),
        push.find("++top->count"),
        push.find("pthread_cond_signal"),
        push.rfind("pthread_mutex_unlock"),
    ]
    if any(position < 0 for position in push_positions) or push_positions != sorted(push_positions):
        raise ValueError("_input_queue_push: successful enqueue must lock, reserve, publish, signal and unlock in order")

    wait = _function_body(queue_c, "_input_queue_wait")
    if "while (top->count == 0 && !top->wake_pending)" not in wait or "pthread_cond_wait" not in wait:
        raise ValueError("_input_queue_wait: condition predicate is not checked in a loop")
    timed = _function_body(queue_c, "_input_queue_timedwait")
    if "while (top->count == 0 && !top->wake_pending)" not in timed or "pthread_cond_timedwait" not in timed:
        raise ValueError("_input_queue_timedwait: timed predicate is not checked in a loop")

    wake = _function_body(queue_c, "_input_queue_wait_unlock")
    _require_order(wake, "_input_queue_wait_unlock", (
        "pthread_mutex_lock", "top->wake_pending = true", "pthread_cond_broadcast", "pthread_mutex_unlock"))

    dequeue = _function_body(queue_c, "_input_queue_dequeue")
    if dequeue.find("pthread_mutex_unlock") < 0 or dequeue.find("callback(&event)") < dequeue.rfind("pthread_mutex_unlock"):
        raise ValueError("_input_queue_dequeue: callback must execute outside the queue mutex")
    destroy = _function_body(queue_c, "_input_queue_destroy")
    if "discard_callback(&event)" not in destroy or destroy.rfind("pthread_mutex_unlock") > destroy.find("discard_callback(&event)"):
        raise ValueError("_input_queue_destroy: pending payload cleanup must run outside the queue mutex")
    if "events[512]" in queue_h or "_Atomic" in queue_h or "atomic_fetch_add" in queue_c:
        raise ValueError("input queue still contains the fixed/atomic buffer implementation")
    if "SIZE_MAX / sizeof(input_event_t)" not in queue_c or "malloc(new_capacity * sizeof(*events))" not in queue_c:
        raise ValueError("input queue growth is missing allocation-overflow protection")
    if "INPUT_QUEUE_MAX_CAPACITY" not in queue_h or "if (top->capacity >= INPUT_QUEUE_MAX_CAPACITY)" not in queue_c:
        raise ValueError("input queue is missing its hard capacity limit")
    cursor_update = _function_body((source / "src/android_window.c").read_text(encoding="utf-8"), "push_flag_events")
    if "atomic_exchange(&update_flags, 0)" not in cursor_update:
        raise ValueError("push_flag_events: update flags must be consumed atomically to avoid lost notifications")
    for name in ("_glfwGetCursorPosAndroid", "_glfwSetCursorPosAndroid",
                 "Java_git_artdeell_dnbootstrap_glfw_GLFW_sendMousePosition0__DD"):
        cursor_body = _function_body((source / "src/android_window.c").read_text(encoding="utf-8"), name)
        if "pthread_mutex_lock(&mouse_pos_mutex)" not in cursor_body or "pthread_mutex_unlock(&mouse_pos_mutex)" not in cursor_body:
            raise ValueError(f"{name}: cursor coordinates must be read/written under mouse_pos_mutex")

    return [
        "input queue producer, wait and wake predicates are mutex-coordinated",
        "Android cursor coordinates are mutex-protected and update flags are atomically consumed",
        "input queue preserves callback execution outside the mutex, grows with overflow checks, enforces a hard capacity and discards queued payloads safely",
    ]


def verify(source: Path) -> list[str]:
    notes: list[str] = []
    loaded: dict[str, str] = {}
    for relative, markers in REQUIRED.items():
        path = source / relative
        if not path.is_file():
            raise ValueError(f"missing required source file: {relative}")
        content = path.read_text(encoding="utf-8", errors="replace")
        loaded[relative] = content
        missing = [marker for marker in markers if marker not in content]
        if missing:
            raise ValueError(f"{relative}: missing markers {missing}")
        notes.append(f"{relative}: {len(markers)} source assertions passed")

    for relative, markers in FORBIDDEN.items():
        content = loaded.get(relative) or (source / relative).read_text(encoding="utf-8", errors="replace")
        found = [marker for marker in markers if marker in content]
        if found:
            raise ValueError(f"{relative}: obsolete MojoExec state coupling remains: {found}")

    vulkan = loaded["src/vulkan.c"]
    custom_guard = vulkan.find("if (void_runtime_has_custom_vulkan_driver())")
    system_load = vulkan.find('_glfw.vk.handle = _glfwPlatformLoadModule("libvulkan.so");')
    if custom_guard < 0 or system_load < 0 or custom_guard > system_load:
        raise ValueError("Vulkan custom-driver fail-closed guard is missing or ordered after system fallback")
    guard_region = vulkan[custom_guard:system_load]
    if "return GLFW_FALSE;" not in guard_region:
        raise ValueError("custom Vulkan failure does not return before system loader fallback")
    notes.append("custom Vulkan selection fails closed before the system-loader fallback")

    init = loaded["src/android_init.c"]
    if "return mojoexec_acq_egl_handle();" not in init:
        raise ValueError("isolated EGL acquisition path was removed")
    if "return mojoexec_acq_vulkan_handle();" not in init:
        raise ValueError("custom Vulkan MojoExec acquisition path was removed")
    notes.append("MojoExec isolated EGL/custom Vulkan acquisition paths remain present")
    notes.extend(verify_queue_semantics(source))
    return notes


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path, help="root of the patched GLFW source tree")
    args = parser.parse_args()
    try:
        for note in verify(args.source):
            print(f"PASS: {note}")
    except (OSError, ValueError) as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
