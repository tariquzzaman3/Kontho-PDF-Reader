// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.FileNotFoundException

internal object BookAccess {
    const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val DOWNLOADS_AUTHORITY = "com.android.providers.downloads.documents"
    private val storageRoots = listOf("/storage/emulated/0/", "/sdcard/", "/storage/self/primary/")

    enum class Access { OK, DENIED, MISSING }

    fun documentId(uri: Uri): String? {
        val segments = uri.pathSegments
        val index = segments.lastIndexOf("document")
        return if (index >= 0 && index + 1 < segments.size) segments[index + 1] else null
    }

    private fun treeId(uri: Uri): String? {
        val segments = uri.pathSegments
        return if (segments.size >= 2 && segments[0] == "tree") segments[1] else null
    }

    fun isTreeBased(uri: Uri): Boolean = treeId(uri) != null

    fun canonicalKey(uri: Uri): String? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            val root = storageRoots.firstOrNull { path.startsWith(it) } ?: return null
            return "primary:" + path.removePrefix(root)
        }
        if (uri.scheme != "content") return null
        val id = documentId(uri) ?: return null
        return when (uri.authority) {
            EXTERNAL_STORAGE_AUTHORITY -> id
            DOWNLOADS_AUTHORITY -> if (id.startsWith("raw:")) {
                val path = id.removePrefix("raw:")
                val root = storageRoots.firstOrNull { path.startsWith(it) }
                if (root != null) "primary:" + path.removePrefix(root) else null
            } else null
            else -> null
        }
    }

    fun stableUri(context: Context, uri: Uri, preferredTree: Uri? = null): Uri {
        if (uri.scheme != "content" || isTreeBased(uri)) return uri
        val key = canonicalKey(uri) ?: return uri
        val trees = try {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission && it.uri.authority == EXTERNAL_STORAGE_AUTHORITY && isTreeBased(it.uri) }
                .map { it.uri }
        } catch (_: Exception) {
            emptyList()
        }
        val ordered = trees.sortedBy { if (it == preferredTree) 0 else 1 }
        for (tree in ordered) {
            val root = treeId(tree) ?: continue
            val covered = key == root || key.startsWith(if (root.endsWith("/")) root else "$root/") ||
                (root.endsWith(":") && key.startsWith(root))
            if (covered) {
                return try {
                    DocumentsContract.buildDocumentUriUsingTree(tree, key)
                } catch (_: Exception) {
                    uri
                }
            }
        }
        return uri
    }

    fun isDurable(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file") return true
        if (isTreeBased(uri)) return true
        return try {
            context.contentResolver.persistedUriPermissions.any { it.isReadPermission && it.uri == uri }
        } catch (_: Exception) {
            false
        }
    }

    fun probe(context: Context, uri: Uri): Access = try {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
        if (descriptor == null) {
            Access.MISSING
        } else {
            descriptor.close()
            Access.OK
        }
    } catch (error: Exception) {
        if (isPermissionFailure(error)) Access.DENIED else Access.MISSING
    }

    fun isPermissionFailure(error: Throwable): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 5) {
            if (current is SecurityException) return true
            val message = current.message.orEmpty().lowercase()
            if (message.contains("permission denial") || message.contains("permission denied") ||
                message.contains("eacces") || message.contains("requires that you obtain access")
            ) return true
            if (current is FileNotFoundException && message.contains("open failed") && message.contains("eperm")) return true
            current = current.cause
            depth++
        }
        return false
    }

    fun <T> dedupe(
        items: List<T>,
        uriOf: (T) -> Uri,
        nameOf: (T) -> String,
        sizeOf: (Uri) -> Long,
        hasFolder: (T) -> Boolean = { false }
    ): List<T> {
        if (items.size < 2) return items
        val removed = HashSet<Int>()

        fun better(a: Int, b: Int): Int {
            val aTree = isTreeBased(uriOf(items[a]))
            val bTree = isTreeBased(uriOf(items[b]))
            if (bTree != aTree) return if (bTree) b else a
            return if (hasFolder(items[b]) && !hasFolder(items[a])) b else a
        }

        val byKey = HashMap<String, Int>()
        for (index in items.indices) {
            val key = canonicalKey(uriOf(items[index])) ?: continue
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = index
            } else {
                val keep = better(existing, index)
                removed.add(if (keep == existing) index else existing)
                byKey[key] = keep
            }
        }

        val byName = HashMap<String, MutableList<Int>>()
        for (index in items.indices) {
            if (index in removed) continue
            byName.getOrPut(nameOf(items[index]).trim().lowercase()) { mutableListOf() }.add(index)
        }
        for (group in byName.values) {
            if (group.size < 2) continue
            val keptBySize = HashMap<Long, Int>()
            for (index in group) {
                val size = sizeOf(uriOf(items[index]))
                if (size <= 0L) continue
                val existing = keptBySize[size]
                if (existing == null) {
                    keptBySize[size] = index
                } else {
                    val keep = better(existing, index)
                    removed.add(if (keep == existing) index else existing)
                    keptBySize[size] = keep
                }
            }
        }
        return items.filterIndexed { index, _ -> index !in removed }
    }
}
