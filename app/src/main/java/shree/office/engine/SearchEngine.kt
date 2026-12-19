package shree.office.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import shree.office.model.*

// Search configuration shared by Global File Search and In-Editor Find & Replace
data class SearchOptions(
    val query: String = "",
    val useRegex: Boolean = false,
    val matchCase: Boolean = false,
    val wholeWord: Boolean = false
)

// Represents a single live match across all local files (Word, Excel, PowerPoint)
data class GlobalSearchHit(
    val id: String,
    val entry: FileEntry,
    val locationLabel: String,
    val snippet: String,
    val matchCount: Int,
    val targetSheetIndex: Int? = null,
    val targetSlideIndex: Int? = null
)

// Compiled search pattern result (never throws on incomplete user regex input like "[abc")
sealed class CompiledPattern {
    data object Empty : CompiledPattern()
    data class Valid(val regex: Regex) : CompiledPattern()
    data class Invalid(val message: String) : CompiledPattern()
}

// Lightning-fast Regex & literal search, replace, snippet extraction, and instant AnnotatedString highlighting engine
object SearchEngine {

    fun compile(options: SearchOptions): CompiledPattern {
        val q = options.query
        if (q.isEmpty()) return CompiledPattern.Empty
        val core = if (options.useRegex) q else Regex.escape(q)
        val pattern = if (options.wholeWord) "\\b(?:$core)\\b" else core
        val flags = if (options.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return try {
            CompiledPattern.Valid(Regex(pattern, flags))
        } catch (e: Exception) {
            CompiledPattern.Invalid(e.message?.substringBefore('\n')?.take(48) ?: "Invalid regex")
        }
    }

    // Returns all non-empty match spans within text
    fun findRanges(text: String, compiled: CompiledPattern): List<IntRange> {
        if (text.isEmpty() || compiled !is CompiledPattern.Valid) return emptyList()
        return compiled.regex.findAll(text)
            .map { it.range }
            .filter { !it.isEmpty() }
            .toList()
    }

    fun countMatches(text: String, compiled: CompiledPattern): Int = findRanges(text, compiled).size

    // Replaces all occurrences safely (handles regex capture groups $1 when useRegex=true, literal otherwise)
    fun replaceAll(text: String, replacement: String, options: SearchOptions): Pair<String, Int> {
        val compiled = compile(options)
        if (compiled !is CompiledPattern.Valid || text.isEmpty()) return text to 0
        val count = countMatches(text, compiled)
        if (count == 0) return text to 0
        val replaced = try {
            if (options.useRegex) {
                compiled.regex.replace(text, replacement)
            } else {
                compiled.regex.replace(text) { replacement }
            }
        } catch (_: Exception) {
            compiled.regex.replace(text) { replacement }
        }
        return replaced to count
    }

    // Replaces only the single match at matchIndex (0-based) within text
    fun replaceSingle(text: String, matchIndex: Int, replacement: String, options: SearchOptions): String {
        val compiled = compile(options)
        if (compiled !is CompiledPattern.Valid || text.isEmpty()) return text
        val matches = compiled.regex.findAll(text).filter { !it.range.isEmpty() }.toList()
        val target = matches.getOrNull(matchIndex) ?: return text
        val sub = try {
            if (options.useRegex) compiled.regex.replace(target.value, replacement) else replacement
        } catch (_: Exception) {
            replacement
        }
        return text.substring(0, target.range.first) + sub + text.substring(target.range.last + 1)
    }

    // Builds an AnnotatedString with instant glowing highlight spans around every match
    fun buildHighlightedString(
        text: String,
        compiled: CompiledPattern,
        highlightBg: Color,
        highlightInk: Color,
        activeRange: IntRange? = null,
        activeBg: Color = highlightBg
    ): AnnotatedString {
        val ranges = findRanges(text, compiled)
        if (ranges.isEmpty()) return AnnotatedString(text)
        return buildAnnotatedString {
            append(text)
            ranges.forEach { range ->
                val isActive = activeRange != null && range == activeRange
                addStyle(
                    style = SpanStyle(
                        background = if (isActive) activeBg else highlightBg,
                        color = highlightInk,
                        fontWeight = FontWeight.Bold
                    ),
                    start = range.first.coerceIn(0, text.length),
                    end = (range.last + 1).coerceIn(0, text.length)
                )
            }
        }
    }

    // Extracts a compact readable context snippet around the first match in text
    fun extractSnippet(text: String, matchRange: IntRange, radius: Int = 34): String {
        val clean = text.replace('\n', ' ').replace('\r', ' ')
        val start = (matchRange.first - radius).coerceAtLeast(0)
        val end = (matchRange.last + 1 + radius).coerceAtMost(clean.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(start, end).trim() + suffix
    }

    // Scans a Word DocDocument and returns up to maxHits matched locations
    fun searchDocument(entry: FileEntry, doc: DocDocument, compiled: CompiledPattern, maxHits: Int = 4): List<GlobalSearchHit> {
        if (compiled !is CompiledPattern.Valid) return emptyList()
        val hits = mutableListOf<GlobalSearchHit>()
        doc.blocks.forEachIndexed { idx, block ->
            if (hits.size >= maxHits) return hits
            if (block.type == DocBlockType.TABLE) {
                block.tableRows.forEachIndexed { r, row ->
                    row.forEachIndexed { c, cell ->
                        if (hits.size >= maxHits) return hits
                        val ranges = findRanges(cell, compiled)
                        if (ranges.isNotEmpty()) {
                            hits.add(
                                GlobalSearchHit(
                                    id = "${entry.path}_tbl_${idx}_${r}_$c",
                                    entry = entry,
                                    locationLabel = "Table R${r + 1}C${c + 1}",
                                    snippet = extractSnippet(cell, ranges.first()),
                                    matchCount = ranges.size
                                )
                            )
                        }
                    }
                }
            } else {
                val ranges = findRanges(block.text, compiled)
                if (ranges.isNotEmpty()) {
                    hits.add(
                        GlobalSearchHit(
                            id = "${entry.path}_blk_$idx",
                            entry = entry,
                            locationLabel = "${block.type.label} #${idx + 1}",
                            snippet = extractSnippet(block.text, ranges.first()),
                            matchCount = ranges.size
                        )
                    )
                }
            }
        }
        return hits
    }

    // Scans all worksheets in an Excel SheetWorkbook (matching both raw formulas and cell values)
    fun searchWorkbook(entry: FileEntry, wb: SheetWorkbook, compiled: CompiledPattern, maxHits: Int = 5): List<GlobalSearchHit> {
        if (compiled !is CompiledPattern.Valid) return emptyList()
        val hits = mutableListOf<GlobalSearchHit>()
        wb.sheets.forEachIndexed { sIdx, sheet ->
            if (hits.size >= maxHits) return hits
            sheet.cells.forEach { (cellKey, cell) ->
                if (hits.size >= maxHits) return hits
                val rawRanges = findRanges(cell.rawValue, compiled)
                if (rawRanges.isNotEmpty()) {
                    hits.add(
                        GlobalSearchHit(
                            id = "${entry.path}_sh_${sIdx}_$cellKey",
                            entry = entry,
                            locationLabel = "${sheet.name}!$cellKey",
                            snippet = extractSnippet(cell.rawValue, rawRanges.first()),
                            matchCount = rawRanges.size,
                            targetSheetIndex = sIdx
                        )
                    )
                }
            }
        }
        return hits
    }

    // Scans all slides and speaker notes in a PowerPoint SlideDeck
    fun searchSlideDeck(entry: FileEntry, deck: SlideDeck, compiled: CompiledPattern, maxHits: Int = 4): List<GlobalSearchHit> {
        if (compiled !is CompiledPattern.Valid) return emptyList()
        val hits = mutableListOf<GlobalSearchHit>()
        deck.slides.forEachIndexed { sIdx, slide ->
            if (hits.size >= maxHits) return hits
            slide.elements.forEachIndexed { eIdx, el ->
                if (hits.size >= maxHits) return hits
                val ranges = findRanges(el.text, compiled)
                if (ranges.isNotEmpty()) {
                    hits.add(
                        GlobalSearchHit(
                            id = "${entry.path}_sl_${sIdx}_$eIdx",
                            entry = entry,
                            locationLabel = "Slide ${sIdx + 1}",
                            snippet = extractSnippet(el.text, ranges.first()),
                            matchCount = ranges.size,
                            targetSlideIndex = sIdx
                        )
                    )
                }
            }
            if (hits.size < maxHits && slide.speakerNotes.isNotBlank()) {
                val noteRanges = findRanges(slide.speakerNotes, compiled)
                if (noteRanges.isNotEmpty()) {
                    hits.add(
                        GlobalSearchHit(
                            id = "${entry.path}_slnote_$sIdx",
                            entry = entry,
                            locationLabel = "Slide ${sIdx + 1} Notes",
                            snippet = extractSnippet(slide.speakerNotes, noteRanges.first()),
                            matchCount = noteRanges.size,
                            targetSlideIndex = sIdx
                        )
                    )
                }
            }
        }
        return hits
    }
}
