package app.retrowave.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.retrowave.player.data.db.TrackEntity
import app.retrowave.player.ui.theme.LocalRetroPalette

/**
 * Persistent Mini Player docked above bottom navigation.
 * Connects strictly to the existing centralized PlaybackController — never creates a second player.
 * Per user preference, visible ONLY while music is actively playing on non-Deck tabs.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersistentMiniPlayer(
    visible: Boolean,
    track: TrackEntity?,
    isPlaying: Boolean,
    progress: Float,
    reducedMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    onOpenDeck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRetroPalette.current

    AnimatedVisibility(
        visible = visible && track != null,
        enter = if (reducedMotion) fadeIn() else slideInVertically { it } + fadeIn(),
        exit = if (reducedMotion) fadeOut() else slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        if (track == null) return@AnimatedVisibility
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.panelElevated)
                .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenDeck)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CassetteArtwork(
                    artUri = track.albumArtUri,
                    contentDescription = track.album,
                    cornerRadius = 4.dp,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (!reducedMotion && isPlaying) {
                            Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        } else Modifier
                    )
                    Text(
                        text = track.artist,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = palette.chassis,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = palette.accent,
                trackColor = palette.border
            )
        }
    }
}
