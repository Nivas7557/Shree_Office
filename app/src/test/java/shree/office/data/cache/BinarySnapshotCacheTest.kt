package shree.office.data.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import shree.office.model.DocBlock
import shree.office.model.DocDocument
import shree.office.model.SheetCell
import shree.office.model.SheetWorkbook
import shree.office.model.Worksheet
import java.io.File

class BinarySnapshotCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun roundTripDocAndSheetViaMemoryMappedSnapshot() {
        val cacheDir = tempFolder.newFolder("cache")
        val cache = BinarySnapshotCache(cacheDir)

        val docxFile = tempFolder.newFile("sample.docx").apply {
            writeBytes("PK-dummy-docx-content".toByteArray())
        }
        val doc = DocDocument(
            blocks = listOf(
                DocBlock(text = "Header paragraph"),
                DocBlock(text = "Body content with తెలుగు text")
            )
        )
        assertTrue(cache.putDoc(docxFile, doc))
        val loadedDoc = cache.getFreshDoc(docxFile)
        assertNotNull(loadedDoc)
        assertEquals(doc.blocks.map { it.text }, loadedDoc!!.blocks.map { it.text })

        val xlsxFile = tempFolder.newFile("sample.xlsx").apply {
            writeBytes("PK-dummy-xlsx-content".toByteArray())
        }
        val wb = SheetWorkbook(
            sheets = listOf(
                Worksheet(
                    id = "s1",
                    name = "Budget",
                    cells = mapOf(
                        "A1" to SheetCell(rawValue = "100"),
                        "A2" to SheetCell(rawValue = "=A1*2")
                    )
                )
            )
        )
        assertTrue(cache.putSheet(xlsxFile, wb))
        val loadedWb = cache.getFreshSheet(xlsxFile)
        assertNotNull(loadedWb)
        assertEquals("Budget", loadedWb!!.sheets.first().name)
        assertEquals("=A1*2", loadedWb.sheets.first().cells["A2"]?.rawValue)
    }

    @Test
    fun invalidatesSnapshotWhenSourceLengthOrLastModifiedChanges() {
        val cacheDir = tempFolder.newFolder("cache_stale")
        val cache = BinarySnapshotCache(cacheDir)
        val docxFile = tempFolder.newFile("changing.docx").apply {
            writeBytes("initial-bytes".toByteArray())
            setLastModified(1_700_000_000_000L)
        }
        val doc = DocDocument(blocks = listOf(DocBlock(text = "v1")))
        assertTrue(cache.putDoc(docxFile, doc))
        assertNotNull(cache.getFreshDoc(docxFile))

        // Timestamp change invalidates mmap snapshot
        docxFile.setLastModified(1_700_000_060_000L)
        assertNull(cache.getFreshDoc(docxFile))

        // Re-cache, then mutate length to verify length check too
        assertTrue(cache.putDoc(docxFile, doc))
        assertNotNull(cache.getFreshDoc(docxFile))
        docxFile.writeBytes("initial-bytes-modified-longer".toByteArray())
        assertNull(cache.getFreshDoc(docxFile))
    }

    @Test
    fun returnsNullOnCorruptMagicHeaderAndClearAllRemovesFiles() {
        val cacheDir = tempFolder.newFolder("cache_corrupt")
        val cache = BinarySnapshotCache(cacheDir)
        val docxFile = tempFolder.newFile("corrupt.docx").apply {
            writeBytes("abc".toByteArray())
        }
        assertTrue(cache.putDoc(docxFile, DocDocument(blocks = listOf(DocBlock(text = "ok")))))
        val snapFile: File = cache.snapshotFileFor(docxFile, BinarySnapshotCache.KIND_DOC)
        assertTrue(snapFile.exists())

        // Corrupt magic header
        snapFile.writeBytes("NOPE_corrupted_snapshot_bytes_0123456789".toByteArray())
        assertNull(cache.getFreshDoc(docxFile))

        val deleted = cache.clearAll()
        assertTrue(deleted >= 1)
        assertTrue(!snapFile.exists())
    }
}
