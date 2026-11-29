# DESIGN — OpenCodex (extraído das imagens de referência)

## 1. Referências recebidas

Cinco capturas de tela de marketing (formato retrato, ~795×1719 px), cada uma com:

1. manchete grande em duas linhas, a segunda colorida;
2. subtítulo curto em cinza;
3. uma ou mais mascotes 3D de argila (blobs arredondados com olhos e mãos minúsculos) sentadas sobre um celular;
4. celular com UI escura mostrando o produto;
5. chão desértico low-poly em tons de pêssego/areia na parte inferior;
6. fundo quase preto com leve viagem arroxeada.

Temas das imagens: "Approve in one tap", "Connect in seconds", "Agents in your pocket", "A whole team in one chat", "Your computer, anywhere".

Quando houve divergência de cor entre as imagens, priorizei a coerência da sequência: roxo (#A78BFA) como cor primária, rosa (#F472B6) para ações de aprovação/chat, âmbar (#FBBF24) para o "anywhere" e índigo (#818CF8) para times/canais.

## 2. Paleta (hex)

| Papel | Hex | Uso |
|---|---|---|
| Canvas | `#0A0910` | fundo de todas as telas |
| Superfície | `#18171E` | cartões de mensagem/agentes |
| Superfície alta | `#24232C` | bubbles de agente, pills, headers |
| Borda | `#302F39` | contornos sutis |
| Texto primário | `#F4F4F5` | manchetes, mensagens |
| Texto secundário | `#A1A1AA` | legendas, previews |
| Texto fraco | `#6B6A75` | metadados, placeholders |
| Rosa | `#F472B6` | aprovações, chat do usuário |
| Roxo | `#A78BFA` | primária, onboarding, CTA |
| Índigo | `#818CF8` | canais, times |
| Azul | `#60A5FA` | Finanças |
| Verde | `#34D399` | Research, sucesso |
| Âmbar | `#FBBF24` | Builder, avisos |
| Laranja | `#FB923C` | ícone do servidor |
| Vermelho | `#FB7185` | erro/negação |
| Areia 0–4 | `#7C4A3A`, `#A9684E`, `#D08B63`, `#E8AC81`, `#F3C9A4` | backdrop low-poly |
| Papel da sheet | `#F6F6F8` | bottom sheet de aprovação (clara, contraste com app escuro) |

## 3. Tipografia

Família do sistema (Roboto no Android). Pesos bem marcantes:

| Estilo | Tamanho | Peso | Uso |
|---|---:|---|---|
| Display | 40 sp | ExtraBold | manchete das imagens |
| Headline medium | 22 sp | Bold | títulos de seção |
| Title large | 18 sp | Bold | nome do app, sheets |
| Title small | 13 sp | SemiBold | títulos de thread |
| Body large | 15 sp | Regular | mensagens |
| Body small | 12 sp | Regular, cinza | previews |
| Label small | 11 sp | Medium | metadados, timestamps |

As manchetes usam duas cores na mesma caixa visual (branca + acento), alinhamento central e espaçamento generoso acima do subtitle.

## 4. Formas, espaçamentos e elevação

- Raio: 8 (pequeno), 12 (pills/botões), 16 (cartões), 24 (sheet/celular), 32 (overlay).
- Gutter horizontal: 16–20 dp. Espaçamento vertical entre mensagens: 5 dp.
- Bubbles: 86% da largura, alinhados à direita (usuário) ou esquerda (agente).
- Sem sombras pesadas: profundidade vem da diferença de cor de superfície.
- Bottom sheet de aprovação: canto superior arredondado 24 dp, fundo claro `#F6F6F8`, botões cinza-claro `#E9E9EE`.

## 5. Componentes reutilizáveis

| Componente | Descrição |
|---|---|
| `BrandHeader` | manchete de duas linhas + subtitle |
| `BlobAvatar` | blob com olhos (variante "adormecido") |
| `Mascot` | blob maior com mãos e flutuação sutil |
| `DesertBackdrop` | triângulos low-poly em tons de areia |
| `AgentTopBar` | volta, pill central com avatar e título, menu |
| `SmallPill` | etiqueta colorida translúcida |
| `MessageBubble` | mensagem de usuário (colorida) ou agente (escura) |
| `CommandCard` | comando executado, saída recolhível, duração |
| `DiffCard` | patch com coloração por linha (+ verde / − vermelho / @@ roxo) |
| `ApprovalSheet` | "Run a command", comando em caixa clara, Allow / Deny / Always |
| `ThinkingDots` | três pontos pulsando durante o streaming |

## 6. Telas e estados

1. **Welcome** — manchete "Your agents, anywhere.", mascote rosa, preview do celular, CTA roxo.
2. **Setup** — progresso linear + lista de 6 etapas (download/verificação/extração/proot/Codex/config). Estados: pendente, ativo, concluído, erro com retry.
3. **Login** — ChatGPT ou chave de API (campo de senha, keeper no Keystore).
4. **Home** — chips de agentes, lista "Agents", canal `launch-room`, busca.
5. **Agent** — chat em streaming, raciocínio, cartões de comando/diff, input com anexo/mic, stop, pills de modelo e aprovação.
6. **Approval** — bottom sheet claro sobre any screen.
7. **Changes** — diffs e aprovação em lote.
8. **Files** — árvore e visualizador somente-leitura.
9. **Settings** — conta, modelo, aprovações, ambiente, avançado (logs read-only).

Estados vazios, carregando e erro foram tratados: setup com retry, chat com "pensando…", logs com mensagem quando vazios, diferencial sem saída mostra "Sem saída.".

## 7. Animações

- Mascote flutua com `infiniteRepeatable` 1.8 s, `FastOutSlowInEasing`, reverso — `graphicsLayer.translationY` (sem recomposição).
- `ThinkingDots` com atraso escalonado de 160 ms.
- `CommandCard` usa `animateContentSize()` ao expandir.
- Nenhuma animação que provoque recomposição por delta de streaming: o texto é acumulado no ViewModel e publicado em frames.

## 8. Acessibilidade e performance

- Contraste alto no texto principal sobre superfícies escuras.
- Ícones com `contentDescription` em português.
- `LazyColumn` com `key` estável em listas (threads, mensagens, arquivos).
- Canvas para blobs/backdrop evita composição pesada e imagens raster no APK.
