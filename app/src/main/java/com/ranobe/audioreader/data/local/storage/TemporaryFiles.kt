package com.ranobe.audioreader.data.local.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files

object TemporaryFiles {
    fun removeStale(root: File, cutoff: Long, matches: (File) -> Boolean): Long {
        val canonicalRoot = root.canonicalFile
        var removed = 0L
        root.listFiles()?.forEach { entry ->
            if (!matches(entry) || entry.lastModified() >= cutoff || Files.isSymbolicLink(entry.toPath())) return@forEach
            val canonical = entry.canonicalFile
            if (!canonical.toPath().startsWith(canonicalRoot.toPath()) || canonical == canonicalRoot) return@forEach
            val bytes = if (entry.isDirectory) {
                entry.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }
                    .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.sumOf { it.length() }
            } else entry.length()
            val deleted = if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
            if (!deleted) throw IOException("Не удалось удалить временный файл: ${entry.name}")
            removed += bytes
        }
        return removed
    }
}
