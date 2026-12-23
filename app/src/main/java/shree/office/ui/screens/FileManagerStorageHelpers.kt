package shree.office.ui.screens

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.suiteIcon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Active browsing scope inside File Manager
sealed class FmLocation {
    data class Workspace(val relFolder: String) : FmLocation()
    data class SystemDir(val rootLabel: String, val rootPath: String, val currentPath: String) : FmLocation()
    data class SafTree(
        val rootUri: String,
        val rootLabel: String,
        val stack: List<Pair<String, String>> // (documentId, displayName)
    ) : FmLocation()
    data object StorageHub : FmLocation()

    val depth: Int
        get() = when (this) {
            is StorageHub -> 0
            is Workspace -> if (relFolder.isBlank()) 1 else 1 + relFolder.split('/').count { it.isNotBlank() }
            is SystemDir -> {
                val rel = currentPath.removePrefix(rootPath).trim('/')
                if (rel.isEmpty()) 1 else 1 + rel.split('/').count { it.isNotBlank() }
            }
            is SafTree -> 1 + stack.size
        }

    val navKey: String
        get() = when (this) {
            is StorageHub -> "hub"
            is Workspace -> "ws:$relFolder"
            is SystemDir -> "sys:$currentPath"
            is SafTree -> "saf:${rootUri}:${stack.lastOrNull()?.first.orEmpty()}"
        }
}

enum class FmTypeFilter(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    DOC("DOC"),
    SHEET("XLS"),
    SLIDE("PPT"),
    PDF("PDF")
}

enum class FmSortMode(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type")
}

data class SystemVolumeShortcut(
    val id: String,
    val label: String,
    val subtitle: String,
    val path: String,
    val icon: ImageVector,
    val accent: Color,
    val readable: Boolean
)

data class SafFileItem(
    val documentId: String,
    val name: String,
    val isFolder: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val uri: Uri
)

fun buildSystemVolumeShortcuts(context: Context): List<SystemVolumeShortcut> {
    val out = mutableListOf<SystemVolumeShortcut>()
    fun addIfAvailable(id: String, label: String, dir: File?, icon: ImageVector, accent: Color) {
        if (dir == null) return
        val canRead = runCatching { dir.exists() && dir.canRead() && dir.listFiles() != null }.getOrDefault(false)
        val count = if (canRead) runCatching { dir.listFiles()?.size ?: 0 }.getOrDefault(0) else -1
        out.add(
            SystemVolumeShortcut(
                id = id,
                label = label,
                subtitle = if (canRead) "$count items • Device" else "Tap to grant folder access",
                path = dir.absolutePath,
                icon = icon,
                accent = accent,
                readable = canRead
            )
        )
    }

    @Suppress("DEPRECATION")
    addIfAvailable("docs", "Documents", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), Icons.Default.Description, OfficeTokens.DocBlue)
    @Suppress("DEPRECATION")
    addIfAvailable("downloads", "Downloads", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), Icons.Default.Download, Color(0xFF0891B2))
    @Suppress("DEPRECATION")
    addIfAvailable("pictures", "Pictures", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), Icons.Default.Image, OfficeTokens.SheetGreen)
    @Suppress("DEPRECATION")
    addIfAvailable("dcim", "Camera (DCIM)", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), Icons.Default.PhotoCamera, OfficeTokens.SlideOrange)

    // Detect secondary external / SD card app storage volumes
    runCatching {
        context.getExternalFilesDirs(null).filterNotNull().drop(1).forEachIndexed { idx, dir ->
            val volRoot = dir.absolutePath.substringBefore("/Android/data", dir.absolutePath)
            val targetDir = File(volRoot).takeIf { it.exists() && it.canRead() && it.listFiles() != null } ?: dir
            out.add(
                SystemVolumeShortcut(
                    id = "sd_$idx",
                    label = "SD Card ${if (idx == 0) "" else "#${idx + 1}"}".trim(),
                    subtitle = targetDir.name.ifBlank { "External volume" },
                    path = targetDir.absolutePath,
                    icon = Icons.Default.SdStorage,
                    accent = Color(0xFF7C3AED),
                    readable = runCatching { targetDir.canRead() && targetDir.listFiles() != null }.getOrDefault(false)
                )
            )
        }
    }
    return out
}

