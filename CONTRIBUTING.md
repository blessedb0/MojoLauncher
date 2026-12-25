# Contribuindo com o Void Laucher

Obrigado por considerar uma contribuição.

## Antes de começar

- Consulte as [Issues abertas](https://github.com/blessedb0/VoidLauncher/issues).
- Para mudanças grandes, descreva a proposta em uma Issue antes de começar.
- Mantenha cada pull request focado em um objetivo.
- Preserve avisos de copyright, atribuições e licenças de todos os componentes.

## Diretrizes técnicas

- Não altere inicialização do Minecraft, autenticação, instâncias, renderizadores ou controles sem identificar os fluxos afetados.
- Mudanças em JNI, GLFW, SDL, EGL, runtime ou bibliotecas nativas exigem validação de build e, quando possível, teste em dispositivo Android.
- Não renomeie pacotes, símbolos JNI, autoridades Android ou identificadores sem atualizar todos os pontos de referência e planejar a migração.
- Não substitua URLs de dependências por endereços presumidos. O artefato substituto precisa existir, ser versionado e ter origem/licença verificadas.
- Não remova dependências antes de comprovar que a alternativa mantém o comportamento.
- Não inclua APKs gerados, keystores, senhas, tokens ou dados pessoais.

## Pull requests

Inclua:
1. Resumo da mudança e motivação.
2. Arquivos ou módulos afetados.
3. Comandos de build/teste executados e resultados.
4. Dispositivo/Android/Minecraft usados nos testes, quando aplicável.
5. Capturas de tela para alterações visuais.

## Relatos de bugs

Informe dispositivo, versão do Android, build do Void Laucher, versão do Minecraft, loader, passos para reproduzir e logs sem dados pessoais.

## Licença

As contribuições permanecem sujeitas às licenças aplicáveis ao projeto e aos arquivos modificados. Consulte [LICENSE](LICENSE) e os avisos de terceiros.
