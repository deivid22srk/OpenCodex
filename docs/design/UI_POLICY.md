# Regra vigente de UI/UX do OpenCodex (v2) — liberdade visual

> Substitui a regra anterior em `CODEX_DESKTOP_REFERENCE.md` §"única referência",
> que **limitava** o trabalho visual a replicar o Codex. A decisão foi revista: a
> referência continua útil como **ponto de partida**, não como teto.

## O que mudou (e por quê)

1. **A documentação antiga não é mais uma camisa de força.** É permitido — e
   esperado — **evoluir além** do Codex Desktop: layout, densidade, motion,
   componentes e novas dependências visuais.
2. **Dependências novas são permitidas** quando elevam a qualidade (ex.:
   realce de código, markdown rico, imagens, ícones, gráficos), desde que
   licença compatível (Apache-2.0/MIT) e registradas em `THIRD_PARTY_NOTICES.md`.
3. **Aparência é critério de aceite**: o app deve parecer profissional e atual,
   não "atrasado". Feio/limitado conta como bug de produto.
4. **Identidade continua própria**: não copiar logotipos/marcas da OpenAI. Usar
   a paleta/tipografia do Codex como *inspiração*, não obrigação pixel-perfect.

## O que continua valendo (não negociável)

- **Acessibilidade**: contraste AA, alvos ≥ 48 dp, `contentDescription`,
  `fontScale` 1.3, foco/teclado.
- **Funcionalidade**: nenhuma feature pode quebrar; telas e fluxos existentes
  continuam acessíveis.
- **Tokens centralizados**: cores/typografia/shapes vêm de `ui/theme` (nada de
  hex solto nas telas).
- **Tema claro e escuro** completos.
- **Build verde no CI** (`build.yml`).

## Processo

- Frente visual = **sub-agente dedicado** com escopo de arquivos próprio
  (`ui/**`, `theme/**`, `res/**`, `build.gradle.kts`), integrado pelo agente
  principal para não colidir.
- Sem "revisão por nota" burocrática: o critério é o resultado parecer bom e
  funcionar, com CI verde.

Referência histórica mantida apenas como inspiração:
`docs/design/CODEX_DESKTOP_REFERENCE.md`, `CHATGPT_APP_REVERSE_ENGINEERING.md`.