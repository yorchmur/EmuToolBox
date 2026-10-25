package com.emutoolbox

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.emutoolbox.details.DownloadReconciler
import com.emutoolbox.shell.AppShell
import com.emutoolbox.shell.UserMessages
import com.emutoolbox.ui.theme.EmuToolBoxTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var reconciler: DownloadReconciler

    @Inject lateinit var userMessages: UserMessages

    private val downloadCompleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reconcileDownloads()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The palette is always light, so keep dark bar icons even in system dark mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            EmuToolBoxTheme {
                AppShell(messages = userMessages.messages)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The broadcast comes from the download provider, another app, so the receiver must be
        // exported. It carries no data we trust: reconciling only re-queries our own download ids.
        ContextCompat.registerReceiver(
            this,
            downloadCompleteReceiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onResume() {
        super.onResume()
        reconcileDownloads()
    }

    override fun onStop() {
        unregisterReceiver(downloadCompleteReceiver)
        super.onStop()
    }

    private fun reconcileDownloads() {
        lifecycleScope.launch { reconciler.reconcile() }
    }
}
