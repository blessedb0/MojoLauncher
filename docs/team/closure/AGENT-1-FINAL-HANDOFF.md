# AGENT 1 — FINAL HANDOFF
**Projeto:** VOID Launcher  
**Agente:** 1 — Java Runtime Distribution  
**Data de encerramento:** 2026-12-26  
**Status:** participação encerrada; alterações de código congeladas.

## 1. Responsabilidade original

A responsabilidade atribuída ao Agente 1 foi investigar e preparar a independência da cadeia de distribuição, atualização e verificação dos Java Runtimes do VOID Launcher. O objetivo era reduzir dependências obrigatórias de feeds e artefatos hospedados pelo MojoLauncher, preservando compatibilidade com runtimes já instalados, assinatura criptográfica, validação de arquivos, instalação transacional e rollback.

A missão também exigia mapear Java 8 separadamente dos runtimes gerenciados Java 17/21/25, registrar proveniência/licenças e não declarar independência antes de uma cadeia de distribuição VOID efetivamente hospedada, autenticada e validada.

## 2. Resultado geral

**Resultado entregue:** dois patches de código-fonte para revisão, publicados na branch `void-team-coordination`, mais documentação técnica e relatório de validação.

**Não integrado:** nenhum dos arquivos Java novos dos patches foi incorporado à branch `void-launcher`. Os patches adicionam arquivos isolados e não substituem o updater ativo. Nenhum APK, build Android ou teste em dispositivo foi produzido por este agente.

O trabalho deve ser tratado como implementação candidata/revisável, não como runtime distribution independente em produção.

## 3. Implementações produzidas

### 3.1 Patch 0001 — parser de manifesto

Arquivo publicado:
- `docs/team/patches/agent-1/VoidRuntimeManifest-v1.patch`

SHA-256 local registrado:
`000c205922b0d409070490843bc1fcc91d9c238b5987d596aa7dd8af65b8c447`

Blob SHA atualmente listado pelo GitHub:
`cba7d1fefe0a060d0b7f0f95bd5589934907aad0`

O patch adiciona, como novos arquivos:
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifest.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestTest.java`

O parser candidato implementa:
- JSON/UTF-8 estrito e limites de tamanho, profundidade, quantidade de valores e tamanho de strings;
- rejeição de chaves duplicadas, inclusive quando equivalentes após decodificação de escapes;
- rejeição de campos desconhecidos/ausentes, tipos incorretos e schema não suportado;
- majors Java aceitos: 17, 21 e 25;
- arquiteturas: `arm64`, `arm`, `x86_64`, `x86`;
- exatamente dois artefatos: `universal.tar.xz` e `bin-<architecture>.tar.xz`;
- validação de nomes de arquivo literais e seguros, inteiros positivos sem overflow e SHA-256 hexadecimal de 64 caracteres;
- metadados imutáveis e comparação entre tamanho/hash declarados e valores observados pelo chamador.

O schema é explicitamente **candidato v1**, não um protocolo de produção aprovado. O parser não autentica o manifesto, não baixa arquivos e não aplica política de anti-replay. Java 8 permanece separado.

### 3.2 Patch 0002 — autenticação destacada e sequência monotônica

Arquivo publicado:
- `docs/team/patches/agent-1/0002-runtime-auth-and-sequence.patch`

Blob SHA:
`957f15557eea94e91e10b5e60a5f225d4c5fe64c`

O patch adiciona quatro arquivos:
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestAuthenticator.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeReleaseSequencePolicy.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManifestSecurityTest.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeReleaseSequencePolicyTest.java`

A autenticação:
- aceita somente `SHA256withRSA`;
- recebe assinatura destacada em envelope ASCII de quatro linhas, sem newline final;
- verifica a assinatura sobre os bytes exatos recebidos do manifesto, antes de parsear;
- injeta a resolução de chaves por `TrustedKeyResolver`, sem chave default nem fallback;
- limita manifesto a 64 KiB e envelope a 2 KiB;
- valida key ID, Base64 canônico, tamanho da assinatura e chave RSA entre 2048 e 4096 bits;
- rejeita algoritmo não suportado, chave desconhecida, bytes malformados e assinatura inválida;
- após autenticar, chama o parser e confere Java major e arquitetura esperados.

