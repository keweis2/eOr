package com.gamelaunch.frontend.ui.dualscreen

import androidx.compose.foundation.background

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.ui.draw.clip

import com.gamelaunch.frontend.ui.screen.settings.MiniHome

import android.app.Presentation
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gamelaunch.frontend.image.StorageArrival
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.ui.component.DeviceStatusIcons
import com.gamelaunch.frontend.ui.screen.detail.FadingArtWash
import com.gamelaunch.frontend.ui.screen.home.SystemPreviewFan
import com.gamelaunch.frontend.ui.theme.AmbientBackground
import com.gamelaunch.frontend.ui.theme.AppTheme
import com.gamelaunch.frontend.ui.theme.BrandBlue
import java.io.File

/**
 * A [Presentation] that renders eOr's game artwork full-bleed on a second physical display (the
 * top panel of a dual-screen handheld). It never takes window
 * focus, and passes any controller events on to the menu Activity.
 *
 * The content is Compose hosted in a [ComposeView]. Because a Presentation is not an Activity, the
 * ComposeView's ViewTree owners must be wired up manually — we reuse the host [activity] as the
 * lifecycle / view-model-store / saved-state owner. State comes from [ArtworkBus].
 */
class ArtworkPresentation(
    private val activity: ComponentActivity,
    display: Display,
    private val artworkBus: ArtworkBus,
) : Presentation(activity, display) {

    // The menu owns navigation.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        activity.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        activity.dispatchGenericMotionEvent(event)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Passive display: black backdrop, never focusable so the menu Activity keeps input focus.
        window?.apply {
            setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))
            addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            // Full-bleed: no title, cover the whole panel.
            decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        }

        val composeView = ComposeView(context).apply {
            // Reuse the Activity as the owner of the Compose ViewTree (a Presentation has no owners
            // of its own). Without these, ComposeView throws when it composes.
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setContent {
                ArtworkScreen(artworkBus)
            }
        }
        setContentView(composeView)
    }
}

