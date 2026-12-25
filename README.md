<div align="center">

<img src="assets/void-mark.svg" width="88" alt="VOID Launcher">

# Void Laucher

**Minecraft: Java Edition • Android**

Um launcher Android para Minecraft Java, com identidade visual própria, gerenciamento de instâncias e uma experiência construída para telas móveis.

[English](README_EN.md) · [Downloads](#downloads) · [Compilar](#desenvolvimento) · [Licenças](#licenças) · [Independência](docs/INDEPENDENCE_STATUS.md) · [Desempenho](docs/PERFORMANCE_OPTIMIZATION_AUDIT.md)

[![Android CI](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml/badge.svg?branch=void-launcher)](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml)
[![Branch principal](https://img.shields.io/badge/branch-void--launcher-white)](https://github.com/blessedb0/VoidLauncher/tree/void-launcher)
[![Licença](https://img.shields.io/badge/license-LGPL--3.0-lightgrey.svg)](LICENSE)

</div>

---

## Visão geral

O **Void Laucher** é um projeto Android para instalar, organizar e executar Minecraft: Java Edition em dispositivos móveis. A interface segue uma linguagem visual monocromática, com foco em clareza, navegação rápida e personalização.

O código combina implementações próprias do VOID, código adaptado de projetos anteriores e bibliotecas de terceiros. A independência técnica está em andamento; cada componente mantém seus créditos e obrigações de licença.

## Recursos

- Gerenciamento de instâncias e versões do Minecraft.
- Instalação de loaders compatíveis, como Fabric, Quilt e Forge.
- Catálogo integrado de mods, modpacks, shaders e texturas.
- Gerenciamento de conteúdo instalado por instância.
- Controles de toque personalizáveis.
- Integração com renderizadores e runtimes Android.

A compatibilidade depende da versão do Minecraft, do dispositivo, da GPU, dos drivers e dos componentes selecionados. Nem toda combinação é suportada.

## Downloads

**Versões publicadas:** acesse [Releases](https://github.com/blessedb0/VoidLauncher/releases) e escolha o APK da versão desejada.

**Builds de teste:**
1. Abra [GitHub Actions](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml?query=branch%3Avoid-launcher).
2. Escolha a execução mais recente com resultado **Success** na branch `void-launcher`.
3. Em **Artifacts**, baixe `app-debug` para obter o APK completo.
4. Extraia o ZIP e instale o APK no Android.

A variante `app-debug-noruntime` não inclui o runtime Java e não é indicada para a maioria das instalações. Artefatos do Actions são temporários e podem expirar.

Instale APKs somente das publicações deste repositório. Builds de teste podem conter erros e não devem ser consideradas estáveis.

## Desenvolvimento

### Requisitos

- Git com suporte a submódulos.
- JDK 17.
- Android SDK (compile SDK 36).
- Android NDK 29.0.14206865.
- Gradle Wrapper incluído no repositório.

### Clonar o projeto

```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
```

Inicialize ou atualize os submódulos:

```bash
git submodule update --init --recursive
```

### Compilar APK de desenvolvimento

Linux/macOS:

```bash
./gradlew :app_void:assembleFullDebug
```

Windows:

```powershell
.\gradlew.bat :app_void:assembleFullDebug
```

Saída:

```
app_void/build/outputs/apk/full/debug/app_void-full-debug.apk
```

Para compilar sem o runtime:

```bash
./gradlew :app_void:assembleNoruntimeDebug
```

## Estrutura

| Diretório | Responsabilidade |
| --- | --- |
| `app_void/` | Aplicativo Android e integração principal |
| `assets/` | Identidade visual e recursos |
| `.github/workflows/` | Automação e compilação |
| `glfw/`, `sdl/`, `mojoexec/` | Integrações nativas e componentes de plataforma |
| `forge_installer/`, `NoBlocklist/` | Componentes auxiliares |
| `gradle/` | Wrapper e configuração de build |

## Relatar problemas

Abra uma [Issue](https://github.com/blessedb0/VoidLauncher/issues) com:
- Modelo do dispositivo e versão do Android.
- Versão do VOID e build instalada.
- Versão do Minecraft e loader.
- Passos para reproduzir e logs relevantes.

Remova tokens, senhas, e-mails e dados pessoais antes de anexar logs.

## Licenças e créditos

O projeto mantém componentes derivados e dependências externas. Os avisos de copyright, textos de licença e atribuições aplicáveis devem permanecer junto aos respectivos componentes.

Consulte [LICENSE](LICENSE), os avisos em `app_void/src/main/assets/licenses` e a [auditoria de independência](docs/INDEPENDENCE_AUDIT.md).

Projetos de origem e referências:
- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)

Minecraft é uma marca da Mojang Studios. O Void Laucher não é afiliado, associado ou endossado pela Mojang Studios ou Microsoft.
