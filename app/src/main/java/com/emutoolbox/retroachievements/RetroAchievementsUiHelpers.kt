package com.emutoolbox.retroachievements

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import com.emutoolbox.R
import com.emutoolbox.domain.RetroAchievementsError

@Composable
internal fun raErrorText(error: RetroAchievementsError): String = when (error) {
    RetroAchievementsError.NotSignedIn,
    RetroAchievementsError.InvalidCredentials,
    -> stringResource(R.string.ra_error_invalid_credentials)
    RetroAchievementsError.NoNetwork -> stringResource(R.string.ra_error_no_network)
    RetroAchievementsError.RateLimited -> stringResource(R.string.ra_error_rate_limited)
    RetroAchievementsError.NotFound -> stringResource(R.string.ra_error_not_found)
    RetroAchievementsError.ServerUnavailable -> stringResource(R.string.ra_error_server)
    is RetroAchievementsError.Unexpected -> error.httpCode
        ?.let { stringResource(R.string.ra_error_unexpected_code, it) }
        ?: stringResource(R.string.ra_error_unexpected)
}

/** Displays a RetroAchievements icon or badge with flat retro corners and a fallback placeholder. */
@Composable
internal fun RaMediaImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val fallback = painterResource(R.drawable.ic_game_placeholder)
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        placeholder = fallback,
        error = fallback,
        fallback = fallback,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.background),
    )
}
