# Componentes upstream e compatibilidade

O VOID Launcher tem identidade, interface e evolução próprias, mas ainda utiliza componentes nativos e módulos de terceiros derivados do ecossistema MojoLauncher/PojavLauncher.

## Submódulos Git

| Diretório | Origem | Função |
|---|---|---|
| `glfw/` | MojoLauncher/glfw | Integração GLFW e contexto gráfico Android |
| `mojoexec/` | MojoLauncher/mojoexec | Camada nativa de execução |
| `sdl/` | MojoLauncher/MojoSDL | Integração SDL |
| `NoBlocklist/` | MojoLauncher/NoBlocklist | Componente auxiliar de compatibilidade |

As URLs e revisões são controladas por `.gitmodules` e pelos gitlinks do repositório. Não renomear ou remover esses submódulos sem substituir e validar as dependências no Gradle/CMake/JNI.

## Nomes internos

O módulo Android é `app_void`, mas o namespace Java `git.artdeell.mojo` e alguns identificadores nativos permanecem por compatibilidade. Eles podem ser modernizados gradualmente, com busca de referências, migração de dados e teste de instalação/atualização. Uma substituição textual global não é segura.

## Regras de limpeza

- Manter avisos de copyright, licenças e atribuições upstream.
- Não remover bibliotecas por parecerem antigas sem confirmar uso em Gradle, CMake, JNI e runtime.
- Não versionar APKs, runtimes baixados, chaves ou artefatos de compilação.
- Validar cada limpeza com build Android; validar mudanças nativas também em aparelho real.
