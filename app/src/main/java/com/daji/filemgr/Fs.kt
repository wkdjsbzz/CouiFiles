package com.daji.filemgr

import android.webkit.MimeTypeMap
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A row of the browser list. */
data class FileEntry(
    val file: File,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int,
)

/** How a folder is sorted. */
enum class SortMode { Name, Size, Modified, Type }

/** What the row menu can ask for. */
enum class EntryAction { Open, Rename, Copy, Cut, Share, Delete, Properties }

/** Items copied or cut to the internal clipboard. */
data class Clip(val paths: List<String>, val move: Boolean)

/** Lists [dir], folders first, then by the chosen order. */
fun listDirectory(
    dir: File,
    showHidden: Boolean,
    sortMode: SortMode,
    ascending: Boolean,
): List<FileEntry> {
    val raw = dir.listFiles() ?: return emptyList()
    val list = raw.asSequence()
        .filter { showHidden || !it.name.startsWith(".") }
        .map { file ->
            val isDir = file.isDirectory
            FileEntry(
                file = file,
                name = file.name,
                isDir = isDir,
                size = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L),
                lastModified = runCatching { file.lastModified() }.getOrDefault(0L),
                childCount = if (isDir) (runCatching { file.list()?.size }.getOrNull() ?: 0) else 0,
            )
        }
        .toList()

    val comparator: Comparator<FileEntry> = when (sortMode) {
        SortMode.Name -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortMode.Size -> compareBy { it.size }
        SortMode.Modified -> compareBy { it.lastModified }
        SortMode.Type -> compareBy<FileEntry> { extensionOf(it.name) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    }
    val ordered = if (ascending) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
    return ordered.sortedBy { if (it.isDir) 0 else 1 }
}

/** Filters [entries] by a case-insensitive name match. */
fun filterEntries(entries: List<FileEntry>, query: String): List<FileEntry> {
    if (query.isBlank()) return entries
    val needle = query.trim()
    return entries.filter { it.name.contains(needle, ignoreCase = true) }
}

fun extensionOf(name: String): String {
    val dot = name.lastIndexOf('.')
    return if (dot <= 0 || dot == name.length - 1) "" else name.substring(dot + 1).lowercase(Locale.US)
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (value >= 100.0) {
        String.format(Locale.US, "%.0f %s", value, units[index])
    } else {
        String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

fun formatTime(millis: Long): String {
    if (millis <= 0L) return "-"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}

fun mimeOf(file: File): String {
    val extension = extensionOf(file.name)
    if (extension.isNotEmpty()) {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.let { return it }
    }
    return if (file.isDirectory) "inode/directory" else "application/octet-stream"
}

/** A non-existing child of [dir] named like [name], adding " (n)" when the name is taken. */
fun uniqueChild(dir: File, name: String): File {
    var candidate = File(dir, name)
    if (!candidate.exists()) return candidate
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val suffix = if (dot > 0) name.substring(dot) else ""
    var index = 1
    while (candidate.exists() && index < 1000) {
        candidate = File(dir, "$base ($index)$suffix")
        index++
    }
    return candidate
}

/** Copies [src] into [dst] (recursively for folders). */
fun copyRecursive(src: File, dst: File): Boolean = runCatching {
    if (src.isDirectory) {
        if (!dst.exists() && !dst.mkdirs()) return false
        src.listFiles()?.forEach { child ->
            if (!copyRecursive(child, File(dst, child.name))) return false
        }
        true
    } else {
        dst.parentFile?.mkdirs()
        src.inputStream().use { input ->
            dst.outputStream().use { output -> input.copyTo(output) }
        }
        true
    }
}.getOrDefault(false)

/** Pastes [paths] into [targetDir]; returns how many items landed. */
fun pasteInto(paths: List<String>, targetDir: File, move: Boolean): Int {
    var done = 0
    val target = targetDir.absolutePath
    paths.forEach { path ->
        val src = File(path)
        if (!src.exists()) return@forEach
        if (target == src.absolutePath || target.startsWith(src.absolutePath + "/")) return@forEach
        val dst = uniqueChild(targetDir, src.name)
        val ok = if (move) {
            runCatching { src.renameTo(dst) }.getOrDefault(false) || copyRecursive(src, dst).also { moved ->
                if (moved) src.deleteRecursively()
            }
        } else {
            copyRecursive(src, dst)
        }
        if (ok) done++
    }
    return done
}
