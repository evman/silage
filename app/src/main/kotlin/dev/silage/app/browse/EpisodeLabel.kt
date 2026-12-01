package dev.silage.app.browse

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import org.siloserver.silo.model.catalog.EpisodeListItem

/** Silo sends a calendar date without a timezone. Missing or unknown labels use the episode code. */
internal fun airDateEpisodeLabel(mode: String?, airDate: String?): String? {
    if (mode != "air_date" || airDate == null) return null
    return try {
        LocalDate.parse(airDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    } catch (_: DateTimeParseException) {
        null
    }
}

internal fun episodeLabel(season: Int?, episode: Int?, mode: String?, airDate: String?): String? =
    airDateEpisodeLabel(mode, airDate) ?: listOfNotNull(season?.let { "S$it" }, episode?.let { "E$it" }).joinToString(" ").ifBlank { null }

internal fun EpisodeListItem.displayLabel(): String = airDateEpisodeLabel(episodeLabels, airDate) ?: "S$seasonNumber E$episodeNumber"
