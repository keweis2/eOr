package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.gamelaunch.frontend.domain.model.InstalledApp
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import com.gamelaunch.frontend.ui.component.AppIcon
import com.gamelaunch.frontend.ui.perf.rememberSelectionScale
import com.gamelaunch.frontend.ui.theme.BounceDurationMs
import com.gamelaunch.frontend.ui.theme.BounceEasing
import com.gamelaunch.frontend.ui.theme.BrandBlue
import com.gamelaunch.frontend.ui.theme.LocalDarkMode
import com.gamelaunch.frontend.ui.theme.SoftCardCorner
import com.gamelaunch.frontend.ui.theme.SoftColors
import com.gamelaunch.frontend.ui.theme.SteelGray
import com.gamelaunch.frontend.ui.theme.TileSub
import com.gamelaunch.frontend.ui.theme.cardSoftColors
import com.gamelaunch.frontend.ui.theme.softCard

@Composable
fun AppsContent(
    apps: List<InstalledApp>,
    isLoading: Boolean,
    focusedIndex: Int,
    columns: Int,
    packageManagerHelper: PackageManagerHelper,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BrandBlue)
        }
        return
    }
    if (apps.isEmpty()) {
        val darkMode = LocalDarkMode.current
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No apps found", color = if (darkMode) SteelGray else TileSub)
        }
        return
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(focusedIndex) {
        if (focusedIndex in apps.indices) gridState.animateScrollToItem(focusedIndex)
    }

    // One color for every card, the same as the system cards.
    val colors = cardSoftColors()
    // Room for a name of two lines on every card, so all cards are the same size.
    val nameStyle = MaterialTheme.typography.labelMedium.let { it.copy(lineHeight = it.fontSize * 1.35f) }
    val cardHeight = with(LocalDensity.current) { nameStyle.lineHeight.toDp() } * 2 + 84.dp

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        itemsIndexed(apps, key = { _, a -> a.packageName }) { index, app ->
            AppCard(
                app = app,
                isFocused = index == focusedIndex,
                colors = colors,
                nameStyle = nameStyle,
                packageManagerHelper = packageManagerHelper,
                onClick = { onAppClick(app.packageName) },
                modifier = Modifier.fillMaxWidth().height(cardHeight)
            )
        }
    }
}

private val AppCardShape = RoundedCornerShape(SoftCardCorner)

@Composable
private fun AppCard(
    app: InstalledApp,
    isFocused: Boolean,
    colors: SoftColors,
    nameStyle: TextStyle,
    packageManagerHelper: PackageManagerHelper,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val scale = rememberSelectionScale(
        active = isFocused,
        activeScale = 1.08f,
        fullSpec = tween(durationMillis = BounceDurationMs, easing = BounceEasing),
        label = "appTileScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .zIndex(if (isFocused) 1f else 0f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .softCard(colors, depth = 4.dp, selected = isFocused)
            .clip(AppCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        AppIcon(
            packageName = app.packageName,
            packageManagerHelper = packageManagerHelper,
            modifier = Modifier.size(52.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = app.label,
            style = nameStyle,
            color = colors.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
