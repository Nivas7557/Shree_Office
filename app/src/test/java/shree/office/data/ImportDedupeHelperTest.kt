package shree.office.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import java.io.File

class ImportDedupeHelperTest {

    @Test
    fun stripDuplicateSuffix_removesCommonCopyPatterns() {
        assertEquals("Pensioners list", ImportDedupeHelper.stripDuplicateSuffix("Pensioners list (2)"))
        assertEquals("Pensioners list", ImportDedupeHelper.stripDuplicateSuffix("Pensioners list (2) (3)"))
        assertEquals("Monthly Report", ImportDedupeHelper.stripDuplicateSuffix("Monthly Report_1"))
        assertEquals("Quarterly Notes", ImportDedupeHelper.stripDuplicateSuffix("Quarterly Notes - Copy 2"))
        assertEquals("Budget", ImportDedupeHelper.stripDuplicateSuffix("Budget Copy"))
        assertEquals("Clean Title", ImportDedupeHelper.stripDuplicateSuffix("Clean Title"))
    }

    @Test
    fun sha256Hex_byteArrayAndStreamingFileMatchExactly() {
        val payload = "Bhogapuram Pensioners List - sample payload 12345".toByteArray(Charsets.UTF_8)
        val tmp = File.createTempFile("shree_hash_test_", ".xlsx")
        try {
            tmp.writeBytes(payload)
            val fromBytes = ImportDedupeHelper.sha256Hex(payload)
            val fromFile = ImportDedupeHelper.sha256Hex(tmp)
            assertEquals(64, fromBytes.length)
            assertEquals(fromBytes, fromFile)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun deduplicateRecentEntries_collapsesIdenticalDuplicatesButKeepsDistinctContent() {
        val dupNewest = FileEntry(
            path = "/docs/List (2).xlsx",
            name = "List (2).xlsx",
            title = "List (2)",
            relativeFolder = "Documents",
            isFolder = false,
            type = OfficeFileType.SHEET,
            sizeBytes = 611_000L,
            lastModified = 3000L
        )
        val original = FileEntry(
            path = "/docs/List.xlsx",
            name = "List.xlsx",
            title = "List",
            relativeFolder = "Documents",
            isFolder = false,
            type = OfficeFileType.SHEET,
            sizeBytes = 611_000L,
            lastModified = 2000L
        )
        val sameSizeDifferentHash = FileEntry(
            path = "/docs/List (3).xlsx",
            name = "List (3).xlsx",
            title = "List (3)",
            relativeFolder = "Documents",
            isFolder = false,
            type = OfficeFileType.SHEET,
            sizeBytes = 611_000L,
            lastModified = 1000L
        )
        val hashMap = mapOf(
            dupNewest.path to "aaa111",
            original.path to "aaa111",
            sameSizeDifferentHash.path to "bbb222"
        )

        val result = ImportDedupeHelper.deduplicateRecentEntries(
            sortedEntries = listOf(dupNewest, original, sameSizeDifferentHash),
            hashProvider = { hashMap[it.path] }
        )

        assertEquals(2, result.size)
        assertTrue(result.any { it.path == dupNewest.path })
        assertTrue(result.any { it.path == sameSizeDifferentHash.path })
        assertTrue(result.none { it.path == original.path })
    }
}
