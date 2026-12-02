// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile

/**
 * The folders Kontho scans for books (any number), and the one folder downloads are saved into.
 * Newer Android will not let an app pick the Downloads folder itself, so downloads that Kontho
 * saved there are also found through MediaStore.
 */
object BookFolders {
    private const val KEY = "book_folders"
    private const val LEGACY = "book_folder_uri"
    private const val DOWNLOAD = "download_folder_uri"

    private fun prefs(context: Context) = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)

    fun parse(text: String?): List<String> =
        text.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** The scanned folders, the first one being the main one. */
    fun all(context: Context): List<Uri> {
        val p = prefs(context)
        val saved = p.getString(KEY, null)
        val list = if (saved != null) parse(saved) else parse(p.getString(LEGACY, null))
        return list.map { Uri.parse(it) }
    }

    /** A single string that changes whenever the set of folders (or excluded folders) changes. */
    fun signature(context: Context): String =
        all(context).joinToString("\n") +
            (if (AllFilesAccess.enabled(context)) "\n*all-files*" else "") +
            excluded(context).joinToString("\n", prefix = "\n*excluded*")

    private const val EXCLUDED = "excluded_folders"

    /** Folders Kontho must not look inside, as ids like `primary:Download/Old`. */
    fun excluded(context: Context): List<String> = parse(prefs(context).getString(EXCLUDED, null))

    fun exclude(context: Context, folderDocId: String) {
        val list = excluded(context)
        if (folderDocId !in list) prefs(context).edit().putString(EXCLUDED, (list + folderDocId).joinToString("\n")).apply()
    }

    fun include(context: Context, folderDocId: String) {
        prefs(context).edit().putString(EXCLUDED, excluded(context).filter { it != folderDocId }.joinToString("\n")).apply()
    }

    private fun write(context: Context, list: List<Uri>) {
        prefs(context).edit().putString(KEY, list.joinToString("\n") { it.toString() }).remove(LEGACY).apply()
    }

    fun persist(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Some providers do not support persistable permissions; the session grant still works.
        }
    }

    fun add(context: Context, uri: Uri) {
        persist(context, uri)
        val current = all(context)
        if (uri !in current) write(context, current + uri)
    }

    fun remove(context: Context, uri: Uri) {
        write(context, all(context).filter { it != uri })
        if (downloadFolder(context) != uri) {
            try {
                context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (_: Exception) {
            }
        }
    }

    fun downloadFolder(context: Context): Uri? =
        prefs(context).getString(DOWNLOAD, null)?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }

    /** Chooses where downloads go; that folder is also scanned so the saved books show up in the library. */
    fun setDownloadFolder(context: Context, uri: Uri?) {
        if (uri == null) {
            prefs(context).edit().remove(DOWNLOAD).apply()
            return
        }
        persist(context, uri)
        prefs(context).edit().putString(DOWNLOAD, uri.toString()).apply()
        add(context, uri)
    }

    /** A readable name for a folder address. */
    fun displayName(context: Context, uri: Uri): String {
        val name = try { DocumentFile.fromTreeUri(context, uri)?.name } catch (_: Exception) { null }
        if (!name.isNullOrBlank()) return name
        val id = uri.lastPathSegment ?: return uri.toString()
        return id.substringAfter(':').ifBlank { id }
    }

    /** Books Kontho saved into the Downloads folder (Android 10+; other apps' files are not visible to it). */
    fun savedDownloads(context: Context): List<Triple<Uri, String, String?>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        val out = ArrayList<Triple<Uri, String, String?>>()
        try {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.RELATIVE_PATH),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (BookFormats.kindOf(name) == null) continue
                    val relative = cursor.getString(2)?.trim('/')?.takeIf { it.isNotEmpty() } ?: "Download"
                    val path = "/storage/emulated/0/$relative/$name"
                    out += Triple(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(0)), name, path)
                }
            }
        } catch (_: Exception) {
        }
        return out
    }
}