fun listReadableSystemDir(
    dirPath: String,
    showHidden: Boolean
): List<FileEntry> = runCatching {
    val dir = File(dirPath)
    val files = dir.listFiles() ?: return emptyList()
    files.mapNotNull { f ->
        if (!showHidden && f.name.startsWith(".")) return@mapNotNull null
        if (f.isDirectory) {
            FileEntry(
                path = f.absolutePath,
                name = f.name,
                title = f.name,
                relativeFolder = dir.name,
                isFolder = true,
                lastModified = f.lastModified(),
                childCount = f.listFiles()?.size ?: 0
            )
        } else {
            FileEntry(
                path = f.absolutePath,
                name = f.name,
                title = f.nameWithoutExtension.ifBlank { f.name },
                relativeFolder = dir.name,
                isFolder = false,
                type = OfficeFileType.fromExtension(f.extension),
                sizeBytes = f.length(),
                lastModified = f.lastModified(),
                isPinned = false
            )
        }
    }
}.getOrDefault(emptyList())

fun querySafChildren(
    context: Context,
    treeUriStr: String,
    parentDocId: String,
    showHidden: Boolean
): List<SafFileItem> = runCatching {
    val treeUri = Uri.parse(treeUriStr)
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    )
    val items = mutableListOf<SafFileItem>()
    context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            val docId = cursor.getString(0) ?: continue
            val name = cursor.getString(1) ?: "Item"
            if (!showHidden && name.startsWith(".")) continue
            val mime = cursor.getString(2) ?: ""
            val size = cursor.getLong(3)
            val modified = cursor.getLong(4)
            val isFolder = mime == DocumentsContract.Document.MIME_TYPE_DIR
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            items.add(SafFileItem(docId, name, isFolder, size, modified, mime, docUri))
        }
    }
    items
}.getOrDefault(emptyList())

fun resolveSafTreeDisplayName(uriStr: String): String = runCatching {
    val uri = Uri.parse(uriStr)
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val last = docId.substringAfterLast(':', docId).substringAfterLast('/', docId)
    last.ifBlank { "System Folder" }
}.getOrDefault("System Folder")

fun formatFmBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatFmDate(millis: Long): String = runCatching {
    if (millis <= 0L) "" else SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
}.getOrDefault("")

fun filterAndSortFmEntries(
    entries: List<FileEntry>,
    filter: FmTypeFilter,
    sortMode: FmSortMode
): List<FileEntry> {
    val filtered = when (filter) {
        FmTypeFilter.ALL -> entries
        FmTypeFilter.FOLDERS -> entries.filter { it.isFolder }
        FmTypeFilter.DOC -> entries.filter { it.isFolder || it.type == OfficeFileType.DOC }
        FmTypeFilter.SHEET -> entries.filter { it.isFolder || it.type == OfficeFileType.SHEET }
        FmTypeFilter.SLIDE -> entries.filter { it.isFolder || it.type == OfficeFileType.SLIDE }
        FmTypeFilter.PDF -> entries.filter { it.isFolder || it.type == OfficeFileType.PDF }
    }
    val comp: Comparator<FileEntry> = when (sortMode) {
        FmSortMode.NAME -> compareByDescending<FileEntry> { it.isFolder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        FmSortMode.DATE -> compareByDescending<FileEntry> { it.isFolder }.thenByDescending { it.lastModified }
        FmSortMode.SIZE -> compareByDescending<FileEntry> { it.isFolder }.thenByDescending { it.sizeBytes }
        FmSortMode.TYPE -> compareByDescending<FileEntry> { it.isFolder }.thenBy { it.type?.shortBadge ?: "ZZZ" }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
    }
    return filtered.sortedWith(comp)
}

@Composable
internal fun FmDottedDivider(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
        )
    }
}

@Composable
internal fun FmCompactRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isPinned: Boolean = false,
    isFolder: Boolean = false,
    showQuickPreview: Boolean = false,
    showMenu: Boolean = false,
    onClick: () -> Unit,
    onQuickPreview: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    menuContent: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(start = 2.dp, end = 0.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = if (crystal.isDark) 0.17f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isPinned) {
                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.primary, modifier = Modifier.size(12.dp))
                }
            }
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showQuickPreview && onQuickPreview != null) {
            IconButton(onClick = onQuickPreview) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Quick Preview $title",
                    tint = OfficeTokens.DangerRed.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showMenu && onMenuClick != null) {
            Box {
                IconButton(onClick = onMenuClick) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options for $title", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                menuContent?.invoke()
            }
        } else if (isFolder) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open folder",
                tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(end = 8.dp).size(18.dp)
            )
        }
    }
}

@Composable
internal fun entryAccentAndIcon(entry: FileEntry): Pair<Color, ImageVector> {
    return if (entry.isFolder) {
        OfficeTokens.FolderAmber to Icons.Default.Folder
    } else if (entry.type != null) {
        suiteAccentColor(entry.type) to suiteIcon(entry.type)
    } else {
        Color(0xFF64748B) to Icons.Default.FolderSpecial
    }
}
