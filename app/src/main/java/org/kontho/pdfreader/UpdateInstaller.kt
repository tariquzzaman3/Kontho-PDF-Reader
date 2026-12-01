package org.kontho.pdfreader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Finds an update that the browser has already saved to the Downloads folder and hands it to
 * Android's installer, so the person does not have to open a file manager.
 */
object UpdateInstaller {
    data class Found(val version: String, val uri: Uri)

    private val NAME = Regex("^Kontho-PDF-Reader-v?(\\d+(?:\\.\\d+)*)(?:\\s*\\(\\d+\\))?\\.apk$", RegexOption.IGNORE_CASE)

    /** The version in a downloaded update's file name, or null if it is not one. */
    fun versionOf(fileName: String): String? = NAME.find(fileName.trim())?.groupValues?.get(1)

    /** Of these file names, the newest one that is newer than the installed version. */
    fun newest(names: List<String>, installed: String): String? =
        names.mapNotNull { name -> versionOf(name)?.let { name to it } }
            .filter { GithubReleaseChecker.isNewer(it.second, installed) }
            .reduceOrNull { best, next -> if (GithubReleaseChecker.isNewer(next.second, best.second)) next else best }
            ?.first

    /** Runs file I/O: call off the main thread. */
    fun findDownloaded(context: Context, installed: String): Found? {
        val candidates = ArrayList<Pair<String, Uri>>()
        try {
            if (AllFilesAccess.granted(context)) {
                val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                folder?.listFiles()?.forEach { if (it.isFile) candidates += it.name to Uri.fromFile(it) }
            }
        } catch (_: Exception) {
        }
        for (tree in BookFolders.all(context)) {
            try {
                DocumentFile.fromTreeUri(context, tree)?.listFiles()?.forEach { file ->
                    val name = file.name
                    if (file.isFile && name != null) candidates += name to file.uri
                }
            } catch (_: Exception) {
            }
        }
        val bestName = newest(candidates.map { it.first }, installed) ?: return null
        val chosen = candidates.first { it.first == bestName }
        return Found(versionOf(bestName).orEmpty(), chosen.second)
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens Android's "allow installs from this app" page. */
    fun requestPermission(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    fun install(context: Context, found: Found): Boolean = try {
        val uri = if (found.uri.scheme == "file") AllFilesAccess.shareable(context, found.uri) else found.uri
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Exception) {
        false
    }
}
