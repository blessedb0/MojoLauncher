# VOID Laucher — Handoff de sessão

> Atualizar ao final de cada lote relevante. Conferir os dados diretamente no GitHub antes de continuar.

## Continuação confirmada — 2026-12-26

- HEAD da branch `void-launcher`: `ba29b4c4983765cba97ed6a17afde144827ed7d9`.
- Workflow [51907237587](https://github.com/blessedb0/VoidLauncher/actions/runs/51907237587) **success**: `:app_void:testFullDebugUnitTest` passou após a migração do seletor de arquivos para Fragment Result.
- Autenticação e criação de conta usam `VoidAuthenticationHost`; `VoidAccountSpinner` não registra listeners globais de login/refresh.
- `VoidHomeHost.requestGameLaunch()` chama `launchSelectedInstance()` diretamente; o listener legado de lançamento permanece somente como adaptador de compatibilidade.
- `VoidInstanceSpinner` atualiza perfis por lifecycle (attach e `VoidHomeFragment.onResume`), sem `ExtraCore` para refresh.
- Telas de autenticação, modelos/serviços de conta, editor/seletor de instâncias, adapters, gerenciador de conteúdo, telas de instalação de modloaders e widgets de conta/instância estão em namespaces VOID.
- F3 segue normal conforme confirmação do usuário; não alterar.
- Não houve build integrada APK/NDK, teste físico, benchmark ou release.
- O editor de instâncias agora recebe a seleção de layout de controles via Fragment Result API; `VoidFileSelectorFragment` é a implementação VOID e a classe antiga permanece como fachada de compatibilidade, publicando também o evento legado para consumidores ainda não migrados.
- Próxima prioridade: substituir persistência estática de contas/instâncias por repositórios VOID com dependências injetadas, preservando JSON e caminhos de dados; depois concluir a auditoria visual de diálogos/controles. Não tocar nos arquivos da sessão Mesa.


> Atualizar ao final de cada lote relevante. Conferir os dados diretamente no GitHub antes de continuar.

## Estado de referência registrado

- Repositório: https://github.com/blessedb0/VoidLauncher
- Branch: `void-launcher`
- Último HEAD de código Java validado: `ba29b4c4983765cba97ed6a17afde144827ed7d9` (branch `void-launcher`), validado pelo workflow `VOID Java Unit Tests` run `51907237587`.
- Build integrada das alterações nativas recentes: pendente de confirmação.
- Teste em dispositivo das alterações nativas recentes: pendente.
- Release: não criar até validação e solicitação/etapa apropriada.

## Migração do seletor de arquivos para Fragment Result — 2026-12-26

- A implementação do seletor foi movida para `git.artdeell.voidlauncher.files.ui.VoidFileSelectorFragment`.
- `VoidInstanceEditorFragment` agora recebe o caminho selecionado por `FragmentManager.setFragmentResultListener`, sem consumir `ExtraCore.FILE_SELECTOR`.
- A classe histórica `git.artdeell.mojo.fragments.FileSelectorFragment` foi mantida como fachada de compatibilidade; o seletor publica o resultado novo e mantém temporariamente o evento legado para consumidores antigos.
- Java workflow [51907237587](https://github.com/blessedb0/VoidLauncher/actions/runs/51907237587) passou `:app_void:testFullDebugUnitTest`.
- Não houve build APK/NDK, teste físico ou benchmark. F3 não foi alterado.

## Trabalho recente registrado

- Contador de swaps EGL tornou-se opcional e desativado por padrão via `VOID_ENABLE_FPS_COUNTER`.
- Controle opcional de afinidade de CPU foi movido para uma ponte JNI mantida pelo VOID (`libvoidruntime.so`), preservando a preferência existente.
- Submódulo SDL aponta para o upstream oficial `libsdl-org/SDL`, revisão `c63845bd49c5a7667d1de0f6134f85ed1ccc8889`.
- Patch Android de gamepad do VOID: `app_void/src/main/jni/patches/sdl-android-gamepad.patch`.
- SDL deixou de ter vínculo direto intencional com MojoExec.
- NoBlocklist permanece removido da árvore/build conforme auditoria anterior.

## Atenção: não confundir implementação com validação

As alterações acima foram registradas no código e revisadas estaticamente. Não considerar a migração SDL, a ponte JNI ou o CMake validados até uma compilação limpa e testes no dispositivo. Não afirmar ganho de FPS sem medições antes/depois.

## Dependências ainda relevantes

A auditoria anterior registrou GLFW e MojoExec hospedados pela MojoLauncher, além de componentes/runtime e artefatos relacionados a Java Runtime, CacioCavallo, OpenAL, LTW e Mesa. Reconfirmar todos no HEAD atual antes de usar essa lista como inventário definitivo.

## Próxima etapa recomendada

1. Continuar a migração de subsistemas Java para contratos e implementações VOID, começando por autenticação/contas e gerenciamento de instâncias; mapear todos os callers antes de mover classes.
2. Completar a auditoria visual das telas secundárias e dos recursos gráficos, mantendo o padrão preto/branco e preservando telas que já funcionam.
3. Não alterar o F3: o usuário confirmou que está normal.
4. Não interferir na sessão ativa de Mesa; acompanhar a pipeline independente em paralelo sem editar seus arquivos.
5. Quando a etapa Mesa permitir, executar build integrada Android/NDK e regressão no aparelho: inicialização, login, instâncias, loja, controles, renderizadores, retomada de superfície e estabilidade.
6. Não criar release nem afirmar ganho de FPS sem validação real.

## Modelo para a próxima atualização

- HEAD/commit:
- Arquivos alterados:
- O que foi implementado:
- Build: não executada / falhou / passou (link e logs):
- Teste no dispositivo:
- Benchmarks:
- Problemas conhecidos:
- Próxima tarefa:


## Deep independence scan — 2026-12-25

- Latest inspected HEAD before scan: `92d25fc5ad34a9aa7bdc5e32a3a0d0f5471c8ee6`.
- Added `docs/INDEPENDENCE_DEEP_SCAN_2026-12-25.md` in commit `41604c3824e844325de12f85e66b837b1af05b34`.
- Tree contained 741 tracked files; 316 Java files remain under `git/artdeell/mojo`; 323 tracked paths match legacy Mojo/Pojav/MJ naming patterns (includes nested source paths and must not be interpreted as 323 independent code components).
- Confirmed remaining hard dependencies: MojoLauncher GLFW and MojoExec submodules; Mojo-hosted Java 8 runtime, CacioCavallo and OpenAL artifacts; Mojo JRE feed; legacy namespace/application IDs/provider authorities; Mojo companion package queries; legacy game-data path; MojoExec CMake/source modifications and `mojort` native target.
- SDL remains on official libsdl-org upstream with VOID patch.
- Keep README credits and third-party license files. Do not remove attribution to make the repo look clean.
- Do not globally rename 316 Java files. First map JNI, reflection, manifest, generated R imports and native symbol references; plan a staged package migration.
- Do not replace JRE feed or legacy storage path until signature/schema and user-data migration are understood.
- No build/device validation was run during this scan. No new FPS gain or runtime success is claimed.
- Next engineering priority: file-level MojoExec API/JNI caller map, then compare GLFW fork with official upstream and isolate VOID-specific Android patches.


## Deep native audit update (2026-12-25)

- Latest HEAD at start of this audit: `bcc7518d7a3ee536f70dcaeb09b3de18a2fb40cf`.
- Reconfirmed submodules: MojoLauncher GLFW at `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`; MojoLauncher MojoExec at `9ec4b836e93900135bad823eaac16ebc81cf6b98`; official SDL at `c63845bd49c5a7667d1de0f6134f85ed1ccc8889`.
- Read the pinned MojoExec Java binding, C header, main C source, Vulkan loader, affinity implementation, namespace helper and CMake. Seven Java JNI methods are declared; affinity is the only one migrated to VOID's bridge. Six remain coupled to MojoExec: EGL preparation, display params, custom Vulkan driver config, QGL config path, Vulkan preload and native library directory.
- The native bridge is not merely a convenience wrapper: it performs Android linker namespace setup, EGL loading, custom Vulkan driver isolation, SONAME/loader handling and QGL config redirection. Do not replace it with plain `dlopen` or rename the submodule.
- Read the GLFW fork history. Current pin's parent is `7900e19...`; the final pin adds only the MojoExec affinity hook. The Android fork is 18 commits ahead of its initial Android implementation commit and includes Android window/surface lifecycle, input queue, keyboard/IME, gamepad, clipboard, Vulkan and EGL behavior. Stock GLFW cannot safely replace it without reconstructing these changes.
- Created `docs/GLFW_MIGRATION_ANALYSIS.md` and `docs/MOJOEXEC_API_MAP.md` with commit and API maps.
- No runtime source or submodule pin was changed in this pass because removing MojoExec or switching GLFW without replacement would break EGL/Vulkan/input behavior. No build/device tests were run.
- Next implementation gate: implement and test a VOID-owned render-spec API first, then migrate the six remaining JNI methods in small functional slices. In parallel, extract GLFW Android deltas as a reproducible patch series against the identified upstream base.
- Do not change the independence estimate until source migrations and build/device validation are complete.


## VOID display metadata migration (2026-12-25; pending build/device validation)

- Migrated the app's display metadata setter away from MojoExec.
- `GameView.refreshSize()` now calls `VoidRuntimeBridge.setDisplayParams(width,height,refreshRate)`.
- Added thread-safe native state and JNI implementation: `void_runtime_display.h`, `void_runtime_display_internal.h`, `void_runtime_display.c`, `void_runtime_display_jni.c`.
- Added the new sources to the `voidruntime` shared library.
- CMake now patches GLFW's Android monitor source to use the VOID display metadata API rather than `mojoexec_renderspec` for width, height and refresh rate; GLFW links against `voidruntime`.
- This is one isolated MojoExec API migration. The upstream JNI setter and old render-spec fields remain in the submodule, but the app no longer calls the setter and GLFW no longer uses those three fields for monitor mode.
- No build/device test has been run. Do not call this a confirmed success or remove MojoExec.
- Next: clean CMake/Gradle build; verify JNI symbol load, GLFW monitor dimensions/refresh, renderer startup, surface resize and all supported ABIs. If the user confirms success, record the method/commit as a validated migration in memory.


## Additional build-configuration cleanup (2026-12-25)

- Fixed a malformed adjacent pair of Gradle project declarations in root `settings.gradle`: `include ':forge_installer'include ':glfw:jni_bindings'` is now two separate `include` statements.
- This was a source-level syntax correction discovered while reviewing the integrated build configuration after adding the VOID display JNI bridge.
- No Gradle build was run from this session; the correction remains pending CI/build validation.
- Latest commit after this correction: `938dad365c66af3513e78790cc3fbeba149feb13`.


## VOID GLES context selection decoupling (2026-12-25; pending validation)

- Verified call order in `GameRunner.launchGame()`: `GameRenderer.setupEnvironment()` applies renderer environment variables with Android `Os.setenv` before `maybeSetupRenderer()` calls native renderer setup.
- Added `app_void/src/main/jni/patches/glfw-gles-env.patch`, based on the pinned GLFW revision. It removes the MojoExec include from `src/android_window.c` and reads `VOID_FORCE_GLES_CONTEXT` / `VOID_GLES_VERSION` directly.
- Removed CMake's source rewrite of `mojoexec/mojoexec.c` that duplicated those environment exports.
- MojoExec is still required for EGL loading, Android linker namespaces, Vulkan driver isolation and native-library path handling. This change does not justify removing the submodule.
- Build and device validation are pending; do not update the 23% estimate yet.


## Renderer environment precedence (2026-12-25)

- `GameRunner.launchGame()` now applies version/mod-specific environment first, then applies the selected renderer environment.
- This guarantees `VOID_FORCE_GLES_CONTEXT` and `VOID_GLES_VERSION` are not accidentally overridden by a same-named value from a version manifest before GLFW creates the context.
- This ordering is part of the GLES decoupling contract; runtime validation remains pending.


## Current continuation point — 2026-12-25

- Code state before this documentation synchronization: `f41db920eb7df3b0310ee67b1ec03d0ffe65b9a7`, branch `void-launcher`.
- Added `app_void/src/main/jni/patches/mojoexec-void-runtime-bridge.patch`, pinned to MojoExec revision `9ec4b836e93900135bad823eaac16ebc81cf6b98`.
- The patch removes the MojoExec render-spec structure/global and native-directory global from the built interface; its namespace helper now obtains the path from `void_runtime_paths`.
- `GameRenderer.setRendererLibraryPath()` now calls `VoidRuntimeBridge.setNativeLibraryDir()`. The MojoExec target links to `voidruntime` for compatibility JNI adapters.
- Legacy display/path/affinity JNI entry points forward to VOID-owned state; MojoExec's original `affinity.c` is excluded from its native target.
- The MojoExec `prepareEgl` legacy GLES/version parameters are retained for JNI compatibility but ignored. GLFW uses VOID process environment configured before native renderer setup.
- The GLFW patch `glfw-gles-env.patch` removes MojoExec's header dependency from Android window context selection.
- Validation has NOT been run. Do not claim a successful build, do not update the 23% estimate, and do not create a release.

### Exact next engineering action

Review the generated MojoExec patch against the pinned submodule source and run a clean manual Android build without publishing a release. If the build passes, test GL4ES, LTW, Mesa/Zink where supported, custom Vulkan driver setup, renderer fallback, game startup and display resizing on Android. Only after that should the EGL/Vulkan loader replacement continue. Do not delete MojoExec or change its pin yet.


## Vulkan configuration migration — 2026-12-25

- Added `void_runtime_vulkan_config.h/.c` and JNI bridge methods for custom Vulkan driver configuration and QGL config path.
- `GameRenderer.overrideVulkanDriver()` now configures the driver through `VoidRuntimeBridge`; the app no longer calls MojoExec's configuration setters.
- The pinned MojoExec patch removes its static `driver_lib`, `driver_path` and `config_override` state. The loader reads immutable VOID-owned snapshots; legacy JNI setters forward to the VOID provider.
- Internal custom-driver namespace label is `void-runtime-vulkan-driver`; the private Vulkan loader SONAME is `libvoidvulkan.so`.
- Active app-facing MojoExec Java calls are now `prepareEgl` and `preloadVulkan`. The actual loader implementation and linkerhook remain third-party.
- Validation has NOT been run. Independence remains 23%; do not publish a release.

### Updated continuation point

Code HEAD before this documentation update: `7024b68d5d1d68974ed54ed44a0aa76eff5a736a` on `void-launcher`. Next, review the complete pinned patch and perform one clean Android build with release publishing disabled, then test EGL/Vulkan startup and renderer fallbacks on-device. Do not remove MojoExec or alter the submodule pin before those tests.


## Vulkan config migration and CI release guard — 2026-12-25

- Added `void_runtime_vulkan_config.h/.c` and JNI methods for custom Vulkan driver library/search path and QGL config path.
- `GameRenderer.overrideVulkanDriver()` now configures those values through `VoidRuntimeBridge`; patched `vulkan_loader.c` reads VOID-owned snapshots.
- The internal driver namespace is named `void-runtime-vulkan-driver`; the isolated Vulkan loader SONAME is `libvoidvulkan.so`.
- Active app-facing MojoExec Java calls are now `prepareEgl` and `preloadVulkan`; the loader, namespace helper, linkerhook and QGL interception remain third-party.
- Workflow dispatch now exposes `publish_release`, defaulting to `false`. APKs can be built and uploaded as workflow artifacts without creating or updating releases.
- Code HEAD before this documentation update: `bfd36470d5895d6de44a9db89659dcdb8719691c` on `void-launcher`.
- No build or device validation has run. Keep the independence estimate at 23%; do not create a release.


## Integrated build attempt — 2026-12-25

- Current code HEAD: `d30f92e16fa6ca40a4f92084e1d1bb93aad963b6` on `void-launcher`.
- Build-only workflow run: [51836753091](https://github.com/blessedb0/VoidLauncher/actions/runs/51836753091).
- The run stopped at **Get Mesa** before CMake/Gradle compilation because the workflow's `MESA_ACTIONS` secret was empty: the action reported `Input required and not supplied: github_token`.
- This is a CI credential/configuration blocker, not a compiler result. The native patch has therefore NOT been build-validated.
- No APK was produced by this run and no release was created. `publish_release` defaults to `false`; release metadata and publication are gated behind explicit opt-in.
- To retry, configure a repository Actions secret named `MESA_ACTIONS` with read access to the external Mesa artifact repository. Do not paste the token into chat.


## Mesa independence continuation — 2026-12-25

- Re-read the branch documentation and Android workflow. Branch HEAD at the start of this pass was `cbfb20750db50b7261ca473782dbb853b350efba`.
- Confirmed the failing `Get Mesa` step downloads a prebuilt `mesa-aar` artifact from `MojoLauncher/mesa-unified2`, branch `mojo/26.3`, into `app_void/libs`. Gradle's local AAR/JAR fileTree then consumes it.
- Mesa itself is an independent open-source graphics project. The Mojo coupling is the prebuilt artifact's host/build pipeline, not ownership of OpenGL, Vulkan or Mesa.
- The artifact repository is not publicly readable from the current GitHub connection, and the AAR is not checked into this repository. Its exact libraries, ABI set, SONAMEs, transitive dependencies and build options are therefore not yet verified.
- Added `docs/MESA_VOID_MIGRATION.md` with the ownership boundary, official Android NDK/Meson source-build approach, required artifact inspection and validation gates. Updated the dependency and independence docs to remove the incorrect instruction that the user must create a token.
- No manual user action is required now. Do not create a `MESA_ACTIONS` token. Do not remove the existing Mesa step until a compatible VOID-built AAR is ready.
- Official build reference: https://docs.mesa3d.org/android.html. The documentation confirms Mesa can be cross-compiled out-of-tree with Meson and the Android NDK, with driver selection based on the target hardware.
- No build or device test was run; the 23% estimate remains unchanged. No APK or release was created.
- Next: trace all Mesa library/driver names and loader paths in the app, determine required GPU/ABI targets, then implement the source build and AAR packaging in CI.


## Android linker namespace research — 2026-12-25

- Revalidated branch HEAD before this pass: `5aedd229eefbe0f14e3fc859b85a21cc28d6cfe0`.
- Read the exact pinned MojoExec namespace implementation and its helper sources: `nsbypass.c`, `func_locator.c`, `fake_dlfcn.c`, `mojoexec.c`, and `vulkan_loader.c`.
- Confirmed from Android NDK documentation that `android_dlopen_ext` is public, but `ANDROID_DLEXT_USE_NAMESPACE` is explicitly internal and there is no NDK API for creating/managing namespaces.
- AOSP source exports internal `android_create_namespace` / `android_link_namespaces` operations through `libdl_android`; this is not a stable third-party NDK contract.
- MojoExec locates private linker entry points through process-map/ELF symbol inspection, with an alternate arm64 locator. It creates shared-isolated namespaces and links selected loader/native-loader libraries. This behavior is Android/OEM-sensitive and must not be copied or replaced with plain `dlopen`.
- Traced `GLESRenderSpec.setupRenderer()`: namespace bypass is determined by the provider. Native GLES and external ANGLE do not require it; system ANGLE does. Future fallback logic must preserve this provider contract.
- Updated `docs/MOJOEXEC_REPLACEMENT_SPEC.md` with the AOSP/NDK boundary, upstream behavior, VOID design constraints and validation gate.
- No runtime source code changed; no build/device test was run. Independence remains 23%.
- Next: define a VOID-owned namespace capability interface and Android/OEM test matrix. Build an independent backend without porting MojoExec's ELF scanner/locator; do not remove MojoExec until EGL and Vulkan behavior is validated.


## 2026-12-25 — VOID-owned EGL preload implementation added (pending validation)

- Current branch at start: `void-launcher`, HEAD `aee45d02024e8f12aa6c31097c1280e6438a9186`.
- Added a VOID-owned GLES client loader for providers that do not require an isolated linker namespace.
- `GLESRenderSpec.setupRenderer()` now uses `VoidRuntimeBridge.prepareGlesClient()` when `requiresNamespace() == false`; System ANGLE continues using the existing MojoExec namespace path.
- GLFW's Android EGL client lookup is patched to prefer the retained VOID GLES client handle, then fall back to MojoExec for the isolated-namespace case.
- Added CMake patch application guarded by reverse-check / forward-check against the pinned GLFW submodule.
- Scope is intentionally limited: no change to Vulkan, namespace creation, renderer selection, or Minecraft graphics settings.
- Status: source changes prepared; clean build, patch application, ABI compile, and Android renderer tests are still required. Independence remains 23% until validation.


## 2026-12-25 — GLES client loader validation note

- The standalone C loader source was compiled on the host with C11, `-Wall -Wextra -Werror` and linked against `dl` / pthread.
- Smoke test passed: null and empty path rejection; successful dynamic load; repeated same-path call is idempotent; failed replacement returns false and leaves the previous handle accessible.
- This is host-level validation of the C state/loader logic only. It is not an Android NDK build, does not validate JNI symbol packaging or CMake patch application, and does not prove Native GLES / External ANGLE startup on a device.
- Current independence score remains 23% pending Android integration validation.


## 2026-12-25 — GLFW primary EGL loader wired to VOID GLES client

A follow-up source trace found that GLFW's primary Android hook `_glfwLoadEglAndroid()` in `src/android_init.c` also calls `mojoexec_acq_egl_handle()`. The first GLES-loader patch had only changed the later `window->context.egl.client` fallback in `src/egl_context.c`, so that alone would not fully remove the MojoExec handle lookup for ordinary providers. The patch now updates both hooks: prefer the retained VOID GLES client handle, then fall back to MojoExec for System ANGLE / isolated namespace providers. This correction is source-reviewed against the exact pinned GLFW revision; it has not yet been built or device-tested.


## 2026-12-25 — System Vulkan loader decoupled from MojoExec (pending validation)

- Added `void_runtime_has_custom_vulkan_driver()` to the VOID Vulkan configuration module.
- Patched GLFW's Android Vulkan hook to return NULL when no custom Vulkan driver is configured. GLFW then uses its existing Android system-loader fallback (`libvulkan.so`).
- If a custom driver is configured, the original MojoExec namespace/driver path remains intact.
- Source trace: `GameActivity.onCreate()` calls `GameRenderer.overrideVulkanDriver()` only when `PREF_ZINK_PREFER_SYSTEM_DRIVER` is false; that method writes the selected driver into VOID-owned config state.
- No custom driver behavior was removed. No Android build or device test has yet run.

## Java runtime feed audit continuation — 2026-12-25

- Inspected `NewJREUtil.java`, `SignatureCheckUtil.java`, `MultiRTUtils.java`, `Runtime.java`, `DownloadUtils.java`, `Architecture.java`, the bundled `cert.pem`, Gradle runtime packaging and the external dependency inventory.
- Added `docs/JRE_RUNTIME_FEED_MIGRATION.md` (commit `f2f21bc4abba2df78a4da8d1655489e35eecb8f9`) with the exact Java 17/21/25 feed paths, signature-bundle format, RSA-4096/SHA256 verification path, architecture labels, 72-hour check interval, fallback behavior and migration gates.
- Confirmed the current trust anchor certificate identifies MojoLauncher. The updater extracts its public key and verifies the archive bytes; changing only the feed URL would retain the old signing trust. A VOID-controlled signing key and reproducible archive pipeline are required before migrating the feed.
- Java 8 is a separate Gradle-packaged artifact and must be migrated independently; it is not handled by this runtime updater.
- Linked the new audit from `docs/EXTERNAL_DEPENDENCIES.md` (commit `a071860b0b27e5449c0fabd6c48792c2dbf9763e`).
- No application code, trust key, runtime URL, dependency pin, APK or release was changed. No build or device test was run. Independence remains 23%.
- Next: establish the runtime source/build provenance and a VOID-owned signing/release process, then implement a backwards-compatible client transition. Do not replace the feed or bundled certificate until those prerequisites are proven.

## Java 8 runtime provenance continuation — 2026-12-25

- Audited the public source repository `MojoLauncher/android-openjdk-build-multiarch`, its `buildjre8` workflow and build/repack scripts.
- GitHub identifies it as a fork of `PojavLauncherTeam/android-openjdk-build-multiarch`, whose parent is `BoardwalkApp/boardwalk2-openjdk-build`.
- Verified the currently published `rolling/jre8-pojav.zip` asset SHA-256 is `a97cf40dc2eb1e642c3b5188260d7c42908a8f603556cc52492bf29d03eab6b3`, matching the existing checksum in `app_void/build.gradle`.
- Traced the workflow: four Android ABI builds are combined into a universal archive plus architecture-specific bin archives. `clonejdk.sh` shallow-clones OpenJDK branches without pinning commit SHAs; `buildjdk.sh` applies Android patches but logs and continues on patch failures. The `rolling` release is mutable, although the app's fixed checksum protects this particular build from silently consuming changed bytes.
- Added the Java 8 source/build provenance, reproducibility gaps and VOID migration design to `docs/JRE_RUNTIME_FEED_MIGRATION.md` in commit `c28e898a10ff9c44ca7b894b0c42571903bc99d8`.
- No app code, runtime URL, checksum, archive or dependency was changed. No build or device test was run. Independence remains 23%.
- Next: design the VOID-owned reproducible OpenJDK 8 build pipeline with pinned source commits, pinned toolchain/NDK, strict patch application, explicit notices and multi-ABI archive validation. Preserve the current verified artifact as baseline until replacement passes Java startup and Minecraft compatibility tests.

## AWT/audio dependency audit continuation — 2026-12-25

- Audited the Gradle coordinates and public upstream metadata for CacioCavallo, CacioCavallo17, OpenAL Android AAR, and the portrait SDP/SSP libraries.
- Confirmed the CacioCavallo dependency is a GPL-2.0 MojoLauncher fork of PojavLauncherTeam's CacioCavallo. The exact pinned commit includes the `libpojavexec_awt.so` → `libmojoawt.so` rename; the fork history also contains functional Android AWT/window/native-library changes, so an older upstream JAR is not a safe drop-in replacement.
- Confirmed the OpenAL Android packaging repo uses official OpenAL Soft and Google Oboe submodules at pinned commits. The coupling is primarily its Android AAR wrapper/build distribution, so reproducing that wrapper is more appropriate than replacing OpenAL Soft itself.
- Confirmed `portrait-sdp` and `portrait-ssp` are archived MIT forks of Intuit's projects and are portrait-specific. They are only removable after a full resource-reference search proves no remaining use.
- Added the findings and migration gates to `docs/EXTERNAL_DEPENDENCIES.md` in commit `7f46056b76f9fd1cb0dee513d4a1df7bbf10003d`.
- No app dependency or source code was changed; no build/device test was run. Independence remains 23%.
- Next: map all Cacio AWT/JNI entry points and native library dependencies, then inspect the OpenAL wrapper build/ABI outputs. Do not swap JAR/AAR artifacts until the replacement is functionally and license-compatible.

## MojoExec pinned-source contract audit — 2026-12-25

- Inspected the exact submodule source at `MojoLauncher/mojoexec@9ec4b836e93900135bad823eaac16ebc81cf6b98`, including CMake, JNI binding, namespace loader, Vulkan loader, affinity code and the VOID bridge patch.
- Added `docs/MOJOEXEC_PINNED_SOURCE_AUDIT.md` in commit `a1517bb34429666f3a7c1598b269fe03883c550b`.
- Confirmed the bridge has moved display metadata, native-library path state and affinity preference/state into VOID-owned code, but still retains MojoExec's private linker namespace machinery, EGL fallback, custom Vulkan driver loader/QGL hook and compatibility JNI class. It is therefore a partial boundary migration, not a full MojoExec replacement.
- GLFW submodule remains pinned to `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`; its repository head has later commits, including asynchronous window visibility and an affinity hook. Do not update the pin blindly: review changes against the VOID CMake source integrations first.
- The current GLFW fork contains required Android-specific platform behavior and fixes; stock upstream GLFW is not a drop-in replacement. The existing `docs/GLFW_MIGRATION_ANALYSIS.md` captures the source-history and staged rebase strategy.
- No application/runtime implementation or dependency pin was changed. No Gradle/CMake Android build or device test was run. Independence remains 23%.
- Next engineering gate: obtain a fresh initialized submodule checkout in CI and verify all CMake patch checks/applications, then run the Android NDK build before making any native migration claim.

## Verified Java ownership migration — 2026-12-25

- Added VOID-owned progress subsystem:
  - `app_void/src/main/java/git/artdeell/voidlauncher/progress/VoidProgressManager.java`
  - `VoidProgressListener.java`
  - `VoidTaskCountListener.java`
- `git.artdeell.mojo.progresskeeper.ProgressKeeper` is now a deprecated compatibility facade only; state and listener logic are delegated to VOID. Legacy listener interfaces extend VOID interfaces. Removed obsolete `ProgressState.java`.
- Replaced stale `MojoApplication` executor references in 24 Java files with `git.artdeell.voidlauncher.VoidApplication.sExecutorService`. This fixes the incomplete prior removal of MojoApplication without restoring a Mojo-named compatibility class.
- Added `VoidProgressManagerTest` with four tests for start/update/end notifications, late-listener snapshots, task-count listener self-removal and wait-until-done behavior.
- CI initially exposed 64 compiler errors from the stale MojoApplication references; all were corrected. A later test run exposed one incorrect test expectation (the manager correctly sends an initial ended callback to a listener registered while idle); the test was corrected to send a separate update after start.
- Successful validation: GitHub Actions run `51842956660`, commit `9e267975c394f3cf9482f98d7ebd53de434aa06d`, `gradle :app_void:testFullDebugUnitTest` passed. This compiled app and unit-test Java sources. No APK assembly, CMake/NDK build, or device test was run.
- Independence score updated from 23% to **24%**; Java application layer from 25% to **28%**. The increase is intentionally limited: most Java packages, Android identity, MojoExec/GLFW native code and build/runtime supply chain remain inherited.
- Test-only workflow added at `.github/workflows/void-java-tests.yml`; it does not create APKs or releases.
- Latest code-validation commit: `9e267975c394f3cf9482f98d7ebd53de434aa06d`. Latest status-documentation commit: `cd7e737b3a9dcab0617317b32a5a55e4ef92a56b`.
- Next: perform a full Android APK assembly after auditing the existing application executor lifecycle and submodule patch integration. Then migrate another bounded Java subsystem using the same rule: implementation moved to VOID, legacy API only as a temporary adapter, tests before score changes.


## Current continuation point — 2026-12-25, VOID runtime ownership batch

- Repository: blessedb0/VoidLauncher; branch: void-launcher.
- Current code commit: cfc81c06fdb230c3b799dabbaf7792fc18080b3d.
- Runtime architecture is now centered on git.artdeell.voidlauncher.runtime:
  - VoidRuntimeDescriptor
  - VoidArchivePathPolicy
  - VoidRuntimeManager
  - VoidRuntimeUpdateCoordinator
  - VoidRuntimeSignatureVerifier
  - VoidRuntimeDownloader
- Legacy entry points MultiRTUtils, NewJREUtil and SignatureCheckUtil now delegate through deprecated compatibility facades. Existing call sites are preserved.
- Runtime installation now validates tar paths/symlinks and prepares the full runtime in a staging directory before replacing the installed version. A previous runtime is retained in a backup and restoration is attempted if activation fails.
- Runtime downloader no longer uses the general legacy DownloadUtils; it has a VOID-specific HTTPS transport with bounded metadata response size, timeouts, cancellation and progress reporting.
- The current runtime feed and public signing certificate remain MojoLauncher-hosted intentionally. Java 8 packaged runtime also remains Mojo-hosted. No new VOID signing key or archive distribution pipeline is present yet.
- All four runtime migration validation runs passed: 51844579434, 51844943980, 51845195273 and 51845432003. The final run validated the staged pre-activation preparation/rollback correction.
- Validation scope is limited to gradle :app_void:testFullDebugUnitTest. No APK assembly, Android NDK/CMake build, or device regression test has been performed for this batch.
- Independence estimate: overall 27%, Java application layer 38%, after the four successful runtime migration test runs. Do not claim 40% overall or Uptodown acceptance.
- Next priorities: (1) reproduce and sign runtime packages with a VOID-controlled pipeline, replacing feed and trust root together after migration testing; (2) rebuild the packaged Java 8 runtime from pinned OpenJDK sources; (3) perform a full Android/NDK build and device regression; (4) continue GLFW/MojoExec separation; (5) plan Android application ID/namespace migration with upgrade/data continuity.

- Latest runtime migration test: GitHub Actions run 51845432003 passed at commit cfc81c06fdb230c3b799dabbaf7792fc18080b3d; gradle :app_void:testFullDebugUnitTest completed successfully. No APK/native/device validation was included.


## Current continuation point — 2026-12-25, runtime consumer integration

- Repository: blessedb0/VoidLauncher; branch: void-launcher.
- Latest code HEAD: f683a66f9a695bd4d0a5c31f332977da218cd9e2.
- Runtime and progress consumers were migrated to direct VOID-owned APIs in 13 Java files: GameRunner, JavaRunner, AWTActivity, Tools, RTRecyclerViewAdapter, RTSpinnerAdapter, InstanceEditorFragment, ProgressLayout, DownloaderProgressWrapper, LauncherActivity, SearchModFragment, SelectAuthFragment and ModItemAdapter.
- Legacy MultiRTUtils and ProgressKeeper remain compatibility facades; do not remove until a repository-wide call-site audit confirms no remaining active dependencies.
- Successful CI: run 51851008036, commit f683a66f9a695bd4d0a5c31f332977da218cd9e2; gradle :app_void:testFullDebugUnitTest completed with BUILD SUCCESSFUL.
- No APK assembly, CMake/NDK build, or Android device regression was performed. The runtime manager's Android archive installation and game startup paths remain pending device validation.
- Current estimate: **28% overall**, **42% Java application layer**. The target of 40% overall has not been reached. These are engineering estimates, not evidence of Uptodown acceptance.
- Remaining hard blockers: Android namespace/application ID/provider authority strategy; MojoExec and Mojo-hosted GLFW integration; Mojo-hosted Java runtime feeds/certificates and Java 8 package; inherited Cacio/OpenAL/LTW/Mesa build artifacts; remaining legacy Java packages; no clean integrated Android build/device regression.
- Next: audit all remaining active calls to MultiRTUtils/legacy progress interfaces, then choose a bounded migration with tests. In parallel, prepare a VOID-controlled Java runtime distribution/signing pipeline; do not switch feed or trust root until compatibility and rollback are tested.


## Current continuation point — 2026-12-25, VOID network and file-integrity ownership

- Repository: `blessedb0/VoidLauncher`; branch: `void-launcher`.
- Latest code HEAD: `4fc4c15826d7bf3a15445548d35d0d67513c8e30`.
- Latest successful CI: run `51857080829`, commit `4fc4c15826d7bf3a15445548d35d0d67513c8e30`; the exact task `gradle :app_void:testFullDebugUnitTest` finished with `BUILD SUCCESSFUL`.
- The shared network transport is now `git.artdeell.voidlauncher.net.VoidHttpDownloader`. It handles HTTP/HTTPS, bounded HTTPS metadata, HTTPS-only runtime archive downloads, progress callbacks, cancellation, content-length and injector ping. It has no dependency on Android UI or legacy `Tools`.
- `VoidRuntimeDownloader` delegates to the common transport while keeping runtime-specific HTTPS restrictions and a 1 MiB metadata cap. Runtime signatures are still checked by `VoidRuntimeSignatureVerifier` against the currently bundled MojoLauncher public certificate.
- `VoidDownloadFeedback` is the VOID-owned transfer callback. The old nested `Tools.DownloaderFeedback` and `git.artdeell.mojo.progresskeeper.DownloaderProgressWrapper` remain only for compatibility. `DownloadUtils` delegates core network operations to the VOID transport.
- SHA-1 file verification and five-attempt retry semantics moved to `VoidFileIntegrity` and `VoidVerificationException`. The direct consumers are `InstanceInstaller`, `ModpackInstaller` and `MoJsonDownloader`; the old `DownloadUtils.ensureSha1` facade translates the exception type for any remaining callers.
- Tests include local HTTP text/file transfer and monitored progress, scheme rejection, runtime HTTPS restriction, known SHA-1 vectors, uppercase hex, malformed checksums, successful retry and the existing five-attempt limit.
- No APK assembly, CMake/NDK build, or Android device validation has been performed for this batch.
- Independence estimate after this batch: **29% overall**, **45% Java application layer**. These are engineering estimates, not evidence of Uptodown acceptance. The targets remain 40% overall and 80% overall.
- Remaining key dependency: the Java 17/21/25 runtime feed and signing certificate are still MojoLauncher-hosted; Java 8 runtime artifact is also still Mojo-hosted. Do not change the production feed or certificate before a VOID-controlled, reproducible signing and distribution pipeline and backward-compatible transition are in place.
- Next targets: audit and migrate the remaining download/cache helpers only where callers justify it; prioritize a reproducible VOID Java runtime supply chain and then native/Android identity work. Preserve all third-party licensing and avoid unvalidated submodule changes.


## Current continuation point — 2026-12-25, SDP/SSP resource dependency migration

- Confirmed code HEAD before this batch: `9a5f372dbfce2626c6efc7d13bf076b262fb6f3a`.
- Audited the 351 Java source files and 228 app XML resources for static SDP/SSP references. The active uses are Android dimensions and text sizes in XML/Java, not third-party Java classes.
- Verified all four activities in `AndroidManifest.xml` use `sensorLandscape`.
- Inspected the pinned PojavLauncherTeam resource forks: `portrait-sdp` commit `ed33e89cbc7b8384ab19c064acf822a1e69de023`; `portrait-ssp` commit `6c02fd739b9dbe756073e5e519d89d4f2a4f7778`. Their Gradle resource generators label the base `values/` entries as landscape fallback (`Ndp` and `Nsp`); the scaled `values-sw...dp-port` files are portrait-only.
- Planned change removes the two JitPack artifacts and defines the exact base fallback keys locally in `values/void_scalable_dimensions.xml`; all existing layout/Java resource names remain compatible. Intuit's MIT notice is retained under app assets/licenses.
- CI workflow path filters now include app resources, manifest, Gradle and app license notices, in addition to Java files.
- CI passed: GitHub Actions run `51859529480`, commit `00342578464868e64fc7d767ed76f036712f292b`; `gradle :app_void:testFullDebugUnitTest` reported `BUILD SUCCESSFUL` in 37 seconds. This covers Java compilation and app resource processing used by the unit-test task. No APK assembly, CMake/NDK build or Android device test was performed.
- Independence estimate held at **29% overall**, **45% Java layer** until CI confirms the resource merge/compilation.


## Current continuation point — 2026-12-25, removal of unused runtime/progress facades

- Code commit: `36862e68d94fbe9a0ff2d2fdc9f1aed64e7b2c0f`.
- GitHub Actions run `51862322298` passed; `gradle :app_void:testFullDebugUnitTest` completed with `BUILD SUCCESSFUL`. No APK assembly, CMake/NDK build or Android device test was performed.
- Migrated the last active legacy progress consumer in `AccountSpinner` to `VoidProgressManager.waitUntilDone`.
- Removed unreferenced compatibility facades `ProgressKeeper`, `ProgressListener`, `TaskCountListener`, `DownloaderProgressWrapper`, `NewJREUtil`, `SignatureCheckUtil`, `MultiRTUtils` and `multirt.Runtime`.
- Removed the unused nested `Tools.DownloaderFeedback` API and old monitored-download overload from `DownloadUtils`. Active call sites already implement/use `VoidDownloadFeedback`.
- Preserved the active runtime-management UI classes `MultiRTConfigDialog`, `RTRecyclerViewAdapter` and `RTSpinnerAdapter`; they use VOID runtime manager/descriptor APIs directly.
- Renamed the runtime updater entry point to `VoidRuntimeUpdateCoordinator.updateRuntimeIfNeeded`; `MoJsonDownloader` calls it directly. No `NewJREUtil` class remains.
- The compatibility cleanup does not affect the runtime distribution feed/certificate, which remain MojoLauncher-hosted; Java 8 APK runtime packaging is also still external.
- Independence estimate held at **29% overall**, **45% Java application layer** pending the next validated batch.
- Next: continue the source-level audit of legacy download/cache/integrity helpers. Retain `DownloadUtils` methods still used by active install/store/game-download paths; avoid replacing a facade that still backs functional consumers without a tested alternative.


## Current continuation point — 2026-12-26, transactional VOID downloads

- Latest code HEAD: `7f79e28c0f9c3a01f301807c2ac5794e9a16d497`.
- GitHub Actions run `51874547414` passed on this exact commit; `gradle :app_void:testFullDebugUnitTest` reported `BUILD SUCCESSFUL`.
- `VoidHttpDownloader.downloadFile` and monitored file downloads now write to temporary sibling files, sync completed bytes, verify HTTP Content-Length where available and publish only after successful completion.
- Failed HTTP responses, interrupted transfers and truncated bodies no longer truncate or replace a previously valid destination. Same-directory rename is used for publication; a backup/restore fallback protects the previous file if direct replacement is unavailable.
- Added regression tests for HTTP 503, truncated response bodies, monitored failure, preservation of the existing file and cleanup of temporary files.
- The test workflow compiles app Java sources and unit tests. It does not assemble an APK, compile CMake/NDK native code or validate on Android hardware.
- No APK/release was generated.
- Independence remains **29% overall**, with **46% Java layer** and **6% build/runtime supply chain**. The reliability change does not count as a major independence percentage increase.
- The previous failed CI attempt `51874046830` exposed the missing truncated-body check; the follow-up test then exposed a misplaced scope reference, which was corrected before the passing run. Keep the failure history visible rather than describing the first attempt as successful.
- Next: continue auditing the remaining legacy download/cache helpers and move their actual behavior into VOID-owned modules only where call sites and compatibility contracts are understood. Do not change the runtime feed/certificate or native renderer path without a reproducible replacement and validation.


## VOID-owned architecture resolver hardening — 2026-12-26

- Code commits: `49227bc17e5bff132b1cf80d9ee3068ced216520` and `1bbdd6eacd4f80baa7214aa06b9d6ec3215d55de`.
- Reworked `VoidArchitecture` so ABI selection is independently testable and no longer silently classifies unknown/missing ABI lists as ARM.
- ABI resolution inspects the complete supported list and preserves x86 detection when the native ABI appears after a compatibility ABI.
- `archAsInt` now handles null/blank values safely and uses locale-independent normalization.
- The old `git.artdeell.mojo.Architecture` entry point remains as a deprecated compatibility facade; all constants and methods delegate to `VoidArchitecture`.
- Added unit tests for ARM/ARM64/x86/x86_64 selection, mixed ABI ordering, unknown/missing ABI values, null input and legacy facade delegation.
- GitHub Actions run `51877967950` was queued for commit `1bbdd6eacd4f80baa7214aa06b9d6ec3215d55de`; its result must be checked before recording test success.
- No APK assembly, native CMake/NDK build or Android device test was performed by this batch.
- Keep the overall independence estimate at **29%** until this batch and other source migrations complete the required integrated validation.


### Architecture batch CI outcome

- Run `51877862485` on commit `49227bc17e5bff132b1cf80d9ee3068ced216520` passed `gradle :app_void:testFullDebugUnitTest`.
- Run `51877967950` on commit `1bbdd6eacd4f80baa7214aa06b9d6ec3215d55de` failed during Java compilation because the concurrent store-adapter migration in `ModItemAdapter.java` referenced `SelfReferencingFuture` without its required import. The compiler reported five errors in that file; none referenced `VoidArchitecture` or its compatibility facade.
- The store-adapter import was corrected separately in commit `9a791f9314d2ffea5d70fe34db820fda1aaf3bb9`.
- Integrated rerun `51878107171` is running on that corrected HEAD and includes the architecture changes. Check its final conclusion before declaring the final adapter commit validated.


## VOID-owned Android storage policy extraction — 2026-12-26

- Code commit: `3d1a8e642fcd9cf3e8a34a1132da21c7113aecbd`.
- Added `VoidStoragePaths` under the VOID-owned `git.artdeell.voidlauncher.storage` package.
- `Tools.getAppStorageRoot` now delegates to the VOID storage policy instead of embedding Android storage selection in the legacy utility class.
- Android 10+ continues to use `Context.getExternalFilesDir(null)`.
- Android 5–9 preserves the existing shared-storage `games/PojavLauncher` path only while that directory is mounted. This is a deliberate data-compatibility boundary; no user data was moved or deleted.
- Added five unit tests for modern storage selection, legacy path compatibility, unmounted/missing storage and no unintended fallback on modern Android.
- GitHub Actions run `51878591098` was queued for the code commit. Its final result must be checked before marking the migration validated.
- No APK assembly, native build or Android device test was performed.
- Overall independence remains **29%** pending validation and broader native/runtime/package migrations.


## VOID visual identity and Java ownership batch — 2026-12-26

Code commits:
- `6e2ef985ad648b1987e45757fbbfd2b6516496e3` — monochrome design tokens, renamed launcher layouts, VOID navigation controller and shared preference-list decorator.
- `8e8ea048e54e09c72a6bcb0fb988aac4d8c228cc` and `7c1c6d4eb96f66815748bc942ebde04ae1d57404` — landscape wordmark/subtitle, accessible nav rows, consistent ripple selection and account-spinner background preservation.
- `47f9f79cdf02c406627322623db38d507597d193`, `8fad3f04770af6a1134932d4fcd696d67f27a661`, `b0f99f8c8b06d43569d6fa4622f2c501aca86d82` and `16fec7e77c98e2e285b942c876be083fa2a191a1` — migrated the shared settings base, permission-host boundary, settings child fragments and back-button preference into the VOID namespace; removed the legacy back-event dependency and stale listener cleanup.

Confirmed:
- Both `activity_mojo_ui.xml` variants are gone; the app now uses `activity_void_launcher.xml` for portrait and landscape.
- No old `LauncherPreferenceFragment.java` or `BackButtonPreference.java` remains in the source tree.
- The five settings child fragments extend `VoidPreferenceFragment`; all six preference XML screens inflate `VoidBackButtonPreference`.
- The navigation controller and preference decoration are VOID-owned; the current Android namespace and generated `R` namespace remain legacy and have deliberately not been changed in this batch.

CI:
- UI/resource batch passed: **51899331643**, **51899454803**, **51899486028**.
- Preference-host migration passed: **51899883131**.
- Back-action migration passed: **51900111778** on commit `16fec7e77c98e2e285b942c876be083fa2a191a1`.
- Keep failed-run history visible: **51899734959** failed on an incomplete `getLauncherActivity()` migration; **51900021248** failed on a stale `mBackPreferenceListener` cleanup reference. Both were corrected in subsequent commits and the corrected HEAD passed.
- No APK assembly, native build, renderer launch, device regression or release was performed. The separate Android workflow remains blocked at the Mesa artifact retrieval stage; do not interpret Java unit-test success as an installable build.

Next:
1. Audit the remaining in-game F3/overlay branding and identify its actual source before editing native/submodule code.
2. Continue Java ownership migrations in coherent groups; avoid global package renames.
3. Keep Android namespace/application ID and data migration as a coordinated future change.
4. Do not claim 100% until the independent runtime/artifact pipeline, clean integrated APK build and device regression gates pass.
