package com.emutoolbox.data.network

import com.emutoolbox.domain.CheckError

sealed interface Classification {
    data object Ok : Classification

    /** `404` on `releases/latest`: either the repository is missing or it has no releases. */
    data object NotFound : Classification
    data class Failed(val error: CheckError) : Classification
}

/** Pure mapping from an HTTP status and its headers to what the check means. */
object GitHubErrorClassifier {
    fun classify(code: Int, header: (String) -> String?, nowMillis: Long): Classification = when {
        code in 200..299 -> Classification.Ok
        code == 404 -> Classification.NotFound
        isRateLimited(code, header) -> Classification.Failed(CheckError.RateLimited(resetAtMillis(header, nowMillis)))
        else -> Classification.Failed(CheckError.Unknown(code))
    }

    /** Primary limit: `403` with no remaining requests. Secondary limit: `403` with `Retry-After`. */
    private fun isRateLimited(code: Int, header: (String) -> String?): Boolean =
        code == 429 ||
            (code == 403 && (header("X-RateLimit-Remaining")?.trim() == "0" || header("Retry-After") != null))

    private fun resetAtMillis(header: (String) -> String?, nowMillis: Long): Long? {
        header("X-RateLimit-Reset")?.trim()?.toLongOrNull()?.let { return it * 1000 }
        return header("Retry-After")?.trim()?.toLongOrNull()?.let { nowMillis + it * 1000 }
    }
}