A política de sequência:
- separa estado por `java-<major>/<architecture>`;
- exige sequência positiva estritamente maior que a sequência confirmada;
- rejeita replay e downgrade;
- mantém `prepare()` sem efeitos colaterais;
- delega persistência a um contrato injetado `ReleaseStateStore.commitIfUnchanged`, que deve serializar concorrência, revalidar o valor anterior e persistir somente depois de verificação e instalação concluídas.

**Limite importante:** não foi implementado um armazenamento Android durável para a sequência. A segurança de persistência dependerá da implementação futura desse contrato.

### 3.3 Documentação de suporte

- `docs/team/patches/agent-1/README.md`: ordem de aplicação, schema candidato, envelope, trust boundary, sequência, migração, compatibilidade e evidências.
- `docs/team/reports/agent-1.md`: relatório técnico de investigação, implementação e validação das rodadas anteriores.

Os arquivos de documentação acima foram preservados; nenhum patch foi removido ou substituído durante o encerramento.

## 4. Arquivos de produção examinados — não modificados

Os seguintes arquivos da branch de código foram revisados para mapear o fluxo ativo. Eles **não foram alterados por este agente**:

- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeDescriptor.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeDownloader.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManager.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeSignatureVerifier.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidRuntimeUpdateCoordinator.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/runtime/VoidArchivePathPolicy.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/net/VoidHttpDownloader.java`
- `app_void/src/main/java/git/artdeell/voidlauncher/net/VoidFileIntegrity.java`
- `app_void/src/main/java/git/artdeell/mojo/tasks/mojson/MoJsonDownloader.java`
- `app_void/src/main/java/git/artdeell/mojo/utils/JREUtils.java`
- `app_void/src/main/java/git/artdeell/voidruntime/VoidRuntimeBridge.java`
- `app_void/src/main/assets/cert.pem`
- `app_void/src/main/res/xml/pref_java.xml`
- `app_void/build.gradle` (somente leitura).

Testes existentes revisados:
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidArchivePathPolicyTest.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeDownloaderTest.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeManagerTest.java`
- `app_void/src/test/java/git/artdeell/voidlauncher/runtime/VoidRuntimeSignatureVerifierTest.java`

## 5. Fluxo legado e interfaces relevantes

O fluxo ativo Java 17/21/25 ainda usa:
- `VoidRuntimeUpdateCoordinator` para orquestração;
- feed legado em `https://mojolauncher.github.io/jre-download/`;
- respostas `version` com linhas `filename:base64-signature`;
- `universal.tar.xz` e `bin-<arch>.tar.xz`;
- verificação RSA dos bytes dos arquivos com chave pública carregada de `cert.pem`;
- `VoidRuntimeManager.installRuntimeNamedBinpack` para instalação;
- marcador legado `pojav_version`, que deve ser preservado para compatibilidade.

Java 8 é uma cadeia separada. O build atual referencia artefato `jre%d-pojav.zip` em release móvel `rolling` do MojoLauncher, com SHA-256 fixado no Gradle. A receita de build de Java 8 também requer commits de origem fixos e aplicação estrita de patches antes de ser considerada reprodutível. Nenhuma dessas integrações foi modificada.

## 6. Histórico Git e localização dos patches

### Branches verificadas no encerramento

- `void-team-coordination`: HEAD `759402fe768a8766c8a29db1c8b46094ccb33337`.
- `void-launcher`: HEAD `e843656a37013b0ec4d011f7cd6658747a1db025`.

O HEAD de coordenação acima é posterior às publicações do Agente 1 e inclui commits subsequentes de outros trabalhos. A branch `void-launcher` permaneceu sem alterações deste agente.

### Commits do Agente 1 identificados no histórico da branch de coordenação

Parser/primeiro patch e documentação:
- `2aa90969ced2fbdc8a39e9ecb7408045ef5bc2a7` — auditoria inicial da distribuição runtime.
- `d63e4ccfe5a27a15503ff0eade5528bf8cb1ae0b` — autorização e plano isolado do parser.
- `c711ea26864e062533d1ccf3c5f35c6bf3a910e1`, `089bcdbd8a3ac968a0b43d847fca7bfc6672b6d3`, `9150903b236ffae00a99790f8e2d1c75a90cc15e`, `830bce8ca1afec0cca12e59623d894ce925ef6ed`, `d61971b43a2df7b2d69a7893f6d4e5ec140df7c5`, `0cea327ec42080ff4b26ee661fa400c87f9c99c4`, `859cffe23be2f52c9aa25e6db8a6d92a379de462`, `8e0a3aafadc58c1d99c9db56513de34450a09d81`, `99d33382fb46aa2f1a84525cce2218c60b6ebc79`, `240acf8633dcbc6817d17b5f47e4c7b5866515cf` — publicação em partes, conclusão e documentação do patch parser.

