package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.gamelaunch.frontend.domain.model.GameSort

/** How often the selection moves while a direction is held. */
internal const val HOLD_REPEAT_MS = 75L

/** Composition-owned focus and overlays. Only navigation cursors survive recreation. */
internal class HomeScreenState {
    /**
     * The system Home is on, or was last opened from. Its id, not its place in the list, because the
     * list can change order (most played first, for example) while a system or a game is open.
     */
    var focusedSystem by mutableStateOf<String?>(null)
    var appFocusIndex by mutableIntStateOf(0)
    var gridFocusIndex by mutableIntStateOf(0)
    var recentFocusIndex by mutableIntStateOf(0)
    var favFocusIndex by mutableIntStateOf(0)
    var gridPageSize by mutableIntStateOf(0)
    var optionsFocusIndex by mutableIntStateOf(0)
    var showGameOptions by mutableStateOf(false)
    /** The system "Replace artwork" was chosen for, while eOr asks if that's really wanted. */
    var replaceArtworkFor by mutableStateOf<String?>(null)
    var showLockConfirm by mutableStateOf(false)
    var showUnlock by mutableStateOf(false)
    var unlockError by mutableStateOf<String?>(null)
    var isFocused by mutableStateOf(false)

    val friendsControls = ScrollTabControls()
    val achievementsControls = ScrollTabControls()

    val focusRequester = FocusRequester()
    var heldDirection by mutableStateOf<Key?>(null)
        private set
    private var repeatJob: Job? = null

    /** Where [focusedSystem] is in [platforms]: the first one until the player moves, or if it's gone. */
    fun systemIndex(platforms: List<String>): Int = platforms.indexOf(focusedSystem).coerceAtLeast(0)

    /** Moves one system left or right. The list is a loop: after the last comes the first. */
    fun moveSystem(platforms: List<String>, delta: Int) {
        if (platforms.isEmpty()) return
        focusedSystem = platforms[(systemIndex(platforms) + delta).mod(platforms.size)]
    }

    fun stopRepeat() {
        repeatJob?.cancel()
        repeatJob = null
        heldDirection = null
    }

    fun startHold(scope: CoroutineScope, key: Key, move: (Key) -> Boolean) {
        stopRepeat()
        heldDirection = key
        repeatJob = scope.launch {
            delay(320)
            while (isActive) {
                if (!move(key)) break
                delay(HOLD_REPEAT_MS)
            }
        }
    }

    companion object {
        val Saver = listSaver<HomeScreenState, Any?>(
            save = { listOf(it.focusedSystem, it.appFocusIndex, it.gridFocusIndex, it.recentFocusIndex, it.favFocusIndex) },
            restore = { HomeScreenState().apply {
                focusedSystem = it[0] as String?
                appFocusIndex = it[1] as Int
                gridFocusIndex = it[2] as Int
                recentFocusIndex = it[3] as Int
                favFocusIndex = it[4] as Int
            } },
        )
    }
}

@Composable
internal fun rememberHomeScreenState(): HomeScreenState =
    rememberSaveable(saver = HomeScreenState.Saver) { HomeScreenState() }

internal data class HomeActions(
    val enterSystem: (String) -> Unit,
    val exitToSystems: () -> Unit,
    val focusSystem: (String) -> Unit,
    val onGameSelected: (Int) -> Unit,
    val toggleMute: () -> Unit,
    val selectTopTab: (TopTab) -> Unit,
    val setGameGridColumns: (Int) -> Unit,
    val setGameSort: (GameSort) -> Unit,
    val refreshApps: () -> Unit,
    val launchApp: (String) -> Unit,
    /** Dual-screen: trade the menu and artwork panels. */
    val swapScreens: () -> Unit = {},
    val onEmptyPage: (EmptyPageAction) -> Unit = {},
    /** Opens one settings page, or asks to unlock while eOr is locked. */
    val openSettings: (route: String) -> Unit = {},
)
