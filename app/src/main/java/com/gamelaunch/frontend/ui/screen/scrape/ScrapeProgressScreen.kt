package com.gamelaunch.frontend.ui.screen.scrape

import com.gamelaunch.frontend.ui.component.TopBarBackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.data.scrape.ScrapePhase
import com.gamelaunch.frontend.domain.usecase.ScrapeResult
import com.gamelaunch.frontend.ui.theme.ThemedScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapeProgressScreen(
    onBack: () -> Unit,
    viewModel: ScrapeViewModel = hiltViewModel()
) {
    val scrape = viewModel.scrape
    if (scrape == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val state      by scrape.state.collectAsStateWithLifecycle()
    val hasSsCreds by viewModel.hasSsCredentials.collectAsStateWithLifecycle()
    val replacing = scrape.request.replace
    LifecycleResumeEffect(viewModel) {
        viewModel.setWatching(true)
        onPauseOrDispose { viewModel.setWatching(false) }
    }

    ThemedScreen {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (replacing) "Replacing Artwork" else "Scraping Game Data") },
                navigationIcon = { TopBarBackButton(onBack) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // ScreenScraper status banner
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Icon(
                    if (hasSsCreds) Icons.Default.Star else Icons.Default.HourglassEmpty,
                    contentDescription = null,
                    tint = if (hasSsCreds) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (hasSsCreds)
                        "ScreenScraper active — full art, metadata & video"
                    else
                        "No ScreenScraper account — using libretro + LaunchBox fallbacks (add credentials in Settings for best results)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasSsCreds) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (hasSsCreds) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            val batch = state.batch
            if (state.phase == ScrapePhase.QUEUED) {
                Text("Up next", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Note("eOr is still getting other artwork. This starts by itself when that's done.")
                RunningButtons(onBack, viewModel::cancel)
            }
            // Preparing phase: before the first batch tick we check the ES-DE library and work out
            // which games actually need scraping. On a big library that takes a moment, so show a
            // clear loading state instead of an empty screen that looks broken.
            if (batch == null && state.phase == ScrapePhase.RUNNING) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "One moment please…",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (replacing) "Getting the list of games in this system."
                            else "Checking your library for artwork it already has and working out what still needs scraping.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (batch != null) {
                val progress = if (batch.total > 0) batch.completed.toFloat() / batch.total else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${batch.completed} / ${batch.total}", style = MaterialTheme.typography.bodySmall)
                    Text("✓ ${batch.succeeded}  ? ${batch.notFound}  ✗ ${batch.errors}", style = MaterialTheme.typography.bodySmall)
                }
                if (batch.currentGameTitle.isNotEmpty() && !state.phase.isOver) {
                    Spacer(Modifier.height(4.dp))
                    Text("Scraping: ${batch.currentGameTitle}", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(8.dp))
                if (!state.phase.isOver) {
                    Note(
                        if (state.phase == ScrapePhase.OFFLINE) "Waiting for the internet. eOr goes on when you're back online."
                        else "You can leave this page or start a game. eOr keeps going."
                    )
                    RunningButtons(onBack, viewModel::cancel)
                } else if (batch.storageFull) {
                    Text(
                        "Storage full",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Your device is out of space, so scraping was stopped. Free up some storage and try again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                } else if (state.phase == ScrapePhase.DONE) {
                    Text("Scraping complete!", style = MaterialTheme.typography.titleMedium)
                    if (replacing && batch.succeeded < batch.total) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Games with nothing new kept the artwork they had.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                }

            }
            if (state.phase == ScrapePhase.OFFLINE && batch == null) {
                Note("Waiting for the internet. eOr goes on when you're back online.")
                RunningButtons(onBack, viewModel::cancel)
            }
            if (state.phase == ScrapePhase.STOPPED || state.phase == ScrapePhase.FAILED) {
                val stopped = state.phase == ScrapePhase.STOPPED
                Text(if (stopped) "Stopped" else "Something went wrong", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Note("The artwork that already arrived is kept.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
            if (batch != null) {
                Spacer(Modifier.height(16.dp))

                LazyColumn {
                    items(batch.results) { result ->
                        val (icon, label) = when (result) {
                            is ScrapeResult.Success -> Icons.Default.Check to "Scraped: ${result.title}"
                            is ScrapeResult.NotFound -> Icons.Default.Close to "Not found: ${result.romName}"
                            is ScrapeResult.RateLimited -> Icons.Default.HourglassEmpty to "Rate limited, retrying…"
                            is ScrapeResult.Error -> Icons.Default.Close to "Error: ${result.cause.message}"
                        }
                        ListItem(
                            headlineContent = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            leadingContent = { Icon(icon, contentDescription = null) }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun RunningButtons(onLeave: () -> Unit, onCancel: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
        Button(onClick = onLeave, modifier = Modifier.weight(1f)) { Text("Keep going in background") }
    }
}