Autenticação/anti-rollback e revisões:
- `02cfe066e7c5cf95fe76e875abc0e29d7a0f2ecb` — patch de autenticação e sequência.
- `5c3706c669608586b5a69bc8884109b0524aff2c` — documentação da série.
- `d2bcd0aeca3667046d7e00d3c822eeec1eeea954` — relatório da implementação da rodada 2.
- `7a502e71da66360c746e36dafef6ee9e5ed1f7ae`, `d39c144523ad287ba5e8014b74a0354cc9361ea9`, `2fd6e2f85c723834bd2b927d88d6d4c794b4ddc5`, `bed8cb14ea08e12f2b6afa7caf1f2b0cd14ccafa`, `886c6faee14f7d80b211ccf31ac9c088f17b7637`, `a6752cd86388827a403198d2866fbc15f4988827`, `a7ffa62b27b20b9b127dc502e37b5696f88d177c`, `dc382982cd52f0530c479106295ca4db56e54fe5` — revisões do patch, testes negativos, README e correção do HEAD de referência no relatório.

**Último commit identificado como produzido pelo Agente 1:** `dc382982cd52f0530c479106295ca4db56e54fe5` — `agent-1: correct final coordination source revision in report`.

Esses commits são commits de documentação/patch na branch de coordenação. Não há commit do Agente 1 na branch `void-launcher`.

## 7. Testes realmente executados

### Parser — patch 0001
Ambiente reportado: OpenJDK/Javac 21.0.12.1.
- Compilação de parser e testes com `javac --release 8 -Xlint:all`: sucesso.
- 15 métodos de teste executados por harness temporário mínimo compatível com anotações/asserts JUnit 4: 15 passaram, 0 falharam.
- `git apply --check` e `git apply` em worktree local vazio: sucesso.
- `git diff --check`: sucesso.
- O harness não fazia parte do patch e não era o runner Gradle/JUnit do projeto.

### Autenticação e sequência — patch 0002
Ambiente reportado: OpenJDK/Javac 21.0.12.1.
- Política de sequência: 9 testes executados contra o código real da política; 9 passaram, 0 falharam.
- Autenticação: testes com chaves RSA/EC efêmeras. O parser real não estava materializado no workspace; foi usado um test double com contrato do parser. Assim, os testes verificam envelope, assinatura sobre bytes exatos, resolução de chaves e rejeições, mas **não** comprovam a integração com o parser real.
- O relatório da rodada 2 registra 15 métodos de autenticação, mas em um trecho discrimina 14 passados e 0 falhas, enquanto registra total combinado de 24/24 (9 + 15). Há uma inconsistência documental nessa discriminação; o número agregado registrado foi 24/24, mas a contagem individual de autenticação deve ser tratada como não reconciliada.
- Patch equivalente local passou `git apply --check`, `git apply` e `git diff --check` em worktree vazio. O patch publicado também teve contagem de hunks e whitespace inspecionados.
- O teste não foi executado pelo Gradle/JUnit do projeto.

## 8. Matriz real de validação

| Etapa | Estado |
|---|---|
| Implementação do parser em patch | Implementada, não integrada |
| Implementação de autenticação em patch | Implementada, não integrada |
| Política de sequência em patch | Implementada, não integrada |
| Compilação host Java 8 target | Executada com JDK 21; sucesso reportado |
| Testes host do parser | 15/15 no harness temporário |
| Testes host da política | 9/9 contra implementação real |
| Testes host do autenticador | Harness com parser substituto; contagem individual documental inconsistente |
| Gradle/JUnit real do projeto | Não executado |
| Build Android/NDK | Não executado |
| APK | Não gerado |
| Integração na branch `void-launcher` | Não realizada |
| Download/verificação de arquivos reais | Não executado |
| Instalação/upgrade/rollback em Android | Não executado |
| Teste em dispositivo | Não executado |
| CI do projeto | Não executado |

