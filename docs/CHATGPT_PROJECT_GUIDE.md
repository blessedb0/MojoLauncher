# VOID Laucher — Guia mestre para continuidade do projeto

> Documento de referência para desenvolvedores e sessões do ChatGPT. O estado do código no GitHub é a fonte de verdade; este documento orienta como trabalhar.

## Identidade e objetivo

VOID Laucher é um launcher Android para Minecraft Java. O objetivo é desenvolver identidade visual, arquitetura e implementações próprias, reduzindo dependências herdadas do MojoLauncher sempre que isso for tecnicamente viável e compatível com as licenças.

Não confundir independência técnica com ausência de obrigações de licença. Bibliotecas de terceiros podem continuar sendo usadas quando necessário, com suas licenças e avisos preservados.

## Repositório e fluxo de trabalho

- Repositório: https://github.com/blessedb0/VoidLauncher
- Branch de trabalho indicada: `void-launcher`
- Antes de editar: conferir o HEAD atual, árvore, histórico, arquivos relacionados e estado do workflow.
- Trabalhar na branch indicada pelo mantenedor. Não criar branches paralelas sem autorização.
- Fazer mudanças em lotes coerentes; não gerar uma build para cada edição pequena.
- Não publicar releases nem alterar números de versão sem solicitação/etapa de release.
- Não descartar mudanças do usuário nem sobrescrever arquivos sem verificar o conteúdo atual.
- Commits devem descrever objetivamente o que foi alterado.

## Prioridades técnicas

1. Estabilidade e preservação das funcionalidades já confirmadas.
2. Independência arquitetural e substituição responsável de componentes herdados.
3. Desempenho em Android, comprovado por medições.
4. Interface própria, dark/clean, predominantemente preta e branca.
5. Documentação e continuidade entre sessões.

## Regras para otimização

O escopo de otimização é o launcher, a integração Android, JNI, runtime e bibliotecas nativas que o projeto controla. O repositório não contém o código-fonte do motor proprietário do Minecraft; não afirmar que alterações no launcher modificam diretamente o código interno do jogo.

- Não alterar configurações gráficas do Minecraft para perseguir FPS.
- Preservar qualidade visual e iluminação suave.
- Não prometer aumento de FPS sem benchmark comparável.
- Separar FPS real do jogo, taxa de apresentação do EGL e contadores de diagnóstico.
- Considerar aquecimento, throttling, consumo, compatibilidade de GPU e estabilidade.
- Medir frame time e consistência, não apenas um pico de FPS.
- Manter otimizações opcionais quando houver risco de compatibilidade ou aquecimento.

## Independência e terceiros

- Auditar origem, versão, licença, patches locais e dependências transitivas antes de remover/substituir qualquer componente.
- Não apagar avisos de copyright ou licenças.
- Não tratar renomeação de pacote, classe ou arquivo como reimplementação.
- Documentar o que é código próprio, upstream sem alterações e patch mantido pelo VOID.
- Não declarar 100% de independência enquanto houver dependências herdadas relevantes, obrigações não verificadas ou migrações sem build e teste.

Documentos relacionados:
- [Auditoria de independência](INDEPENDENCE_AUDIT.md)
- [Estado da independência](INDEPENDENCE_STATUS.md)
- [Mapa nativo](NATIVE_INDEPENDENCE_MAP.md)
- [Dependências externas](EXTERNAL_DEPENDENCIES.md)
- [Proveniência e licenças](THIRD_PARTY_PROVENANCE.md)
- [Plano de substituição MojoExec](MOJOEXEC_REPLACEMENT_SPEC.md)

## Builds e releases

- Builds são para validação integrada, não para cada microalteração.
- Depois de um lote nativo ou de build-system, verificar Actions e logs; não presumir sucesso pelo commit.
- A build só está validada quando o workflow termina e os testes relevantes passam.
- Teste em dispositivo é uma etapa separada da compilação.
- Após o usuário confirmar que a build funciona, preparar release conforme solicitado: título `Latest`, versão, changelog completo e APK correspondente.
- Nunca afirmar que APK foi gerado, testado ou publicado sem evidência.

## Checklist de validação

Conforme a mudança, verificar:
- Gradle/CMake configure e build limpos;
- ABIs Android suportadas;
- carregamento JNI e bibliotecas nativas;
- inicialização e encerramento do jogo;
- LTW e GL4ES; Mesa/Vulkan apenas em dispositivos/caminhos suportados;
- SDL: controles de toque e joystick físico;
- superfícies EGL, rotação/redimensionamento e retomada;
- login, instâncias, loja, mods, texturas e shaders;
- regressão de FPS/frame time, temperatura e estabilidade.

## Como uma nova sessão deve começar

1. Ler este guia e os documentos relacionados.
2. Consultar o HEAD real de `void-launcher`; este guia não substitui a verificação do GitHub.
3. Ler os commits recentes e comparar as alterações desde o último handoff.
4. Conferir workflows/builds e distinguir código commitado de código validado.
5. Ler `SESSION_HANDOFF.md` para localizar a próxima tarefa.
6. Se houver conflito entre memória de conversa e repositório, prevalece o estado confirmado do repositório; pedir esclarecimento se a intenção do usuário não estiver clara.

## Referências técnicas oficiais

- Android Developers: https://developer.android.com/
- Android NDK: https://developer.android.com/ndk
- Android GPU Inspector: https://gpuinspector.dev/
- Android Studio Profiler: https://developer.android.com/studio/profile
- Khronos EGL: https://www.khronos.org/egl/
- GLFW: https://www.glfw.org/docs/latest/
- SDL3: https://wiki.libsdl.org/SDL3/
- Gradle: https://docs.gradle.org/
- GitHub Actions: https://docs.github.com/actions

As referências acima são documentação técnica, não prova de que uma API ou recurso específico esteja implementado no VOID. Sempre conferir as versões e o código usados pelo projeto.
