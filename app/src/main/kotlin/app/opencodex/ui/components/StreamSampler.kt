package app.opencodex.ui.components

import kotlinx.coroutines.delay

/**
 * P1-1 (rodada 1, problema 1 / BUG #14): núcleo PURA da amostragem de texto
 * em streaming — testável em JVM sem Compose.
 *
 * Contrato: enquanto [isStreaming] for verdadeiro, copia o valor mais recente
 * ([latest]) para [sink] no máximo UMA vez por janela de [intervalMs] (padrão
 * "sampling": deltas que chegam mais rápido são coalescidos). Ao encerrar,
 * executa um flush final garantindo que o sink SEMPRE vê o texto exato do
 * final do turno — a convergência não depende de timing.
 *
 * Por que não um debounce por chave (`LaunchedEffect(source) { delay(120) }`):
 * quando deltas chegam mais rápido que a janela, cada novo delta recomeçaria o
 * `delay` e o texto visual CONGELARIA até o fim do turno. O loop aqui avança
 * em passos fixos, então o texto continua aparecendo (~8 fps) durante todo o
 * streaming.
 *
 * Uso real: [rememberSampledText] (Markdown.kt) amostra o corpo da mensagem em
 * streaming no RENDER, limitando o re-parse de markdown O(n²) a ~8×/s; o
 * AppViewModel continua concatenando deltas sem throttle (dado barato, estado
 * final sempre fiel) e mensagens completas não passam pelo sampler.
 */
suspend fun sampleStreamedText(
    intervalMs: Long,
    isStreaming: () -> Boolean,
    latest: () -> String,
    sink: (String) -> Unit,
) {
    while (isStreaming()) {
        delay(intervalMs)
        sink(latest())
    }
    // Convergência garantida: última amostra = estado final exato.
    sink(latest())
}