Compatibilidade Java 8 comprovada apenas no nível de compilação host com `javac --release 8` para as classes isoladas incluídas nos patches. Não comprova execução em Android nem compatibilidade operacional com os runtimes distribuídos.

## 9. Problemas conhecidos e riscos

1. **Feed ainda legado:** o updater ativo continua dependendo do feed MojoLauncher e de seu formato de assinatura.
2. **Trust root ainda não existe para VOID:** nenhum par de chaves de produção, key ID oficial ou custódia de chave privada foi definido. Não há chave de produção nos patches.
3. **Persistência anti-rollback ausente:** o contrato `ReleaseStateStore` precisa de implementação Android durável, atômica e serializada.
4. **Integração não feita:** o updater não chama parser/autenticador/política; os artefatos ainda não são conferidos por tamanho e SHA-256 com base em manifesto autenticado.
5. **Java 8 ainda upstream:** artefato e pipeline Java 8 não são controlados/reprodutíveis pelo VOID.
6. **Proveniência/licenças:** a investigação anterior apontou incertezas de proveniência/licenciamento no empacotamento atual; revisar antes de espelhar ou redistribuir artefatos.
7. **Janela de crash na instalação atual:** a revisão de `VoidRuntimeManager.installTransaction` identificou risco entre renomear o runtime ativo para backup e promover staging. Uma interrupção abrupta nessa janela pode deixar o destino ausente; não foi identificada recuperação automática completa no startup. Nenhuma correção foi feita.
8. **Estado/caches:** o cache estático do manager foi observado como não sincronizado; deve ser analisado antes de concorrência de instalação/consulta. Não foi alterado.
9. **Certificado legado:** relatório anterior registrou validade codificada no PEM de 2026-01-04 14:48:09Z a 2027-01-04 14:48:09Z. Isso foi inspeção estática do certificado, não validação TLS ao vivo. Rotação exige confirmação e autorização do responsável pelo feed; não substituir unilateralmente.
10. **Protocolo candidato:** schema v1 e envelope são propostas técnicas, não contrato de produção aprovado. Não ativar sem revisão do mantenedor.

## 10. Dependências e próximas etapas para o mantenedor

1. Revisar os dois patches e decidir se o schema v1/envelope são aceitos ou precisam de revisão.
2. Definir feed VOID, URLs e política explícita de migração dual-trust; nunca fazer fallback silencioso após assinatura VOID inválida.
3. Aprovar e custodiar chave privada fora do Git, APK, logs e variáveis de CI expostas; incluir apenas chave pública aprovada no app.
4. Implementar o resolver de chaves confiáveis e processo de rotação.
5. Implementar armazenamento Android durável para sequência monotônica, com serialização por Java major/arquitetura e escrita atômica após instalação completa.
6. Integrar no updater somente após aprovação de interfaces e arquivos compartilhados.
7. Calcular e verificar tamanho/SHA-256 de todos os arquivos baixados antes da instalação.
8. Fortalecer a transação de instalação contra encerramento abrupto, com recuperação no startup e testes de falha/disco cheio/rename interrompido.
9. Fixar proveniência, commits de origem, toolchains, patches, licenças e receita de build dos runtimes; tratar Java 8 em pipeline próprio.
10. Executar Gradle/JUnit real, build Android/NDK, CI, downloads reais, testes de instalação/upgrade/rollback e testes em dispositivos/ABIs suportados.
11. Manter o feed legado e os runtimes instalados compatíveis até que a migração tenha evidência suficiente para aposentadoria.

## 11. Limites de escopo respeitados

- Nenhum arquivo de Agente 2 ou Agente 3 foi alterado.
- Nenhuma integração de GLFW, MojoExec, SDL, Mesa ou código nativo foi realizada por este agente.
- Nenhum arquivo de produção foi alterado na branch `void-launcher`.
- Nenhum merge, release, exclusão de arquivo/branch ou reescrita de histórico foi realizado.
- Os patches foram preservados como arquivos de revisão na branch de coordenação.

## 12. Encerramento

A participação ativa do Agente 1 está encerrada conforme a ordem do mantenedor em 2026-12-26. Este documento é somente um handoff documental. Não autoriza nem inicia novas implementações, commits de código, integrações ou rodadas de trabalho.

**Estado final:** patches preservados; produção inalterada; branch de coordenação preservada; nenhuma validação Android ou em dispositivo alegada.
