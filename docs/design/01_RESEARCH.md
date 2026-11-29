# 01_RESEARCH.md — Pesquisa de design (Fase 1)

> Método: busca na web + leitura de documentação oficial antes de qualquer decisão visual. Fontes numeradas e citadas. Última verificação: 2026-11-29.

## 1. Fontes consultadas

**Documentação oficial (plataforma/sistema de design)**
1. Material Design 3 — Typography (escala de tipos, 15 estilos base + 15 enfatizados): https://m3.material.io/styles/typography/overview
2. Material Design 3 — Easing and duration tokens (durations 150/300 ms; curvas emphasized/standard): https://m3.material.io/styles/motion/easing-and-duration/tokens-specs
3. Material Design 3 — Building with M3 Expressive (pesquisa com 18.000 participantes; springs, formas, hierarquia): https://m3.material.io/blog/building-with-m3-expressive
4. Android Developers — Material 3 in Compose (theming, colorScheme, typography, shapes): https://developer.android.com/develop/ui/compose/designsystems/material3
5. Android Developers — Window insets (edge-to-edge, `imePadding`, Scaffold/Material insets): https://developer.android.com/develop/ui/compose/system/insets-ui · https://developer.android.com/develop/ui/compose/system/material-insets
6. Android Developers — Make apps more accessible (alvo de toque **≥ 48dp**, foco, labels): https://developer.android.com/guide/topics/ui/accessibility/apps
7. Android Developers — Accessibility API defaults in Compose (minimum touch target automático do M3): https://developer.android.com/develop/ui/compose/accessibility/api-defaults
8. Android Developers — Compose performance best practices (keys em lazy lists, `remember` granular, evitar trabalho pesado em composição): https://developer.android.com/develop/ui/compose/performance/bestpractices
9. Android Developers — Codelab Accessibility in Jetpack Compose: https://developer.android.com/codelabs/jetpack-compose-accessibility

**Heurísticas e acessibilidade**
10. Nielsen Norman Group — 10 Usability Heuristics: https://www.nngroup.com/articles/ten-usability-heuristics
11. W3C — WCAG 2.2 SC 1.4.3 Contrast (Minimum) — texto **4.5:1**, texto grande 3:1 (não arredondar; 4.499 reprova): https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html
12. W3C — WCAG 2.x SC 1.4.11 Non-text Contrast — elementos de UI **3:1**: https://www.w3.org/WAI/WCAG21/Understanding/non-text-contrast.html
13. W3C — WCAG 2.2 SC 2.4.13 Focus Appearance (mudança de contraste no foco ≥ 3:1): https://www.w3.org/TR/WCAG22

**Apps profissionais de referência (categoria: clientes de assistentes/agentes de IA no mobile)**
14. Android Police — "I tried Gemini, ChatGPT, and Claude for a month on Android" (padrões de chat: composer fixo inferior, seletor de modelo, streaming, seções de apps, histórico em drawer/painel): https://www.androidpolice.com/tried-gemini-chatgpt-claude-for-month-on-android
15. Noam Soreni — "Quick UI review of AI tools" (ChatGPT menos consistente em componentes; Gemini mais consistente mas repetitivo em cards; Claude equilíbrio tipográfico): https://noamso.medium.com/quick-ui-review-of-some-general-purpose-ai-tools-8395dce40770
16. XDA — "ChatGPT, Claude, and Gemini still have a critical UI flaw" (limite do paradigma de chat único; importância de superpoderes contextuais — comandos, anexos, ações rápidas): https://www.xda-developers.com/chatgpt-claude-gemini-still-have-ui-flaw-not-easy-to-fix

## 2. Padrões encontrados → o que será adotado e por quê

