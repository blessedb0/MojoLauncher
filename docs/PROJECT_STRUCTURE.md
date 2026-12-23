# Estrutura do VOID Launcher

## Diretórios principais
- `app_void/`: aplicativo Android principal.
- `forge_installer/`: módulo auxiliar de instalação.
- `assets/`: marca e recursos visuais do projeto.
- `.github/workflows/`: integração contínua, builds e publicação.
- `gradle/`: Gradle Wrapper.
- `docs/`: documentação técnica.

## Organização do módulo Android
- `src/main/java`: código Java.
- `src/main/res`: layouts, drawables, strings, temas e ícones.
- `src/main/assets`: arquivos de runtime, fontes, componentes e avisos de licença.
- `src/main/jni`: integração nativa e configuração CMake.
- `src/main/jniLibs`: bibliotecas nativas separadas por ABI.

## Componentes herdados
GLFW, SDL, mojoexec e outras integrações são dependências técnicas. Não devem ser removidas apenas por seus nomes históricos: interfaces e bibliotecas compatíveis são necessárias para iniciar o Minecraft.

## Distribuição
APKs são publicados em GitHub Releases ou Actions Artifacts. Não versionar binários APK na raiz nem dentro de `app_void/`.
