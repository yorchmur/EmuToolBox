package com.emutoolbox.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emutoolbox.data.db.PanelDao
import com.emutoolbox.di.SupportedAbis
import com.emutoolbox.domain.ReleaseAsset
import com.emutoolbox.domain.decodeTags
import com.emutoolbox.domain.downloadCandidates
import com.emutoolbox.domain.downloadExtension
import com.emutoolbox.domain.isDriversSource
import com.emutoolbox.domain.sanitizeFileName
import com.emutoolbox.domain.uniqueFileName
import com.emutoolbox.shell.Details
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DownloadAvailability {
    data class Available(val asset: ReleaseAsset) : DownloadAvailability
    /** Two or more files a drivers source may download, in the order GitHub lists them. */
    data class Choose(val assets: List<ReleaseAsset>) : DownloadAvailability
    data object NoRelease : DownloadAvailability
    /** The release has nothing this source may download: no APK, or for a drivers source no APK or ZIP. */
    data class NoFile(val isDrivers: Boolean) : DownloadAvailability
}

private fun DownloadAvailability.candidates(): List<ReleaseAsset> = when (this) {
    is DownloadAvailability.Available -> listOf(asset)
    is DownloadAvailability.Choose -> assets
    else -> emptyList()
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
    /** Whether the list of files to choose from is shown; only ever true with [DownloadAvailability.Choose]. */
    val pickerOpen: Boolean = false,
)

@HiltViewModel
class DetailsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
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
        savedStateHandle.getStateFlow(PICKER_OPEN, false),
    ) { row, assets, message, pickerOpen ->
        if (row == null) return@combine DetailsUiState(isLoaded = true) to pickerOpen
        val panel = row.panel
        val isDrivers = isDriversSource(decodeTags(row.tags))
        // Only https files are ever downloaded, so others are never offered.
        val downloadable = assets.filter { isHttps(it.downloadUrl) }.map { ReleaseAsset(it.name, it.downloadUrl) }
        val candidates = downloadCandidates(downloadable, isDrivers, supportedAbis)
        val download = when {
            panel.latestTag == null -> DownloadAvailability.NoRelease
            candidates.isEmpty() -> DownloadAvailability.NoFile(isDrivers)
            candidates.size == 1 -> DownloadAvailability.Available(candidates.single())
            else -> DownloadAvailability.Choose(candidates)
        }
        DetailsUiState(
            isLoaded = true,
            name = row.name,
            previousTag = panel.previousTag,
            latestTag = panel.latestTag,
            webUrl = panel.releaseUrl?.takeIf(::isHttps) ?: row.url.takeIf(::isHttps),
            download = download,
            downloadMessage = message,
            pickerOpen = pickerOpen && download is DownloadAvailability.Choose,
        ) to pickerOpen
    }.onEach { (state, pickerOpen) ->
        // A Refresh left fewer than two files: close the list for good rather than hide it.
        if (pickerOpen && !state.pickerOpen) savedStateHandle[PICKER_OPEN] = false
    }.map { (state, _) -> state }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState())

    /** Downloads the only candidate, or opens the list when there are several. */
    fun download() {
        when (val download = uiState.value.download) {
            is DownloadAvailability.Available -> start(download.asset)
            is DownloadAvailability.Choose -> savedStateHandle[PICKER_OPEN] = true
            else -> Unit
        }
    }

    /** Closes the list and downloads [asset] if it is still one of the current candidates. */
    fun download(asset: ReleaseAsset) {
        val candidates = uiState.value.download.candidates()
        savedStateHandle[PICKER_OPEN] = false
        if (asset in candidates) start(asset)
    }

    fun dismissPicker() {
        savedStateHandle[PICKER_OPEN] = false
    }

    private fun start(asset: ReleaseAsset) {
        val state = uiState.value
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
        val fileName = uniqueFileName(sanitizeFileName(asset.name, downloadExtension(asset.name))) {
            downloader.exists(it)
        }
        val downloadId = downloader.enqueue(asset.downloadUrl, fileName, title = "$name $tag")
        panelDao.setPendingDownload(sourceId, downloadId, tag)
        return DownloadMessage.Started(fileName)
    }

    private companion object {
        const val PICKER_OPEN = "pickerOpen"
    }
}