| Padrão (fonte) | Decisão para o OpenCodex |
|---|---|
| Alvo de toque ≥ 48dp com suporte automático do M3 (6,7) | Todo componente clicável ≥ 48dp; chips/abas artesanais substituídos por M3 (`SuggestionChip`/`FilterChip`/`Tab`) ou `Modifier.heightIn(min=48.dp)` quando custom. Botão Enviar 38dp → 48dp. |
| Contraste AA: 4.5:1 texto / 3:1 não-texto (11,12) | Paleta clara já usa acentos escurecidos; audit de contraste por par (texto/superfície) no doc do DS; alphas < 0.7 sobre texto proibidos (era o caso do ApprovalSheet). |
| Durations 150–300 ms + curvas emphasized/standard (2,3) | Tokens de motion no DS: `short 150ms` (feedback), `medium 250ms` (transições), `long 350ms` (sheets); easing `emphasized` para movimento espacial, `standard` para fade/scale. Springs do M3 Expressive para o cursor/dots. |
| Edge-to-edge + insets via Scaffold/Material insets (5) | `enableEdgeToEdge()` no host; telas com `Scaffold` (status/navigation bars corretos); composer do chat com `imePadding()`; fim do flash escuro (`values-night` para `windowBackground`). |
| Heurísticas NN/g — visibilidade de status, prevenção de erros, liberdade do usuário (10) | Estados loading/empty/error/offline em todas as telas; confirmação para logout/delete; undo quando viável; progresso do Setup com ETA/velocidade reais (bug corrigido); aprovação nunca negada por acidente (swipe-to-dismiss deixa pendente + banner de reabertura). |
| Consistência de componentes entre telas (15 — lição ChatGPT×Gemini) | Um único caminho tipográfico (`Typography` M3 construído de `OCType`), zero `Color(...)` solto fora do tema, zero `Typography.*` direto fora do tema; painel de recursos migra de overlay artesanal para `ModalBottomSheet` M3 (mesmo padrão do sheet de aprovação). |
| Compose perf: keys estáveis, trabalho fora da composição, granularidade de estado (8) | Debounce na busca de arquivos; I/O de arquivos fora da main thread; `collectAsStateWithLifecycle` no host; re-parse de Markdown limitado à mensagem em streaming; cache de `currentProvider()` em estado do VM (não por recomposição). |
| Superpoderes contextuais no composer (16) | Barra de comandos `/` e menções `@` mantidas e reestilizadas como chips acessíveis; hint do input externalizado e claro. |
| Acessibilidade Compose: labels, `stateDescription`, foco (7,9) | `contentDescription` completo; passos do Setup com `stateDescription` ("etapa 3 de 6"); toggle de senha; `liveRegion` no Snackbar; ordem de foco nos formulários. |
| Redução de movimento (WCAG/prática M3) | `rememberReducedMotion()` lê `ANIMATOR_DURATION_SCALE`; animações infinitas (mascote, cursor, dots, pulse, skeleton) param quando 0. |

## 3. O que será evitado (e por quê)

1. **Overlays posicionados à mão** (ícone flutuante sobre a Home, painel fullscreen sobre o sheet) — quebram z-order e a11y (fonte: bugs mapeados no audit; contra padrão M3 de sheets/navegação).
2. **Cores/dp/sp soltos fora dos tokens** — inviabiliza claro/escuro e escala de fonte (audit §5; lição de consistência da fonte 15).
3. **Swipe-to-dismiss com efeito destrutivo oculto** — viola "liberdade do usuário" e prevenção de erros (NN/g #3, #5).
4. **Animações infinitas sem respeito a reduce-motion** — gasta bateria e irrita usuários sensíveis a movimento (M3 motion; WCAG 2.3.3 Animation from Interactions).
5. **Dois sistemas tipográficos em paralelo** — inconsistência visual percebida entre telas (fonte 15).
6. **Strings hardcoded** — impede i18n e copywriting revisável (requisito do projeto).
7. **I/O e parse pesado dentro da composição** — jank em streaming (fonte 8).
8. **Alvos de toque < 48dp** — reprovação direta nas guidelines oficiais (fontes 6,7).
9. **Efeitos de assinatura sem suporte no tema claro** — a marca deve funcionar nos dois modos (M3 color roles).
10. **Alterar `targetSdk 28`** — decisão de arquitetura do app (W^X/proot), fora do escopo de UI.
