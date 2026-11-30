package app.opencodex.ui

import android.content.Context
import app.opencodex.R
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * P2-5 (rodada 2, problema 5): mapeamento de exceções conhecidas para
 * recursos localizados — a Home e as abas do painel nunca mais exibem dump
 * técnico ("connection reset by peer") como texto de UI.
 *
 * Contrato:
 * - [SocketTimeoutException]/[TimeoutCancellationException] → "tempo esgotado";
 * - [UnknownHostException]/[ConnectException]/[IOException] → "sem conexão
 *   com o servidor";
 * - qualquer outra → mensagem genérica localizada, SEM dump técnico.
 *
 * O detalhe técnico bruto (`t.message`) só entra como campo secundário
 * quando [SHOW_TECHNICAL_DETAIL] = true (desligado por padrão; o app não
 * usa `buildConfig`, então não existe `BuildConfig.DEBUG` para chavear).
 * Estrutura de frase sempre via recursos — nunca concatenação literal.
 */
const val SHOW_TECHNICAL_DETAIL = false

fun uiErrorFor(context: Context, t: Throwable): String {
    val message = when (t) {
        is SocketTimeoutException, is TimeoutCancellationException ->
            context.getString(R.string.oc_error_timeout)

        is UnknownHostException, is ConnectException, is IOException ->
            context.getString(R.string.oc_error_no_connection)

        else -> context.getString(R.string.oc_error_generic)
    }
    if (!SHOW_TECHNICAL_DETAIL) return message
    return t.message
        ?.takeIf { it.isNotBlank() }
        ?.let { detail -> context.getString(R.string.oc_error_technical_detail, message, detail) }
        ?: message
}
