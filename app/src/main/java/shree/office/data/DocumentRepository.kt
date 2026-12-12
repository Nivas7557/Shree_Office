package shree.office.data

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import shree.office.config.AppConfig
import java.io.File
import java.io.FileOutputStream

class DocumentRepository(private val context: Context) {

    fun getAllDocuments(): List<File> =
        context.filesDir.listFiles { f -> f.extension == AppConfig.FILE_EXTENSION }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun createDocument(rawTitle: String): File {
        val safeTitle = rawTitle.trim().ifBlank { "Doc_${System.currentTimeMillis() % 10000}" }
        val file = File(context.filesDir, "$safeTitle.${AppConfig.FILE_EXTENSION}")
        if (!file.exists()) file.writeText("")
        return file
    }

    fun saveContent(file: File, content: String) {
        file.writeText(content)
    }

    fun readContent(file: File): String =
        if (file.exists()) file.readText() else ""

    fun deleteDocument(file: File): Boolean = file.delete()

    fun exportAndSharePdf(title: String, content: String) {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(
            AppConfig.PDF_PAGE_WIDTH,
            AppConfig.PDF_PAGE_HEIGHT,
            1
        ).create()
        val page = pdf.startPage(pageInfo)
        val paint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        var y = AppConfig.PDF_START_Y
        for (line in content.split("\n")) {
            if (y > AppConfig.PDF_MAX_Y) break
            page.canvas.drawText(line, AppConfig.PDF_MARGIN_X, y, paint)
            y += AppConfig.PDF_LINE_STEP
        }
        pdf.finishPage(page)

        val outFile = File(context.cacheDir, "$title.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        shareFile(outFile, "application/pdf")
    }

    fun exportAndShareDoc(title: String, content: String) {
        val htmlDoc = """
            <html><body>
            <h2>$title</h2>
            <p>${content.replace("\n", "<br/>")}</p>
            </body></html>
        """.trimIndent()
        val outFile = File(context.cacheDir, "$title.doc")
        outFile.writeText(htmlDoc)
        shareFile(outFile, "application/msword")
    }

    private fun shareFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, AppConfig.AUTHORITY, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }
}
