# Android identity migration plan

Updated: 2026-12-25

This document records the remaining Android package identity inherited from the upstream launcher and the compatibility constraints that prevent a safe global rename.

## Current identifiers verified in source

| Location | Current value | Why it matters |
|---|---|---|
| Gradle `namespace` | `git.artdeell.mojo` | Controls generated resource and BuildConfig package names; many Java sources still import the generated `R` from this namespace. |
| Gradle `applicationId` | `git.artdeell.mjlaunch` | Installed Android app identity. Changing it makes Android treat the migrated app as a different package and can break in-place updates/data continuity. |
| Debug application ID | `git.artdeell.mjlaunch.debug` | Separate debug installation identity. |
| Storage provider authority | `git.artdeell.mjlaunch.scoped.gamefolder[.debug]` | Android content-provider authority used to share/access game folders. Must be migrated consistently with manifest metadata and callers. |
| Resource group ID | `git.artdeell` | Used by app code/resources; inspect all consumers before changing. |
| Java source package | `git.artdeell.mojo` | Contains most launcher implementation classes and imports; package moves must be coordinated with source paths, manifest names, JNI/reflection and generated resources. |
| Legacy compatibility class | `MojoApplication extends git.artdeell.voidlauncher.VoidApplication` | Deprecated bridge still exists. Remove only after confirming there are no reflective, manifest, test or external references. |

## Manifest package visibility

The manifest declares package queries for companion renderer/runtime applications, including identifiers under `git.mojo.*` and legacy launcher IDs. These are not automatically safe to delete: they may be used to detect optional native/rendering components installed as separate Android apps.

Before changing these queries, trace each package through renderer discovery, installation, launch intents and user-facing availability. Remove only entries proven unused, and retain third-party package identifiers where they identify an external component rather than the VOID app itself.

## Safe migration sequence

1. Search all source, XML, Gradle, JNI, CMake, resource and test files for each identifier.
2. Separate the VOID app's own package IDs from external companion package IDs.
3. Introduce a single documented package-identity constants/configuration source where feasible.
4. Move Java/Kotlin packages and resource namespace in a dedicated change, updating generated `R` imports and reflection/JNI names.
5. Migrate provider authorities, URI grants, intent filters, deep links and authentication callback registrations together.
6. Decide the applicationId migration strategy explicitly: retain the existing ID for seamless updates, or publish a new ID as a separate app with a user data migration/export plan.
7. Build all supported variants and test upgrade, clean install, storage provider access, renderer detection, account callbacks and Minecraft launch on device.
8. Remove deprecated compatibility bridges only after references are proven absent.

## Current status

The manifest already points the application entry point to `git.artdeell.voidlauncher.VoidApplication`, so the actual Application class is VOID-owned. However, the namespace, application ID, provider authorities and majority of Java source packages still carry legacy identifiers.

**Do not perform a global text replacement.** That could break installed-app updates, generated resources, provider access, native loading or companion renderer detection.


## Follow-up: executor ownership after legacy Application bridge removal

The previous cleanup removed `MojoApplication.java`. A follow-up source check found that `Tools.java` still imported the shared executor statically from the removed class. That stale import has now been corrected to:

`git.artdeell.voidlauncher.VoidApplication.sExecutorService`

This preserves the existing executor instance and behavior while making its ownership point to the actual VOID Application class. It is a compile-time reference correction, not a change to thread-pool sizing or scheduling.

A full Android build has intentionally not been run during this source-cleanup phase, so the repository still requires a consolidated compile and device validation before this migration can be called verified.
