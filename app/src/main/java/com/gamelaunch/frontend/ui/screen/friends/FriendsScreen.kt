package com.gamelaunch.frontend.ui.screen.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.gamelaunch.frontend.domain.friends.Friend
import com.gamelaunch.frontend.domain.model.raAvatarUrl
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.ui.component.EmptyPage
import com.gamelaunch.frontend.ui.screen.home.ScrollTabControls
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.cardSoftColors
import com.gamelaunch.frontend.ui.theme.softCardSurface

private val Gold = Color(0xFFFFC04D)

@Composable
fun FriendsScreen(
    onGoToSettings: () -> Unit,
    controls: ScrollTabControls,
    /** While locked, [onGoToSettings] asks to unlock first. */
    isLocked: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: FriendsViewModel = hiltViewModel()
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refresh() }

    val addLabel = if (isLocked) "Unlock" else "Add a friend"
    // The only button here is the way into Settings; it exists when empty or when requests wait.
    if (ui.active.isEmpty() || ui.incoming.isNotEmpty()) controls.PrimaryAction(if (ui.incoming.isNotEmpty() && !isLocked) "Requests" else addLabel, onGoToSettings)

    if (ui.active.isEmpty() && ui.incoming.isEmpty()) {
        EmptyPage("Add a friend to see what they're playing", addLabel, onGoToSettings, modifier)
        return
    }

    // One color for every card, the same as the system cards.
    val colors = cardSoftColors()
    LazyColumn(
        state = controls.listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (ui.incoming.isNotEmpty()) {
            item {
                Text(
                    "${ui.incoming.size} friend request${if (ui.incoming.size == 1) "" else "s"} — open Settings ▸ Friends to accept",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .softCardSurface(colors, selected = true)
                        .clickable(onClick = onGoToSettings)
                        .padding(14.dp)
                )
            }
        }
        items(ui.active) { friend -> FriendCard(friend, colors) }
    }
}

@Composable
private fun FriendCard(friend: Friend, colors: SoftColors) {
    Row(
        modifier = Modifier.fillMaxWidth().softCardSurface(colors).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar: RA profile pic if available, else a generic badge.
        if (friend.ra != null) {
            AsyncImage(
                model = raAvatarUrl(friend.ra.username),
                contentDescription = null,
                modifier = Modifier.size(46.dp).clip(CircleShape).background(colors.text.copy(alpha = 0.10f))
            )
        } else {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(colors.text.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Group, contentDescription = null, tint = colors.text)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                friend.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val lp = friend.lastPlayed
            if (lp != null) {
                val platform = PlatformDefinitions.byId[lp.platform]?.displayName ?: lp.platform
                Text(
                    "Playing ${lp.title}${if (platform.isNotBlank()) " · $platform" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.quietText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text("No games played yet", style = MaterialTheme.typography.bodySmall, color = colors.quietText)
            }
            Text(lastSeen(friend.profileUpdatedAt), style = MaterialTheme.typography.labelSmall, color = colors.quietText)
        }
        if (friend.ra != null) {
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${friend.ra.points}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.text)
                }
                Text("points", style = MaterialTheme.typography.labelSmall, color = colors.quietText)
            }
        }
    }
}

/** Human-friendly "updated Xm ago" from a friend's own profile timestamp. */
private fun lastSeen(updatedAt: Long?): String {
    if (updatedAt == null || updatedAt <= 0) return "Not synced yet"
    val mins = (System.currentTimeMillis() - updatedAt) / 60_000
    return when {
        mins < 1 -> "Updated just now"
        mins < 60 -> "Updated ${mins}m ago"
        mins < 1440 -> "Updated ${mins / 60}h ago"
        else -> "Updated ${mins / 1440}d ago"
    }
}
