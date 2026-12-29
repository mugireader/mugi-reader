package app.mugi.reader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import app.mugi.reader.core.SubtitleCandidate
import app.mugi.reader.core.SubtitleFileMatcher
import java.io.File
import java.security.MessageDigest

data class FolderEntry(val uri: Uri, val name: String, val isDir: Boolean, val size: Long, val modified: Long)

/** Storage Access Framework access to videos, folders and sibling subtitles (FR-01, FR-03). */
class MediaFiles(private val context: Context) {
    private val resolver get() = context.contentResolver

    companion object {
        val VIDEO_EXT = setOf("mkv", "mp4", "webm", "avi", "mov", "m4v", "ts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp", "ogv")
        val SUB_EXT = setOf("srt", "ass", "ssa", "vtt")
        fun isVideo(name: String) = name.substringAfterLast('.', "").lowercase() in VIDEO_EXT
        fun isSub(name: String) = name.substringAfterLast('.', "").lowercase() in SUB_EXT
    }

    fun displayName(uri: Uri): String {
        if (uri.scheme == "file") return uri.lastPathSegment ?: "video"
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "video"
    }

    /** An mpv-readable path. Content URIs become `fdclose://N`: mpv closes the descriptor when done, so use each path once. */
    fun mpvPath(uri: Uri): String {
        if (uri.scheme == "file") return uri.path!!
        val pfd = resolver.openFileDescriptor(uri, "r") ?: error("cannot open $uri")
        return "fdclose://${pfd.detachFd()}"
    }

    fun persist(uri: Uri, tree: Boolean) {
        runCatching { resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    fun listFolder(treeOrDir: Uri): List<FolderEntry> {
        val dir = (if (treeOrDir.scheme == "file") DocumentFile.fromFile(File(treeOrDir.path!!))
            else if (android.provider.DocumentsContract.isTreeUri(treeOrDir) && !isDocumentInsideTree(treeOrDir)) DocumentFile.fromTreeUri(context, treeOrDir)
            else DocumentFile.fromTreeUri(context, treeOrDir)) ?: return emptyList()
        return dir.listFiles().mapNotNull { f ->
            val name = f.name ?: return@mapNotNull null
            if (name.startsWith(".")) return@mapNotNull null
            FolderEntry(f.uri, name, f.isDirectory, f.length(), f.lastModified())
        }.sortedWith(compareBy({ !it.isDir }, { naturalKey(it.name) }))
    }

    private fun isDocumentInsideTree(uri: Uri) = runCatching { android.provider.DocumentsContract.getDocumentId(uri) }.isSuccess &&
        android.provider.DocumentsContract.getTreeDocumentId(uri) != android.provider.DocumentsContract.getDocumentId(uri)

    fun folderName(uri: Uri): String = (if (uri.scheme == "file") File(uri.path!!).name
        else DocumentFile.fromTreeUri(context, uri)?.name) ?: "Folder"

    /** Subtitle files next to a video, as (candidate, uri). Needs the video's folder. */
    fun siblingSubtitles(videoName: String, folder: Uri?): List<Pair<SubtitleCandidate, Uri>> {
        if (folder == null) return emptyList()
        val entries = runCatching { listFolder(folder) }.getOrDefault(emptyList()).filter { !it.isDir }
        val byName = entries.associateBy { it.name }
        return SubtitleFileMatcher.match(videoName, entries.map { it.name }).mapNotNull { c -> byName[c.name]?.let { c to it.uri } }
    }

    /** Copies a subtitle into app cache so mpv can open it by path. */
    fun cacheSubtitle(uri: Uri, name: String): File {
        val dir = File(context.cacheDir, "subs/" + sha1(uri.toString()).take(12)).apply { mkdirs() }
        val out = File(dir, name.replace('/', '_'))
        resolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
        return out
    }

    fun readText(uri: Uri): String = resolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }

    fun openChannel(uri: Uri): Pair<java.nio.channels.FileChannel, AutoCloseable> {
        if (uri.scheme == "file") {
            val raf = java.io.RandomAccessFile(uri.path!!, "r")
            return raf.channel to raf
        }
        val pfd = resolver.openFileDescriptor(uri, "r") ?: error("cannot open $uri")
        val fis = java.io.FileInputStream(pfd.fileDescriptor)
        return fis.channel to AutoCloseable { fis.close(); pfd.close() }
    }

    private fun sha1(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Sorts "Ep2" before "Ep10". */
    private fun naturalKey(s: String): String = Regex("\\d+").replace(s.lowercase()) { it.value.padStart(8, '0') }
}
