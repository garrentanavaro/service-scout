package com.servicescout.app.ui.util

import com.servicescout.app.R
import com.servicescout.app.ui.auth.parseApiFailure
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException

class ErrorTextTest {
    @Before
    fun strings() {
        AppText.init { id ->
            when (id) {
                R.string.error_network -> "network"
                R.string.error_server -> "server"
                R.string.error_generic -> "generic"
                else -> "?"
            }
        }
    }

    private fun http(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

    @Test
    fun showsTheApiMessage() {
        val e = http(400, """{"error":{"code":"BAD_REQUEST","message":"Booking cannot be cancelled at this stage"}}""")
        assertEquals("Booking cannot be cancelled at this stage", userMessage(e))
    }

    @Test
    fun fallsBackToTheServerMessageWithoutABody() {
        assertEquals("server", userMessage(http(500, "")))
        assertEquals("server", userMessage(http(502, "<html>Bad gateway</html>")))
        assertEquals("server", userMessage(http(400, """{"error":{"code":"X","message":""}}""")))
    }

    @Test
    fun neverShowsTheRawExceptionText() {
        assertEquals("network", userMessage(ConnectException("Failed to connect to /10.0.2.2:4000")))
        assertEquals("network", userMessage(IOException("timeout")))
        assertEquals("generic", userMessage(IllegalStateException("Expected BEGIN_OBJECT")))
    }

    @Test
    fun readsATimedSuspension() {
        val e = http(403, """{"error":{"code":"ACCOUNT_SUSPENDED","message":"Your account is suspended until 2026-10-30T00:00:00.000Z.","suspendedUntil":"2026-10-30T00:00:00.000Z","indefinite":false}}""")
        val failure = parseApiFailure(e)
        assertTrue(failure.suspended)
        assertEquals("2026-10-30T00:00:00.000Z", failure.suspendedUntil)
    }

    @Test
    fun readsAnIndefiniteSuspensionWithoutAnEndDate() {
        val e = http(403, """{"error":{"code":"ACCOUNT_SUSPENDED","message":"Your account is suspended.","suspendedUntil":null,"indefinite":true}}""")
        val failure = parseApiFailure(e)
        assertTrue(failure.suspended)
        assertNull(failure.suspendedUntil)
    }

    @Test
    fun wrongPasswordIsNotASuspension() {
        val failure = parseApiFailure(http(401, """{"error":{"code":"INVALID_CREDENTIALS","message":"Invalid email/phone or password"}}"""))
        assertFalse(failure.suspended)
        assertEquals("Invalid email/phone or password", failure.message)
        assertEquals("network", parseApiFailure(IOException()).message)
    }
}
