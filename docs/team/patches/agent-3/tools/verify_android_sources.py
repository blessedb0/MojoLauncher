#!/usr/bin/env python3
"""Static regression assertions for an applied VOID Android GLFW source tree.

These checks establish source presence and selected fail-closed control flow;
they are not substitutes for runtime, renderer or device tests.
"""
from __future__ import annotations

import argparse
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
    ),
    "src/android_input_queue.c": (
        "_input_queue_timedwait",
        "pthread_cond_timedwait",
        "pthread_mutex_lock",
        "pthread_cond_broadcast",
    ),
    "src/android_input_queue.h": (
        "queue_top_t",
        "_input_queue_timedwait",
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
