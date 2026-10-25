package com.emutoolbox.details

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/** Opens an https address in the default browser; returns false when nothing can handle it. */
fun interface UrlLauncher {
    fun open(url: String): Boolean
}

/** Overridable in tests; null means "use the device browser". */
val LocalUrlLauncher = staticCompositionLocalOf<UrlLauncher?> { null }

@Composable
fun rememberUrlLauncher(): UrlLauncher {
    LocalUrlLauncher.current?.let { return it }
    val context = LocalContext.current
    return remember(context) { BrowserUrlLauncher(context) }
}

private class BrowserUrlLauncher(private val context: Context) : UrlLauncher {
    override fun open(url: String): Boolean {
        if (!isHttps(url)) return false
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