@Composable
internal fun ArtworkScreen(artworkBus: ArtworkBus) {
    // Collect for the composition's lifetime: artwork can stay visible while a game stops the menu.
    val state by artworkBus.state.collectAsState()
    // Live light/dark so the ambient gradient below re-themes when the user flips the setting,
    // without rebuilding the Presentation. AppTheme lives inside the observed scope for that reason.
    val darkMode by artworkBus.darkMode.collectAsState()
    val settingsActive by artworkBus.settingsActive.collectAsState()
    val settingsHelp by artworkBus.settingsHelp.collectAsState()
    val themePreview = settingsActive && settingsHelp.showTheme
    val screenBlank by artworkBus.screenBlank.collectAsState()
    // Turned off: pure black (OLED pixels off). The theme preview still shows while choosing one.
    if (screenBlank && !themePreview) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    val nowPlaying by artworkBus.nowPlaying.collectAsState()
    nowPlaying?.let { game ->
        val darkMode by artworkBus.darkMode.collectAsState()
        val theme by artworkBus.theme.collectAsState()
        AppTheme(darkMode = darkMode, theme = theme) { NowPlayingPanel(game) }
        return
    }
    val theme by artworkBus.theme.collectAsState()
    val showStatusIcons by artworkBus.showStatusIcons.collectAsState()
    val reduceMotion by artworkBus.reduceMotion.collectAsState()

    AppTheme(darkMode = darkMode, theme = theme) {
        Box(Modifier.fillMaxSize()) {
            // Its large gradients are kept as one finished layer, so a frame of the float above
            // doesn't have to paint them again.
            AmbientBackground(Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {}
            FadingArtWash(state.wash)
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_donkey_silhouette),
                        contentDescription = null,
                        tint = BrandBlue,
                        modifier = Modifier.size(26.dp).padding(end = 6.dp),
                    )
                    Text("e", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                        color = BrandBlue, letterSpacing = 2.sp)
                    Text("Or", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground, letterSpacing = 2.sp)
                    Spacer(Modifier.weight(1f))
                    if (showStatusIcons) {
                        DeviceStatusIcons(tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        themePreview -> Box(
                            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Live: picking a theme below re-themes this preview at once.
                            AmbientBackground(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
                            ) {
                                MiniHome(theme, darkMode)
                            }
                        }
                        settingsActive -> SettingsHelpPanel(settingsHelp)
                        state.mode == ArtworkMode.GAME -> GameTopArtwork(
                            media = state.media,
                            title = state.title,
                            type = state.topImageType,
                            darkMode = darkMode,
                            float = !reduceMotion,
                            lastMenuScrollMs = { artworkBus.lastMenuScrollMs },
                            modifier = Modifier.fillMaxSize(),
                        )
                        state.mode == ArtworkMode.SYSTEM_GRID -> SystemPreviewFan(
                            previewArt = state.systemPreviewArt,
                            selectedIndex = state.fanIndex,
                            active = state.fanActive,
                            selectedTitle = state.fanTitle,
                            onSelect = { index, action ->
                                state.focusedPlatformId?.let {
                                    artworkBus.touchFan(FanTouchAction(it, index, action))
                                }
                            },
                            focusedPlatformId = state.focusedPlatformId,
                            modifier = Modifier.fillMaxSize().padding(20.dp),
                            // Gentler than a single picture, and still while a cover is being picked.
                            coversModifier = Modifier
                                .floating(
                                    rememberFloatMotion(
                                        state.focusedPlatformId,
                                        enabled = !reduceMotion && !state.fanActive,
                                        lastMenuScrollMs = { artworkBus.lastMenuScrollMs },
                                    ),
                                    amount = 0.5f,
                                )
                                .scale(TOP_ART_SCALE),
                        )
                        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val help = sectionHelp(state.idleSection)
                            if (help != null) {
                                SettingsHelpPanel(help)
                            } else {
                                BrandPlaceholder()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Resolve each selection independently so absent artwork immediately falls back to its title. */
@Composable
private fun GameTopArtwork(
    media: GameMedia?,
    title: String?,
    type: TopScreenImage,
    darkMode: Boolean,
    float: Boolean,
    lastMenuScrollMs: () -> Long,
    modifier: Modifier = Modifier
) {
    // Right after startup the SD card may not be there yet: look again once it is.
    val cardArrived by produceState(false, media) {
        value = false
        val awaited = withContext(Dispatchers.IO) { media?.localImages()?.firstOrNull(StorageArrival::isAwaited) }
        if (awaited != null) {
            StorageArrival.await(awaited)
            value = true
        }
    }
    val resolved = remember(media, type, cardArrived) { resolveTopArt(media, type) }
    val shown = resolved
    val motion = rememberFloatMotion(shown?.path, float && shown != null, lastMenuScrollMs)

    when {
        shown == null ->
            MarqueeArtwork(null, title, darkMode, motion, float, modifier)
        shown.kind == TopArtKind.LOGO ->
            MarqueeArtwork(shown.path, title, darkMode, motion, float, modifier)
        else ->
            PhotoArtwork(shown.path, motion, float, modifier)
    }
}

/** A screenshot or miximage shown fitted over the ambient gradient. */
@Composable
private fun PhotoArtwork(path: String, motion: FloatMotion, solid: Boolean, modifier: Modifier = Modifier) {
    val data: Any = if (path.startsWith("http")) path else File(path)
    val request = ImageRequest.Builder(LocalContext.current)
        .data(data)
        .crossfade(true)
        .build()
    Box(modifier.padding(16.dp), contentAlignment = Alignment.Center) {
        SolidImage(request, motion, solid, Modifier.fillMaxSize(TOP_ART_SCALE))
    }
}

/** How thick the picture looks, and how many darker copies make up its edge. */
private val SolidDepth = 14.dp
private const val SOLID_LAYERS = 5

/**
 * The picture's own colors at a little under half brightness, for its edge. Nearly transparent
 * pixels are dropped, because the stacked copies would add them up into visible smudges.
 */
private val EdgeColors = ColorFilter.colorMatrix(ColorMatrix().apply {
    setToScale(0.45f, 0.45f, 0.45f, 1.5f)
    this[3, 4] = -127f
})

/** The picture as a floating object: a few darker copies just behind it show as its edge when it turns. */
@Composable
private fun SolidImage(request: ImageRequest, motion: FloatMotion, solid: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.floating(motion)) {
        if (solid) {
            for (layer in SOLID_LAYERS downTo 1) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = EdgeColors,
                    modifier = Modifier.fillMaxSize().behind(motion, SolidDepth * layer / SOLID_LAYERS)
                )
            }
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * The game's marquee (a.k.a. wheel logo) rendered centred over the ambient gradient, or the game
 * title as text when no marquee is on disk. Only a local file is used — never a remote URL — so the
 * top panel never streams over the network (important on low-power/dual-screen).
 */
@Composable
private fun MarqueeArtwork(
    marquee: String?,
    title: String?,
    darkMode: Boolean,
    motion: FloatMotion,
    solid: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        if (marquee != null) {
            // A local file when imported/cached, or a remote URL (small logo PNG) as a fallback.
            val data: Any = if (marquee.startsWith("http")) marquee else File(marquee)
            val request = ImageRequest.Builder(LocalContext.current)
                .data(data)
                .crossfade(true)
                .build()

            // Shadow / glow: a blurred, tinted copy of the same logo behind the crisp one, so the
            // effect follows the logo's shape rather than its box. Light mode gets a soft drop
            // shadow a little below; dark mode gets a subtle glow all around.
            BoxWithConstraints(Modifier.fillMaxSize(TOP_LOGO_SCALE)) {
                val blur = if (darkMode) 26.dp else 14.dp
                val margin = blur * 2
                val shadow = with(LocalDensity.current) {
                    LogoShadow(
                        boxWidth = maxWidth.roundToPx(),
                        boxHeight = maxHeight.roundToPx(),
                        margin = margin.roundToPx(),
                        blur = blur.toPx(),
                        color = (if (darkMode) Color.White else Color.Black).toArgb(),
                        opacity = if (darkMode) 0.30f else 0.45f,
                    )
                }
                AsyncImage(
                    model = request.newBuilder().transformations(shadow).build(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .requiredSize(maxWidth + margin * 2, maxHeight + margin * 2)
                        .floating(motion, amount = 0.6f)
                        .offset(y = if (darkMode) 0.dp else 6.dp)
                )
            }

            SolidImage(request, motion, solid, Modifier.fillMaxSize(TOP_LOGO_SCALE))
        } else if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 3f), 12f)
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The game's marquee (a.k.a. wheel logo): the local file if it's on disk, otherwise the remote URL
 * as a fallback. ES-DE's `downloaded_media/marquees` and ScreenScraper's `wheel` both feed
 * [GameMedia.wheelLogoLocalPath]/[GameMedia.wheelLogoRemoteUrl].
 */
private fun marqueeImage(media: GameMedia?): String? {
    val m = media ?: return null
    val local = m.wheelLogoLocalPath
        ?.takeIf { it.isNotBlank() && File(it).let { f -> f.exists() && f.length() > 0 } }
    return local ?: m.wheelLogoRemoteUrl?.takeIf { it.isNotBlank() }
}

/**
 * What the top panel shows for a home tab without a picture of its own: the tab's icon, drawn and
 * explained the way Settings does it. [TopScreenSection.BRANDING] returns null so the neutral brand
 * placeholder is shown instead.
 */
internal fun sectionHelp(section: TopScreenSection): SettingsHelp? = when (section) {
    TopScreenSection.FAVORITES ->
        SettingsHelp(Icons.Default.Favorite, "Favorites", "The games you love most, all in one place.")
    TopScreenSection.RECENTLY_PLAYED ->
        SettingsHelp(Icons.Default.History, "Recent", "Pick up where you left off.")
    TopScreenSection.APPS ->
        SettingsHelp(Icons.Default.Apps, "Apps", "Everything else on your device, ready to open.")
    TopScreenSection.RETROACHIEVEMENTS ->
        SettingsHelp(Icons.Default.EmojiEvents, "Achievements", "Your points and trophies from RetroAchievements.")
    TopScreenSection.FRIENDS ->
        SettingsHelp(Icons.Default.Group, "Friends", "See what your friends are playing.")
    TopScreenSection.BRANDING -> null
}

@Composable
private fun BrandPlaceholder() {
    Icon(
        imageVector = Icons.Default.SportsEsports,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.25f),
        modifier = Modifier.padding(48.dp)
    )
}
