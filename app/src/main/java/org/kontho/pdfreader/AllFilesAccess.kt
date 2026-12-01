// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

/**
 * An optional alternative to picking folders: with "All files access" Kontho can find books anywhere on the phone
 * (including the Downloads folder). It is off unless the person turns it on in Settings.
 */
object AllFilesAccess {
    private const val KEY = "all_files_scan"
    private const val MAX_DEPTH = 6
    private const val MAX_FILES = 5000

    private fun prefs(context: Context) = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)

    /** Whether Android has given Kontho the permission. */
    fun granted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Whether the person wants the whole phone scanned (and Android allows it). */
    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY, false) && granted(context)

    fun setWanted(context: Context, wanted: Boolean) {
        prefs(context).edit().putBoolean(KEY, wanted).apply()
    }

    /** Opens the Android screen where the person allows it; the choice is remembered for when they come back. */
    fun request(activity: Activity) {
        setWanted(activity, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                activity.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + activity.packageName))
                )
            } catch (_: Exception) {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            activity.requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 4711)
        }
    }

    /** Every book file under shared storage (skipping Android/ and hidden folders). Call off the main thread. */
    fun scan(shouldStop: () -> Boolean): List<Pair<Uri, String>> {
        val out = ArrayList<Pair<Uri, String>>()
        val root = Environment.getExternalStorageDirectory() ?: return out
        fun walk(dir: File, depth: Int) {
            if (shouldStop() || out.size >= MAX_FILES || depth > MAX_DEPTH) return
            val children = try { dir.listFiles() } catch (_: SecurityException) { null } ?: return
            for (child in children) {
                if (shouldStop() || out.size >= MAX_FILES) return
                val name = child.name
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (depth == 0 && name == "Android") continue
                    walk(child, depth + 1)
                } else if (BookFormats.kindOf(name) != null) {
                    out += Uri.fromFile(child) to name
                }
            }
        }
        walk(root, 0)
        return out
    }

    /** Android refuses to hand a file:// address to another app, so such files are shared through a content address. */
    fun shareable(context: Context, uri: Uri): Uri {
        if (uri.scheme != "file") return uri
        val path = uri.path ?: return uri
        return try {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", File(path))
        } catch (_: Exception) {
            uri
        }
    }
}
