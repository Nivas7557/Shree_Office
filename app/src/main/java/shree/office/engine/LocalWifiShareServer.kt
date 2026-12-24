package shree.office.engine

import android.content.Context
import shree.office.data.OfficeRepository
import shree.office.model.FileEntry
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

// Zero-Internet Local Wi-Fi / Hotspot P2P File Share Server.
// Hosts a lightweight HTTP/1.1 portal on the device's local IP allowing any laptop or phone
// on the same Wi-Fi/Hotspot to download Shree Office files or upload files directly back to the workspace.
class LocalWifiShareServer(
    private val context: Context,
    private val repository: OfficeRepository,
    private val onFilesChanged: () -> Unit = {}
) {
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var activeUrl: String = ""
        private set
    @Volatile
    var activePort: Int = 8080
        private set
    val isRunning: Boolean get() = running.get()

    fun start(preferredPort: Int = 8080): Result<String> {
        if (running.get() && activeUrl.isNotEmpty()) return Result.success(activeUrl)
        return try {
            // Recreate executor on each start so stop() -> start() cleanly restarts the pool
            executor?.shutdownNow()
            val pool = Executors.newCachedThreadPool { runnable ->
                Thread(runnable, "shree-wifi-share").apply { isDaemon = true }
            }
            executor = pool

            val socket = bindAvailablePort(preferredPort)
            serverSocket = socket
            activePort = socket.localPort
            val ip = detectLocalWifiIp() ?: "127.0.0.1"
            activeUrl = "http://$ip:$activePort"
            running.set(true)

            pool.execute {
                while (running.get()) {
                    try {
                        val client = socket.accept()
                        pool.execute { handleClient(client) }
                    } catch (_: Exception) {
                        if (!running.get()) break
                    }
                }
            }
            Result.success(activeUrl)
        } catch (e: Exception) {
            stop()
            Result.failure(e)
        }
    }

    fun stop() {
        running.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        try { executor?.shutdownNow() } catch (_: Exception) {}
        executor = null
        activeUrl = ""
    }

    private fun bindAvailablePort(preferred: Int): ServerSocket {
        for (p in preferred..(preferred + 12)) {
            try { return ServerSocket(p) } catch (_: Exception) {}
        }
        return ServerSocket(0)
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 10_000
            val input = BufferedInputStream(client.getInputStream())
            val output = BufferedOutputStream(client.getOutputStream())

            val headerBytes = readUntilDoubleCrlf(input) ?: return
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull()?.split(" ") ?: return
            if (requestLine.size < 2) return
            val method = requestLine[0].uppercase()
            val rawPath = requestLine[1]
            val path = rawPath.substringBefore("?")
            val query = if ("?" in rawPath) rawPath.substringAfter("?") else ""
            val headers = lines.drop(1).mapNotNull { l ->
                val idx = l.indexOf(':')
                if (idx > 0) l.substring(0, idx).trim().lowercase() to l.substring(idx + 1).trim() else null
            }.toMap()

            when {
                method == "GET" && path == "/" -> {
                    val html = buildPortalHtml(repository.listAllRecentFiles())
                    sendResponse(output, 200, "OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
                }
                method == "GET" && path == "/download" -> {
                    val params = parseQueryParams(query)
                    val targetPath = params["file"].orEmpty()
                    val file = resolveSafeWorkspaceFile(targetPath)
                    if (file != null && file.exists() && file.isFile) {
                        val asciiSafe = file.name.replace(Regex("[^A-Za-z0-9._\\- ]"), "_").ifBlank { "document.bin" }
                        val utf8Encoded = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")
                        val mimeType = when (file.extension.lowercase()) {
                            "pdf" -> "application/pdf"
                            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                            "csv" -> "text/csv; charset=utf-8"
                            "txt" -> "text/plain; charset=utf-8"
                            else -> "application/octet-stream"
                        }
                        val extraHeaders = mapOf(
                            "Content-Disposition" to "attachment; filename=\"$asciiSafe\"; filename*=UTF-8''$utf8Encoded"
                        )
                        sendFileResponse(output, mimeType, file, extraHeaders)
                    } else {
                        sendResponse(output, 404, "Not Found", "text/plain", "File not found".toByteArray())
                    }
                }
                method == "POST" && path == "/upload" -> {
                    val maxUploadBytes = 25_000_000L
                    val transferEncoding = headers["transfer-encoding"].orEmpty().lowercase()
                    val actualBody = if (transferEncoding.contains("chunked")) {
                        // Decode HTTP/1.1 chunked upload body with strict 25 MB ceiling.
                        readChunkedBody(input, maxUploadBytes) ?: run {
                            sendResponse(output, 413, "Payload Too Large", "text/plain", "File exceeds 25 MB limit".toByteArray())
                            return
                        }
                    } else {
                        val rawLen = headers["content-length"]?.toLongOrNull()
                        if (rawLen != null && rawLen > maxUploadBytes) {
                            sendResponse(output, 413, "Payload Too Large", "text/plain", "File exceeds 25 MB limit".toByteArray())
                            return
                        }
                        val contentLen = (rawLen ?: 0L).coerceIn(0L, maxUploadBytes).toInt()
                        val body = ByteArray(contentLen)
                        var read = 0
                        while (read < contentLen) {
                            val n = input.read(body, read, contentLen - read)
                            if (n <= 0) break
                            read += n
                        }
                        if (read == contentLen) body else body.copyOf(read)
                    }
                    val contentType = headers["content-type"].orEmpty()
                    val savedName = saveMultipartUpload(contentType, actualBody)
                    if (savedName != null) {
                        onFilesChanged()
                        val redirect = "<html><head><meta http-equiv='refresh' content='1;url=/'/></head><body style='background:#0F172A;color:#10B981;font-family:sans-serif;padding:40px;text-align:center'><h2>Uploaded: ${escapeHtml(savedName)}</h2><p>Returning to Shree Office...</p></body></html>"
                        sendResponse(output, 200, "OK", "text/html; charset=utf-8", redirect.toByteArray(Charsets.UTF_8))
                    } else {
                        sendResponse(output, 400, "Bad Request", "text/plain", "Upload failed".toByteArray())
                    }
                }
                else -> sendResponse(output, 404, "Not Found", "text/plain", "Not Found".toByteArray())
            }
        }
    }

    // Decodes an HTTP/1.1 Transfer-Encoding: chunked stream while enforcing maxBytes to prevent OOM.
    private fun readChunkedBody(input: BufferedInputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val sizeLine = readAsciiLine(input) ?: break
            val hexSize = sizeLine.substringBefore(';').trim()
            val chunkSize = hexSize.toIntOrNull(16) ?: return null
            if (chunkSize == 0) break
            if (out.size().toLong() + chunkSize > maxBytes) return null
            var remaining = chunkSize
            while (remaining > 0) {
                val toRead = minOf(remaining, buf.size)
                val n = input.read(buf, 0, toRead)
                if (n <= 0) return null
                out.write(buf, 0, n)
                remaining -= n
            }
            // Consume trailing CRLF after each chunk payload.
            readAsciiLine(input)
        }
        return out.toByteArray()
    }

    // Reads a single CRLF-terminated ASCII header line with a bounded buffer.
    private fun readAsciiLine(input: BufferedInputStream): String? {
        val line = ByteArrayOutputStream()
        while (line.size() < 4096) {
            val b = input.read()
            if (b < 0) return if (line.size() == 0) null else String(line.toByteArray(), Charsets.ISO_8859_1)
            if (b == '\n'.code) break
            if (b != '\r'.code) line.write(b)
        }
        return String(line.toByteArray(), Charsets.ISO_8859_1)
    }

    // Searches for a byte needle inside haystack starting from startIndex without cloning the full body as a String.
    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, startIndex: Int = 0): Int {
        if (needle.isEmpty() || startIndex < 0 || haystack.size < needle.size) return -1
        val limit = haystack.size - needle.size
        outer@ for (i in startIndex..limit) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    // Strictly validates requested path stays inside ShreeWorkspace root using separator-safe canonical prefix check.
    private fun resolveSafeWorkspaceFile(requestedPath: String): File? {
        if (requestedPath.isBlank()) return null
        val root = File(context.filesDir, "ShreeWorkspace").canonicalFile
        val candidate = File(requestedPath).canonicalFile
        val isChild = candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)
        return if (isChild) candidate else null
    }

    // Parses multipart/form-data upload payload directly from bytes to avoid doubling peak heap usage.
    private fun saveMultipartUpload(contentType: String, body: ByteArray): String? {
        val boundaryMatch = Regex("""boundary=(?:"([^"]+)"|([^;\s]+))""", RegexOption.IGNORE_CASE).find(contentType) ?: return null
        val boundaryToken = boundaryMatch.groupValues[1].ifBlank { boundaryMatch.groupValues[2] }.trim()
        if (boundaryToken.isBlank()) return null
        val headerSampleEnd = minOf(body.size, 8192)
        val headerStr = String(body, 0, headerSampleEnd, Charsets.ISO_8859_1)
        val partStart = headerStr.indexOf("filename=\"")
        if (partStart < 0) return null
        val fnStart = partStart + 10
        val fnEnd = headerStr.indexOf('"', fnStart)
        if (fnEnd < 0) return null
        val decodedFileName = String(headerStr.substring(fnStart, fnEnd).toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8)
        val rawFileName = File(decodedFileName).name
            .replace(Regex("""[^\p{L}\p{N}._\- ]"""), "_")
            .trim()
            .take(80)
            .ifBlank { "uploaded_${System.currentTimeMillis()}.bin" }

        val headerEnd = indexOfBytes(body, "\r\n\r\n".toByteArray(Charsets.ISO_8859_1), fnEnd)
        if (headerEnd < 0) return null
        val bytesStart = headerEnd + 4
        val boundaryBytes = "\r\n--$boundaryToken".toByteArray(Charsets.ISO_8859_1)
        val nextBoundary = indexOfBytes(body, boundaryBytes, bytesStart)
        val bytesEnd = if (nextBoundary > bytesStart) nextBoundary else body.size
        if (bytesEnd <= bytesStart) return null

        val inbox = File(context.filesDir, "ShreeWorkspace/SharedInbox").apply { mkdirs() }
        // Prevent overwriting an existing file on duplicate upload names.
        var outFile = File(inbox, rawFileName)
        if (outFile.exists()) {
            val base = outFile.nameWithoutExtension
            val ext = outFile.extension
            var suffix = 1
            while (outFile.exists()) {
                val indexedName = if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix"
                outFile = File(inbox, indexedName)
                suffix++
            }
        }
        outFile.outputStream().buffered().use { out ->
            out.write(body, bytesStart, bytesEnd - bytesStart)
        }
        return outFile.name
    }

    private fun readUntilDoubleCrlf(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var matched = 0
        while (out.size() < 16384) {
            val b = input.read()
            if (b < 0) return null
            out.write(b)
            matched = when {
                (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) return out.toByteArray()
        }
        return null
    }

    private fun parseQueryParams(query: String): Map<String, String> =
        query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            } else null
        }.toMap()

    private fun sendResponse(
        output: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 $code $reason\r\n")
        sb.append("Content-Type: $contentType\r\n")
        sb.append("Content-Length: ${body.size}\r\n")
        sb.append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) -> sb.append("$k: $v\r\n") }
        sb.append("\r\n")
        output.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        output.write(body)
        output.flush()
    }

    private fun sendFileResponse(
        output: BufferedOutputStream,
        contentType: String,
        file: File,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 200 OK\r\n")
        sb.append("Content-Type: $contentType\r\n")
        sb.append("Content-Length: ${file.length()}\r\n")
        sb.append("Connection: close\r\n")
        extraHeaders.forEach { (k, v) -> sb.append("$k: $v\r\n") }
        sb.append("\r\n")
        output.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        file.inputStream().buffered().use { it.copyTo(output) }
        output.flush()
    }

    private fun buildPortalHtml(files: List<FileEntry>): String {
        val rows = if (files.isEmpty()) {
            "<p style='color:#94A3B8;text-align:center'>No documents yet in workspace.</p>"
        } else {
            files.joinToString("\n") { f ->
                val encoded = URLEncoder.encode(f.path, "UTF-8")
                val sizeKb = (f.sizeBytes / 1024L).coerceAtLeast(1L)
                val badgeColor = when (f.type?.name) {
                    "DOC" -> "#3B82F6"
                    "SHEET" -> "#10B981"
                    "PDF" -> "#EF4444"
                    else -> "#F97316"
                }
                val badge = f.type?.shortBadge ?: "FILE"
                val metaText = listOf(f.relativeFolder.trim(), "${sizeKb} KB")
                    .filter { it.isNotEmpty() }
                    .joinToString(" • ")
                """<div class='card'><div class='meta'><span class='badge' style='background:$badgeColor'>${escapeHtml(badge)}</span><div><div class='title'>${escapeHtml(f.title)}</div><div class='sub'>${escapeHtml(metaText)}</div></div></div><a class='btn' href='/download?file=$encoded'>Download</a></div>"""
            }
        }
        return """<!DOCTYPE html><html><head><meta charset='utf-8'/><meta name='viewport' content='width=device-width,initial-scale=1'/><title>Shree Office — Wi-Fi P2P Share</title><style>body{margin:0;background:#0B1120;color:#F8FAFC;font-family:system-ui,sans-serif;padding:20px}.wrap{max-width:680px;margin:0 auto}h1{margin:0 0 4px;font-size:22px;color:#10B981}.lead{color:#94A3B8;font-size:13px;margin-bottom:20px}.upload{background:#151F32;border:1px dashed #10B981;border-radius:14px;padding:16px;margin-bottom:20px}.card{display:flex;align-items:center;justify-content:space-between;background:#151F32;border:1px solid #24324D;border-radius:12px;padding:12px 14px;margin-bottom:10px}.meta{display:flex;align-items:center;gap:10px}.badge{color:#fff;font-weight:700;font-size:11px;padding:5px 8px;border-radius:8px}.title{font-weight:600;font-size:14px}.sub{color:#94A3B8;font-size:11px}.btn{background:#10B981;color:#052E16;text-decoration:none;font-weight:700;font-size:12px;padding:8px 14px;border-radius:9px;border:none;cursor:pointer}</style></head><body><div class='wrap'><h1>Shree Office Share</h1><div class='lead'>Zero-Internet Local Wi-Fi Transfer • Fast & Private</div><form class='upload' method='POST' action='/upload' enctype='multipart/form-data'><strong>Send file to phone:</strong><br/><br/><input type='file' name='file' required style='color:#CBD5E1'/> <button class='btn' type='submit'>Upload</button></form>$rows</div></body></html>"""
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    companion object {
        // Detects device's local Wi-Fi or Hotspot IPv4 address (skips loopback & mobile carrier interfaces)
        fun detectLocalWifiIp(): String? {
            return try {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallback: String? = null
                for (iface in ifaces) {
                    if (!iface.isUp || iface.isLoopback) continue
                    for (addr in iface.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (iface.name.startsWith("wlan") || iface.name.startsWith("ap") || iface.name.startsWith("swlan")) {
                                return ip
                            }
                            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                                fallback = ip
                            }
                        }
                    }
                }
                fallback
            } catch (_: Exception) {
                null
            }
        }
    }
}
