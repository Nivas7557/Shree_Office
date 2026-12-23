package shree.office.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.officesuite.WsBottomBarSizePreset
import shree.office.officesuite.WsBottomPanelConfig

class FileManagerAndBarConfigTest {

    @Test
    fun bottomPanelIconScaleAndLabelsScaleCorrectly() {
        val cfg = WsBottomPanelConfig(iconScalePct = 130, showBottomBarLabels = true)
        assertTrue(cfg.showBottomBarLabels)
        val normalIcon = cfg.effectiveIconScale(WsBottomBarSizePreset.NORMAL.scale)
        val tinyIcon = cfg.effectiveIconScale(WsBottomBarSizePreset.TINY.scale)
        assertTrue("Normal preset icon scale should exceed Tiny preset", normalIcon > tinyIcon)
        val clampedHigh = WsBottomPanelConfig(iconScalePct = 999).effectiveIconScale(WsBottomBarSizePreset.LARGER.scale)
        assertEquals(1.55f, clampedHigh, 0.001f)
        val clampedLow = WsBottomPanelConfig(iconScalePct = 10).effectiveIconScale(WsBottomBarSizePreset.TINY.scale)
        assertEquals(0.75f, clampedLow, 0.001f)
    }

    @Test
    fun folderDepthIncreasesGoingDeeperForPushPopSlideDirection() {
        val hub = FmLocation.StorageHub
        val wsRoot = FmLocation.Workspace("")
        val wsSub = FmLocation.Workspace("Projects/2026")
        val sysRoot = FmLocation.SystemDir("Pictures", "/storage/emulated/0/Pictures", "/storage/emulated/0/Pictures")
        val sysSub = sysRoot.copy(currentPath = "/storage/emulated/0/Pictures/Screenshots")

        assertTrue(wsRoot.depth > hub.depth)
        assertTrue(wsSub.depth > wsRoot.depth)
        assertTrue(sysSub.depth > sysRoot.depth)
        assertEquals(1, wsRoot.depth)
        assertEquals(3, wsSub.depth)
        assertEquals(2, sysSub.depth)
    }

    @Test
    fun filterAndSortFmEntriesKeepsFoldersFirstAndAppliesTypeFilter() {
        val items = listOf(
            FileEntry(path = "/a.docx", name = "a.docx", title = "Budget", relativeFolder = "", isFolder = false, type = OfficeFileType.DOC, sizeBytes = 1000, lastModified = 200),
            FileEntry(path = "/b.xlsx", name = "b.xlsx", title = "Alpha", relativeFolder = "", isFolder = false, type = OfficeFileType.SHEET, sizeBytes = 5000, lastModified = 100),
            FileEntry(path = "/folder", name = "Reports", title = "Reports", relativeFolder = "", isFolder = true, lastModified = 50)
        )

        val onlyDocs = filterAndSortFmEntries(items, FmTypeFilter.DOC, FmSortMode.NAME)
        assertEquals(listOf("Reports", "Budget"), onlyDocs.map { it.title })

        val bySize = filterAndSortFmEntries(items, FmTypeFilter.ALL, FmSortMode.SIZE)
        assertEquals(listOf("Reports", "Alpha", "Budget"), bySize.map { it.title })
    }

    @Test
    fun formatFmBytesProducesReadableUnits() {
        assertEquals("0 B", formatFmBytes(0))
        assertEquals("512 B", formatFmBytes(512))
        assertEquals("2 KB", formatFmBytes(2048))
        assertEquals("1.5 MB", formatFmBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.0 GB", formatFmBytes(2L * 1024 * 1024 * 1024))
    }
}
