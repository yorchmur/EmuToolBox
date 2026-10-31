package com.emutoolbox.updates

import com.emutoolbox.data.db.PanelEntity
import com.emutoolbox.data.db.PanelErrorKind
import com.emutoolbox.data.db.PanelWithSource
import com.emutoolbox.domain.CheckError
import com.emutoolbox.domain.isUpdateAvailable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDetectionTest {

    @Test
    fun `newer release is an update`() = assertTrue(isUpdateAvailable(latestTag = "v1.19", previousTag = "v1.18"))

    @Test
    fun `same release is not an update`() = assertFalse(isUpdateAvailable(latestTag = "v1.19", previousTag = "v1.19"))

    @Test
    fun `never downloaded with a release is an update`() = assertTrue(isUpdateAvailable(latestTag = "v1.19", previousTag = null))

    @Test
    fun `never checked is not an update`() {
        assertFalse(isUpdateAvailable(latestTag = null, previousTag = null))
        assertFalse(isUpdateAvailable(latestTag = null, previousTag = "v1.18"))
    }

    @Test
    fun `tags are compared as exact text`() = assertTrue(isUpdateAvailable(latestTag = "V1.19", previousTag = "v1.19"))

    private fun row(id: Long, latest: String?, previous: String?, error: PanelErrorKind? = null) = PanelWithSource(
        panel = PanelEntity(sourceId = id, latestTag = latest, previousTag = previous, errorKind = error),
        name = "App $id",
        url = "https://github.com/o/r$id",
        tags = "",
    )

    @Test
    fun `counter counts panels with an update`() {
        val state = AppsUiState(
            panels = listOf(
                row(1, "v2", "v1"),
                row(2, "v2", "v2"),
                row(3, "v1", null),
                row(4, null, null),
            ).map { it.toUi() },
        )
        assertEquals(2, state.updateCount)
    }

    @Test
    fun `counter is zero with no updates`() {
        assertEquals(0, AppsUiState(panels = listOf(row(1, "v2", "v2").toUi())).updateCount)
        assertEquals(0, AppsUiState().updateCount)
    }

    @Test
    fun `failed check keeps the last known update state`() {
        val ui = row(1, "v2", "v1", PanelErrorKind.NO_NETWORK).toUi()
        assertEquals(PanelStatus.UPDATE_AVAILABLE, ui.status)
        assertEquals(CheckError.NoNetwork, ui.failure)
    }

    @Test
    fun `panel maps stored errors back to reasons`() {
        val rateLimited = PanelWithSource(
            PanelEntity(sourceId = 1, errorKind = PanelErrorKind.RATE_LIMITED, rateLimitResetAt = 42L),
            name = "A",
            url = "https://github.com/a/b",
            tags = "",
        ).toUi()
        assertEquals(PanelStatus.NOT_CHECKED, rateLimited.status)
        assertEquals(CheckError.RateLimited(42L), rateLimited.failure)

        val unknown = PanelWithSource(
            PanelEntity(sourceId = 1, errorKind = PanelErrorKind.UNKNOWN, errorDetail = "502"),
            name = "A",
            url = "https://github.com/a/b",
            tags = "",
        ).toUi()
        assertEquals(CheckError.Unknown(502), unknown.failure)
    }
}
