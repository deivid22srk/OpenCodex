package app.opencodex.customize

import app.opencodex.codex.RpcException
import kotlinx.coroutines.TimeoutCancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/** Failure classification for the Customize surface. */
class CustomizeErrorMapperTest {
    @Test
    fun `method not found maps to UNSUPPORTED`() {
        assertEquals(
            CustomizeErrorKind.UNSUPPORTED,
            CustomizeErrorMapper.classify(RpcException(-32601, "method not found: skills/list")),
        )
    }

    @Test
    fun `experimental gate maps to EXPERIMENTAL_REQUIRED`() {
        val error = RpcException(
            -32600,
            "plugin/search requires experimentalApi capability",
        )
        assertEquals(CustomizeErrorKind.EXPERIMENTAL_REQUIRED, CustomizeErrorMapper.classify(error))
        assertFalse(CustomizeErrorMapper.isUnsupported(error))
    }

    @Test
    fun `auth failures map to AUTH_REQUIRED`() {
        listOf(
            RpcException(-32603, "remote plugin catalog requires authentication"),
            RpcException(-32600, "UnsupportedAuthMode"),
            IllegalStateException("not logged in"),
        ).forEach {
            assertEquals(CustomizeErrorKind.AUTH_REQUIRED, CustomizeErrorMapper.classify(it))
        }
    }

    @Test
    fun `plugins disabled maps to FEATURE_DISABLED`() {
        assertEquals(
            CustomizeErrorKind.FEATURE_DISABLED,
            CustomizeErrorMapper.classify(RpcException(-32600, "plugins are disabled")),
        )
    }

    @Test
    fun `invalid params and exactly-one-selector map to INVALID_REQUEST`() {
        assertEquals(
            CustomizeErrorKind.INVALID_REQUEST,
            CustomizeErrorMapper.classify(RpcException(-32602, "invalid params")),
        )
        assertEquals(
            CustomizeErrorKind.INVALID_REQUEST,
            CustomizeErrorMapper.classify(
                RpcException(-32600, "plugin/install requires exactly one of marketplacePath or remoteMarketplaceName"),
            ),
        )
        assertEquals(
            CustomizeErrorKind.INVALID_REQUEST,
            CustomizeErrorMapper.classify(IllegalArgumentException("pluginName is required")),
        )
    }

    @Test
    fun `marketplace load failure maps to MARKETPLACE_LOAD_FAILED`() {
        assertEquals(
            CustomizeErrorKind.MARKETPLACE_LOAD_FAILED,
            CustomizeErrorMapper.classify(RpcException(-32603, "failed to list marketplace plugins")),
        )
    }

    @Test
    fun `transport failures map to TRANSPORT`() {
        listOf(
            IOException("broken pipe"),
            SocketTimeoutException("timeout"),
            IllegalStateException("Not initialized"),
        ).forEach {
            assertEquals(CustomizeErrorKind.TRANSPORT, CustomizeErrorMapper.classify(it))
        }
    }

    @Test
    fun `null and unknown map to UNKNOWN`() {
        assertEquals(CustomizeErrorKind.UNKNOWN, CustomizeErrorMapper.classify(null))
        assertEquals(CustomizeErrorKind.UNKNOWN, CustomizeErrorMapper.classify(RuntimeException("weird")))
    }

    @Test
    fun `failure keeps the method and technical detail`() {
        val failure = CustomizeErrorMapper.failure(
            RpcException(-32601, "method not found"),
            method = "plugin/list",
        )
        assertEquals(CustomizeErrorKind.UNSUPPORTED, failure.kind)
        assertEquals("plugin/list", failure.method)
        assertTrue(failure.detail!!.contains("method not found"))
    }

    @Test
    fun `isUnsupported only true for missing methods`() {
        assertTrue(CustomizeErrorMapper.isUnsupported(RpcException(-32601, "no such method")))
        assertFalse(CustomizeErrorMapper.isUnsupported(RpcException(-32600, "plugins are disabled")))
        assertFalse(CustomizeErrorMapper.isUnsupported(null))
    }
}