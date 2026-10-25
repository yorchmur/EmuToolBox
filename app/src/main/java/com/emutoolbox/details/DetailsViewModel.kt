package com.emutoolbox.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.di.SupportedAbis
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.sanitizeApkFileName
import com.emutoolbox.domain.selectApk
import com.emutoolbox.domain.uniqueFileName
import com.emutoolbox.shell.Details
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DownloadAvailability {
    data class Available(val asset: ReleaseAsset) : DownloadAvailability
    data object NoRelease : DownloadAvailability
    data object NoApk : DownloadAvailability
}

sealed interface DownloadMessage {
    data class Started(val fileName: String) : DownloadMessage
    data object Failed : DownloadMessage
}

data class DetailsUiState(
    val isLoaded: Boolean = false,
    val name: String = "",
    val previousTag: String? = null,
    val latestTag: String? = null,
    /** Release page, else repository page; always https, null if neither is. */
    val webUrl: String? = null,
    val download: DownloadAvailability = DownloadAvailability.NoRelease,
    val downloadMessage: DownloadMessage? = null,
)

@HiltViewModel
class DetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val panelDao: PanelDao,
    private val downloader: Downloader,
    @param:SupportedAbis private val supportedAbis: List<String>,
) : ViewModel() {
    private val sourceId: Long = checkNotNull(savedStateHandle[Details.SOURCE_ID])
    private val message = MutableStateFlow<DownloadMessage?>(null)
    private var downloading = false

    val uiState: StateFlow<DetailsUiState> = combine(
        panelDao.observePanel(sourceId),
        panelDao.observeAssets(sourceId),
        message,
    ) { row, assets, message ->
        if (row == null) return@combine DetailsUiState(isLoaded = true)
        val panel = row.panel
        val apk = selectApk(assets.map { ReleaseAsset(it.name, it.downloadUrl) }, supportedAbis)
        DetailsUiState(
            isLoaded = true,
            name = row.name,
            previousTag = panel.previousTag,
            latestTag = panel.latestTag,
            webUrl = panel.releaseUrl?.takeIf(::isHttps) ?: row.url.takeIf(::isHttps),
            download = when {
                panel.latestTag == null -> DownloadAvailability.NoRelease
                apk == null -> DownloadAvailability.NoApk
                else -> DownloadAvailability.Available(apk)
            },
            downloadMessage = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState())

    fun download() {
        val state = uiState.value
        val asset = (state.download as? DownloadAvailability.Available)?.asset ?: return
        val tag = state.latestTag ?: return
        if (downloading) return
        downloading = true
        viewModelScope.launch {
            message.value = try {
                startDownload(asset, tag, state.name)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                DownloadMessage.Failed
            } finally {
                downloading = false
            }
        }
    }

    private suspend fun startDownload(asset: ReleaseAsset, tag: String, name: String): DownloadMessage {
        if (!isHttps(asset.downloadUrl)) return DownloadMessage.Failed
        val fileName = uniqueFileName(sanitizeApkFileName(asset.name)) { downloader.exists(it) }
        val downloadId = downloader.enqueue(asset.downloadUrl, fileName, title = "$name $tag")
        panelDao.setPendingDownload(sourceId, downloadId, tag)
        return DownloadMessage.Started(fileName)
    }
}
