package com.gamelaunch.frontend.data.scrape

import android.content.Context
import com.gamelaunch.frontend.domain.usecase.ScrapeOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** What to get artwork for: one system or, without a [platformId], the whole library. */
data class ArtworkScrapeRequest(val platformId: String? = null, val replace: Boolean = false)

/**
 * Notes on disk about the scrapes that aren't finished, so they can go on where they stopped if
 * Android closes eOr. Losing a note only means some games are looked up twice, so failures to read
 * or write are ignored.
 */
@Singleton
class ScrapeJournal internal constructor(private val dir: File) {
    @Inject constructor(@ApplicationContext context: Context) : this(File(context.noBackupFilesDir, "artwork_scrape"))

    private val queueFile get() = File(dir, "queue")
    private val doneFile get() = File(dir, "done")

    /** Unfinished scrapes, the running one first. */
    fun requests(): List<ArtworkScrapeRequest> = lines(queueFile).mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 2) null else ArtworkScrapeRequest(parts[0].ifEmpty { null }, parts[1] == "replace")
    }

    fun saveRequests(requests: List<ArtworkScrapeRequest>) {
        runCatching {
            if (requests.isEmpty()) {
                queueFile.delete()
            } else {
                dir.mkdirs()
                queueFile.writeText(requests.joinToString("\n") { "${it.platformId.orEmpty()}\t${if (it.replace) "replace" else "missing"}" })
            }
        }
    }

    /** The games the running scrape is done with. */
    fun finishedGames(): Map<Long, ScrapeOutcome> = lines(doneFile).mapNotNull { line ->
        val id = line.substringBefore('\t').toLongOrNull()
        val outcome = ScrapeOutcome.entries.find { it.name == line.substringAfter('\t', "") }
        if (id == null || outcome == null) null else id to outcome
    }.toMap()

    fun addFinishedGame(gameId: Long, outcome: ScrapeOutcome) {
        runCatching {
            dir.mkdirs()
            doneFile.appendText("$gameId\t${outcome.name}\n")
        }
    }

    fun clearFinishedGames() {
        runCatching { doneFile.delete() }
    }

    private fun lines(file: File): List<String> =
        runCatching { if (file.exists()) file.readLines().filter { it.isNotEmpty() } else emptyList() }.getOrDefault(emptyList())
}
