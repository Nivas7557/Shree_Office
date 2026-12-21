package shree.office.engine

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLoggerTest {

    @After
    fun tearDown() {
        CrashLogger.clearAll()
    }

    @Test
    fun recordsNestedRootCauseBreadcrumbAndSourceFrame() {
        CrashLogger.clearAll()
        CrashLogger.setBreadcrumb("Editor: Budget (XL)")

        val inner = IllegalArgumentException("Invalid column width -5")
        val outer = IllegalStateException("Sheet layout failed", inner)

        CrashLogger.recordThrowable(outer, isFatal = true, tag = "UnitCheck")

        val entries = CrashLogger.logs.value
        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals("java.lang.IllegalArgumentException", entry.rootCauseClass)
        assertEquals("Invalid column width -5", entry.rootCauseMessage)
        assertTrue(entry.breadcrumb.contains("Editor: Budget (XL)"))
        assertTrue(entry.appLocation.contains("CrashLoggerTest.kt"))
        assertTrue(CrashLogger.formatForSharing(entry).contains("Root Cause"))

        CrashLogger.clearAll()
        assertTrue(CrashLogger.logs.value.isEmpty())
    }
}
