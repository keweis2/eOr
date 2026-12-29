package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.ui.theme.SoftCardCorner
import com.gamelaunch.frontend.ui.theme.softCard
import com.gamelaunch.frontend.ui.theme.cardSoftColors

/** The first Settings page: one big card for each category, all in view at once. */
@Composable
internal fun SettingsCards(
    viewModel: SettingsViewModel,
    /** Null during first setup, when there is nothing to go back to. */
    onBack: (() -> Unit)?,
    onGoToLibrary: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
) {
    SettingsDetailScaffold(
        title = "Settings",
        onBack = onBack,
        scrollable = false,
        help = "Pick a card.",
        // Back from a category lands on its card, also after switching with L1 and R1.
        startAt = viewModel.lastCategory.title,
        actions = {
            if (onBack == null) AccentButton("Library", { viewModel.completeSetup(onGoToLibrary) })
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val columns = if (maxWidth > 560.dp) 4 else 3
            val rows = SettingsCategory.entries.chunked(columns)
            val gap = 12.dp
            val height = ((maxHeight - gap * (rows.size + 1)) / rows.size).coerceIn(84.dp, 170.dp)
            Column(
                Modifier.widthIn(max = 900.dp).verticalScroll(rememberScrollState()).padding(gap),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { category ->
                            CategoryCard(category, Modifier.weight(1f).height(height)) { onOpenCategory(category) }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private val CardShape = RoundedCornerShape(SoftCardCorner)

@Composable
private fun CategoryCard(category: SettingsCategory, modifier: Modifier, onClick: () -> Unit) {
    val setting = FocusedSetting(category.title, category.title, category.summary, null, "Open", icon = category.icon)
    Column(
        modifier
            .softCard(cardSoftColors(), depth = 3.dp, selected = false)
            .settingRow(setting, enabled = true, role = Role.Button, shape = CardShape, focusWidth = 3.dp, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(category.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(38.dp))
        Text(
            category.title,
            fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 2,
        )
    }
}
