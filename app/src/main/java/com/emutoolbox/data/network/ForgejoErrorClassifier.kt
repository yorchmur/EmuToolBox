package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError

/**
 * Pure mapping from a Forgejo server's HTTP status and headers to what the check means, as
 * [GitHubErrorClassifier] does for GitHub. git.eden-emu.dev sends no `X-RateLimit-*` headers itself; a
 * limit would come from Cloudflare as `429`, usually with `Retry-After`.
 */
object ForgejoErrorClassifier {
    fun classify(code: Int, header: (String) -> String?, nowMillis: Long): Classification = when {
        code in 200..299 -> Classification.Ok
        code == 404 -> Classification.NotFound
        isRateLimited(code, header) -> Classification.Failed(CheckError.RateLimited(resetAtMillis(header, nowMillis)))
        else -> Classification.Failed(CheckError.Unknown(code))
    }

    private fun isRateLimited(code: Int, header: (String) -> String?): Boolean =
        code == 429 || (code == 403 && header("X-RateLimit-Remaining")?.trim() == "0")

    /** `Retry-After` in seconds, else `X-RateLimit-Reset` as epoch seconds; null when neither is usable. */
    private fun resetAtMillis(header: (String) -> String?, nowMillis: Long): Long? {
        header("Retry-After")?.trim()?.toLongOrNull()?.let { return nowMillis + it * 1000 }
        return header("X-RateLimit-Reset")?.trim()?.toLongOrNull()?.let { it * 1000 }
    }
}
