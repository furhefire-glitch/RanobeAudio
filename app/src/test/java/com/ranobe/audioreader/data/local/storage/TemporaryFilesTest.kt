package com.ranobe.audioreader.data.local.storage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemporaryFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun removesOnlyStaleMatchingFilesAndDirectories() {
        val root = temporary.newFolder()
        val cutoff = 10_000L
        val staleZip = File(root, ".network-old.zip").apply { writeBytes(ByteArray(3)) }
        val freshZip = File(root, ".network-fresh.zip").apply { writeBytes(ByteArray(5)) }
        val installed = File(root, "ru").apply { mkdir() }
        val staleStaging = File(root, ".install-old").apply { mkdir() }
        val nested = File(staleStaging, "payload").apply { mkdir() }
        File(nested, "model.ptl").writeBytes(ByteArray(4))
        val freshStaging = File(root, ".install-fresh").apply { mkdir() }
        listOf(staleZip, installed, staleStaging).forEach { assertTrue(it.setLastModified(cutoff - 1)) }
        listOf(freshZip, freshStaging).forEach { assertTrue(it.setLastModified(cutoff)) }

        val removed = TemporaryFiles.removeStale(root, cutoff) {
            (it.isFile && it.name.startsWith(".network-") && it.extension == "zip") ||
                (it.isDirectory && it.name.startsWith(".install-"))
        }

        assertEquals(7L, removed)
        assertFalse(staleZip.exists())
        assertFalse(staleStaging.exists())
        assertTrue(freshZip.isFile)
        assertTrue(installed.isDirectory)
        assertTrue(freshStaging.isDirectory)
    }

    @Test fun missingRootHasNoTemporaryFiles() {
        assertEquals(0L, TemporaryFiles.removeStale(File(temporary.root, "missing"), 0) { true })
    }
}
