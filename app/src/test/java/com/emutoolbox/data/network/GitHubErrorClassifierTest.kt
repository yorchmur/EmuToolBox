package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError
import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubErrorClassifierTest {
    private fun classify(code: Int, vararg headers: Pair<String, String>) =
        GitHubErrorClassifier.classify(code, headers.toMap()::get, nowMillis = 1_000)

    @Test
    fun `success codes are ok`() {
        assertEquals(Classification.Ok, classify(200))
        assertEquals(Classification.Ok, classify(204))
    }

    @Test
    fun `404 needs a follow-up`() = assertEquals(Classification.NotFound, classify(404))

    @Test
    fun `403 with zero remaining is rate limited`() {
        assertEquals(
            Classification.Failed(CheckError.RateLimited(5_000)),
            classify(403, "X-RateLimit-Remaining" to "0", "X-RateLimit-Reset" to "5"),
        )
        assertEquals(
            Classification.Failed(CheckError.RateLimited(null)),
            classify(403, "X-RateLimit-Remaining" to "0"),
        )
    }

    @Test
    fun `429 is rate limited, using Retry-After when there is no reset header`() {
        assertEquals(Classification.Failed(CheckError.RateLimited(31_000)), classify(429, "Retry-After" to "30"))
        assertEquals(Classification.Failed(CheckError.RateLimited(null)), classify(429))
    }

    @Test
    fun `403 with Retry-After is the secondary rate limit`() {
        assertEquals(
            Classification.Failed(CheckError.RateLimited(61_000)),
            classify(403, "X-RateLimit-Remaining" to "12", "Retry-After" to "60"),
        )
    }

    @Test
    fun `other errors are unknown`() {
        assertEquals(Classification.Failed(CheckError.Unknown(403)), classify(403))
        assertEquals(Classification.Failed(CheckError.Unknown(500)), classify(500))
        assertEquals(Classification.Failed(CheckError.Unknown(301)), classify(301))
    }
}
