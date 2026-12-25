# VOID Laucher — Handoff de sessão

> Atualizar ao final de cada lote relevante. Conferir os dados diretamente no GitHub antes de continuar.

## Estado de referência registrado

- Repositório: https://github.com/blessedb0/VoidLauncher
- Branch: `void-launcher`
- Último HEAD consultado ao criar este handoff: `68ae245ed3b639caa3c38970f0be7d60e9c9d617`
- Build integrada das alterações nativas recentes: pendente de confirmação.
- Teste em dispositivo das alterações nativas recentes: pendente.
- Release: não criar até validação e solicitação/etapa apropriada.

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

1. Conferir o CMake completo e o bloco de aplicação do patch SDL.
2. Executar uma build Android limpa pelo workflow existente.
3. Investigar e corrigir erros de compilação sem gerar releases.
4. Testar no aparelho: inicialização, controles touch, joystick físico, renderizadores disponíveis, retomada de superfície e estabilidade.
5. Medir frame time/FPS antes e depois das otimizações em condições comparáveis.
6. Atualizar os documentos de independência e este handoff com evidências reais.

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
