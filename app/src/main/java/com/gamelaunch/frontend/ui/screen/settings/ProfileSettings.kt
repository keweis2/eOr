package com.gamelaunch.frontend.ui.screen.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.domain.friends.FriendStatus
import com.gamelaunch.frontend.ui.screen.friends.FriendsViewModel

/** Profile: RetroAchievements and friends. */
@Composable
internal fun ProfileSettings(
    viewModel: SettingsViewModel,
    friends: FriendsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ui by friends.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsCategory.PROFILE.title, onBack, help = SettingsCategory.PROFILE.summary) {
        SettingsGroup {
            LinkRow(
                "RetroAchievements", if (state.raLoggedIn) "Signed in as ${state.raUsername}" else "Not signed in",
                help = "Sign in to see your points and achievements.",
            ) { open(SettingsPage.RETRO_ACHIEVEMENTS) }
        }
        if (ui.enabled) PendingFriend(ui, friends)
        SettingsGroup {
            SwitchRow(
                "Friends", ui.enabled, friends::setEnabled,
                if (ui.engineSupported) "No account, nothing stored online" else "Doesn't work with this device's processor",
                help = "See what friends played last. Off stops all sharing and hides the Friends tab.",
                enabled = ui.engineSupported || ui.enabled,
            )
            if (ui.enabled && ui.engineSupported) {
                var name by rememberSaveable(ui.displayName) { mutableStateOf(ui.displayName) }
                SettingsTextField("My name", name, { name = it }, onDone = {
                    if (name.isBlank()) name = ui.displayName
                    else if (name.trim() != ui.displayName) friends.saveDisplayName(name.trim())
                })
                LinkRow(
                    "Add a friend", "Share or type a code, or find one nearby",
                    help = "Share your code, type theirs, or find each other on the same Wi-Fi.",
                ) { open(SettingsPage.ADD_FRIEND) }
                val known = ui.active.size + ui.outgoing.size
                LinkRow(
                    "My friends",
                    when {
                        ui.incoming.isNotEmpty() -> "${count(known, "friend")}, ${count(ui.incoming.size, "request")}"
                        known == 0 -> "No friends yet"
                        else -> count(known, "friend")
                    },
                    help = "Requests and the friends you have.",
                ) { open(SettingsPage.MY_FRIENDS) }
            }
        }
    }
}

/** Someone's friend link was opened on this device. It always needs a yes. */
@Composable
private fun PendingFriend(ui: FriendsViewModel.UiState, friends: FriendsViewModel) {
    val link = ui.pendingLink ?: return
    SettingsGroup {
        InfoRow("Add ${link.displayName ?: (link.deviceId.take(12) + "…")} as a friend?", "From the link you opened")
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccentButton("Add", friends::confirmPendingLink, Modifier.weight(1f))
            SoftButton("No thanks", friends::dismissPendingLink, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun RetroAchievementsSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(
        SettingsPage.RETRO_ACHIEVEMENTS.title, onBack, help = "Sign in to see your points and achievements.",
    ) {
        SettingsNote("Sign in with your account from retroachievements.org to see your points and achievements.")
        SettingsGroup {
            SettingsTextField("Username", state.raUsername, viewModel::updateRaUsername)
            SettingsTextField("Password", state.raPassword, viewModel::updateRaPassword, password = true)
            ActionRow(
                if (state.raLoggedIn) "Sign in again" else "Sign in", "Sign in",
                state.raLoginResult ?: if (state.raLoggedIn) "Signed in" else null,
                busy = state.raLoggingIn,
            ) { viewModel.saveRaCredentials() }
            if (state.raLoggedIn) ActionRow("Sign out", "Sign out") { viewModel.signOutRa() }
        }
        SettingsNote(
            "Optional: a web API key also shows your rank and recent games. Find it on retroachievements.org " +
                "under Settings, then Keys."
        )
        SettingsGroup {
            SettingsTextField(
                "Web API key", state.raApiKey, viewModel::updateRaApiKey, password = true, onDone = viewModel::saveRaApiKey,
            )
        }
    }
}

@Composable
internal fun AddFriendSettings(friends: FriendsViewModel, onBack: () -> Unit) {
    val ui by friends.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var code by rememberSaveable { mutableStateOf("") }
    // Being findable ends with this page.
    DisposableEffect(Unit) { onDispose { friends.stopNearby() } }
    SettingsDetailScaffold(
        SettingsPage.ADD_FRIEND.title, onBack, help = "Share your code, type theirs, or find each other on the same Wi-Fi.",
    ) {
        PendingFriend(ui, friends)
        SettingsNote("You add them and they add you back. Then you're connected.")
        ui.status?.let { SettingsNote(it, MaterialTheme.colorScheme.onSurface) }
        SettingsGroup {
            val link = ui.myShareLink
            ActionRow(
                "Share my code", "Share", if (link == null) "Getting your code…" else null, busy = link == null,
                help = "Send your code with any app.",
            ) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Add me on eOr: $link")
                runCatching { context.startActivity(Intent.createChooser(send, "Share my code")) }
            }
        }
        SettingsGroup {
            SettingsTextField("A friend's code or link", code, { code = it })
            ActionRow("Add this friend", "Add", enabled = code.isNotBlank()) {
                friends.addFriend(code)
                code = ""
            }
        }
        SettingsGroup {
            ActionRow(
                "Find friends nearby", if (ui.scanningNearby) "Stop" else "Find",
                when {
                    !ui.scanningNearby -> "Both of you open this on the same Wi-Fi"
                    ui.nearby.isEmpty() -> "Looking for players…"
                    else -> "Pick your friend"
                },
                help = "Both of you open this on the same Wi-Fi, then pick each other.",
            ) { if (ui.scanningNearby) friends.stopNearby() else friends.startNearby() }
            if (ui.scanningNearby) ui.nearby.forEach { peer ->
                // Anyone on the Wi-Fi can use any name, so the start of the ID is there to compare.
                ActionRow(peer.displayName, "Add", "Unverified name, ID ${peer.deviceId.take(7)}…", key = "near ${peer.deviceId}") {
                    friends.addNearby(peer)
                }
            }
        }
    }
}

@Composable
internal fun MyFriendsSettings(friends: FriendsViewModel, onBack: () -> Unit) {
    val ui by friends.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.MY_FRIENDS.title, onBack, help = "Requests and the friends you have.") {
        ui.incoming.forEach { friend ->
            SettingsGroup {
                InfoRow(friend.displayName, "Wants to be your friend")
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentButton("Accept", { friends.acceptRequest(friend.deviceId) }, Modifier.weight(1f))
                    SoftButton("Decline", { friends.declineRequest(friend.deviceId) }, Modifier.weight(1f))
                }
            }
        }
        val all = ui.active + ui.outgoing
        if (all.isEmpty()) SettingsNote("No friends yet. Share your code to get started.")
        else SettingsGroup {
            all.forEach { friend ->
                ActionRow(
                    friend.displayName, "Remove",
                    if (friend.status == FriendStatus.PENDING_OUT) "Waiting for them to add you back" else "Connected",
                    help = "Stops sharing with this friend.", key = "friend ${friend.deviceId}",
                ) { friends.removeFriend(friend.deviceId) }
            }
        }
        SettingsGroup {
            ActionRow("Check for news from friends", "Check", help = "Asks for what your friends played last.") { friends.refresh() }
        }
    }
}
