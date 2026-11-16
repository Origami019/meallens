package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class AppErrorTest {

    @Test
    fun stableErrorCodesForUiAndLogs() {
        assertEquals("NO_NETWORK", AppError.NoNetwork.errorCode)
        assertEquals("AUTH", AppError.Auth(AiProvider.QWEN).errorCode)
        assertEquals("RATE_LIMITED", AppError.RateLimited(30).errorCode)
        assertEquals("WEBDAV", AppError.WebDav(405, "Method Not Allowed").errorCode)
        assertEquals("UNKNOWN", AppError.Unknown.errorCode)
    }

    @Test
    fun displayMessageIsUserFacingAndDoesNotIncludeWebDavReason() {
        val error = AppError.WebDav(401, "token=secret")
        assertEquals("WebDAV 操作失败", error.displayMessage)
        assertEquals("WEBDAV", error.errorCode)
    }
}
