package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import org.junit.Assert.assertEquals
import org.junit.Test

class ForgejoErrorClassifierTest {
    private val now = 1_700_000_000_000L

    private fun classify(code: Int, vararg headers: Pair<String, String>): Classification {
        val map = headers.toMap()
        return ForgejoErrorClassifier.classify(code, { map[it] }, now)
    }

    @Test
    fun `2xx is ok and 404 is not found`() {
        assertEquals(Classification.Ok, classify(200))
        assertEquals(Classification.Ok, classify(204))
        assertEquals(Classification.NotFound, classify(404))
    }

    @Test
    fun `429 is rate limited, with Retry-After as the reset time`() {
        assertEquals(Classification.Failed(CheckError.RateLimited(now + 30_000)), classify(429, "Retry-After" to "30"))
        assertEquals(Classification.Failed(CheckError.RateLimited(null)), classify(429))
        assertEquals(Classification.Failed(CheckError.RateLimited(null)), classify(429, "Retry-After" to "soon"))
    }

    @Test
    fun `403 with no remaining requests is rate limited, with X-RateLimit-Reset as the reset time`() {
        assertEquals(
            Classification.Failed(CheckError.RateLimited(1_700_000_600_000L)),
            classify(403, "X-RateLimit-Remaining" to "0", "X-RateLimit-Reset" to "1700000600"),
        )
    }

    @Test
    fun `other codes are unknown`() {
        assertEquals(Classification.Failed(CheckError.Unknown(403)), classify(403))
        assertEquals(Classification.Failed(CheckError.Unknown(500)), classify(500))
        assertEquals(Classification.Failed(CheckError.Unknown(301)), classify(301))
    }
}
