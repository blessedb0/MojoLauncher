<div align="center">

<img src="assets/void-mark.svg" width="104" alt="VOID Launcher">

# VOID Launcher

**Minecraft: Java Edition no Android.**

Um launcher Android de código aberto, com interface minimalista em preto e branco e foco em personalização.

[English](README_EN.md) · [Baixar APK](https://github.com/blessedb0/VoidLauncher/releases/latest) · [Instalar](#instalação) · [Compilar](#compilação)

[![Android CI](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml/badge.svg?branch=void-launcher)](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml)
[![Branch](https://img.shields.io/badge/branch-void--launcher-white?logo=git)](https://github.com/blessedb0/VoidLauncher/tree/void-launcher)
[![License](https://img.shields.io/badge/license-LGPL--3.0-blue.svg)](LICENSE)

</div>

---

## Sobre o projeto

O **VOID Launcher** é um launcher para executar Minecraft: Java Edition em dispositivos Android. O projeto é desenvolvido a partir da base do MojoLauncher, que por sua vez utiliza componentes do PojavLauncher.

O objetivo é manter os recursos essenciais do mecanismo original enquanto desenvolve uma identidade visual própria e melhorias na experiência de uso.

## Destaques

- Interface VOID com identidade visual monocromática.
- Gerenciamento de instâncias e versões do Minecraft.
- Fluxos de instalação de loaders, incluindo Fabric, Quilt e Forge, conforme a compatibilidade de cada versão.
- Controles de toque personalizáveis.
- Integrações de renderização e runtime herdadas da base do projeto.

A compatibilidade e o desempenho variam conforme o dispositivo, a GPU, o driver e a versão do Minecraft. Consulte os avisos do projeto antes de instalar.

## Downloads

**APK mais recente:** [abrir Releases e baixar o VOID Launcher](https://github.com/blessedb0/VoidLauncher/releases/latest).

Builds de teste também ficam em [GitHub Actions](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml?query=branch%3Avoid-launcher). Abra uma execução concluída com sucesso e baixe `app-debug` em **Artifacts**. O pacote `app-debug-noruntime` não inclui o runtime.

Os APKs ficam em Releases/Artifacts, fora do histórico do código-fonte, para evitar que binários grandes aumentem o repositório.

## Instalação

1. Baixe o artefato `app-debug` seguindo os passos acima.
2. Extraia o arquivo ZIP.
3. Abra o APK no Android e autorize a instalação quando o sistema solicitar.
4. Inicie o VOID Launcher e siga as instruções exibidas no aplicativo.

Instale apenas APKs obtidos neste repositório oficial. Builds de teste podem conter bugs e não devem ser tratados como versões estáveis.

## Compilação

### Requisitos

- Git com suporte a submódulos.
- JDK 17.
- Android SDK (compile SDK 36).
- Android NDK 29.0.14206865.
- Gradle Wrapper incluído no repositório.

### Preparar o código

Clone o repositório incluindo os submódulos:

```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
```

Se o repositório já tiver sido clonado sem os submódulos:

```bash
git submodule update --init --recursive
```

### Gerar APK de depuração

Linux ou macOS:

```bash
./gradlew :app_void:assembleFullDebug
```

Windows:

```powershell
.\gradlew.bat :app_mojo:assembleFullDebug
```

O APK completo será gerado em:

```
app_void/build/outputs/apk/full/debug/app_void-full-debug.apk
```

Para compilar a variante sem runtime:

```bash
./gradlew :app_mojo:assembleNoruntimeDebug
```

### Builds assinados

A compilação de depuração usa a configuração de desenvolvimento incluída. Builds de publicação exigem keystores privados e senhas fornecidos localmente ou por secrets do CI. Esses arquivos não são distribuídos no repositório; nunca envie keystores, senhas ou tokens em commits.

## Estrutura do repositório

| Caminho | Conteúdo |
| --- | --- |
| `.github/workflows/` | Automação de build e integração contínua |
| `app_void/` | Aplicativo Android, interface, lógica e integração nativa |
| `forge_installer/` | Módulo auxiliar de instalação do Forge |
| `assets/` | Identidade visual do VOID |
| `.github/workflows/` | Compilação, verificações e publicação dos APKs |
| `gradle/` | Gradle Wrapper |
| `docs/` | Documentação técnica do projeto |

Os componentes nativos derivados mantêm seus diretórios e avisos de licença para preservar a compatibilidade.

## Contribuições

Consulte [CONTRIBUTING.md](CONTRIBUTING.md) para orientações sobre relatos de bugs e pull requests.

## Estado do desenvolvimento

O VOID Launcher está em desenvolvimento. Funcionalidades podem mudar entre builds; bugs e incompatibilidades devem ser reportados pela área de [Issues](https://github.com/blessedb0/VoidLauncher/issues).

Antes de abrir um relato, informe:
- Modelo do dispositivo e versão do Android.
- Versão do VOID Launcher ou identificador do build.
- Versão do Minecraft e loader, quando aplicável.
- Passos para reproduzir o problema e capturas de tela/logs sem dados pessoais.

## Créditos e licenças

O VOID Launcher é um trabalho derivado e preserva componentes de projetos anteriores. Atribuições, avisos de copyright e licenças de terceiros devem ser mantidos.

- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)
- [GNU LGPL v3](https://www.gnu.org/licenses/lgpl-3.0.html) — consulte também o arquivo [LICENSE](LICENSE) e os avisos de cada componente.

## Aviso

Minecraft é uma marca da Mojang Studios. Este projeto é independente e não é afiliado, associado ou endossado pela Mojang Studios ou Microsoft.
