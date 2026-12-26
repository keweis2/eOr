package com.gamelaunch.frontend.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gamelaunch.frontend.launcher.LaunchScreen
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.gameLaunchScreens: DataStore<Preferences> by preferencesDataStore(name = "game_launch_screens")

/**
 * Per-game overrides for which panel a dual-screen device launches a game on. A game with no
 * override follows the global "launch games on the top screen" setting.
 */
@Singleton
class GameLaunchScreenStore @Inject constructor(@ApplicationContext private val context: Context) {

    fun observe(gameId: Long): Flow<LaunchScreen?> =
        context.gameLaunchScreens.data.map { screenFor(it[TOP], it[BOTTOM], gameId) }

    suspend fun get(gameId: Long): LaunchScreen? = observe(gameId).first()

    suspend fun set(gameId: Long, screen: LaunchScreen?) {
        context.gameLaunchScreens.edit { prefs ->
            val (top, bottom) = withOverride(prefs[TOP].orEmpty(), prefs[BOTTOM].orEmpty(), gameId, screen)
            prefs[TOP] = top
            prefs[BOTTOM] = bottom
        }
    }

    companion object {
        private val TOP = stringSetPreferencesKey("top")
        private val BOTTOM = stringSetPreferencesKey("bottom")

        internal fun screenFor(top: Set<String>?, bottom: Set<String>?, gameId: Long): LaunchScreen? {
            val id = gameId.toString()
            return when {
                top?.contains(id) == true -> LaunchScreen.TOP
                bottom?.contains(id) == true -> LaunchScreen.BOTTOM
                else -> null
            }
        }

        /** The two id sets after giving [gameId] [screen] (null clears its override). */
        internal fun withOverride(
            top: Set<String>,
            bottom: Set<String>,
            gameId: Long,
            screen: LaunchScreen?,
        ): Pair<Set<String>, Set<String>> {
            val id = gameId.toString()
            return Pair(
                if (screen == LaunchScreen.TOP) top + id else top - id,
                if (screen == LaunchScreen.BOTTOM) bottom + id else bottom - id,
            )
        }
    }
}
