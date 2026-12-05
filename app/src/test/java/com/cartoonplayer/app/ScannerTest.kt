package com.cartoonplayer.app

import com.cartoonplayer.app.scan.DirEntry
import com.cartoonplayer.app.scan.DirSource
import com.cartoonplayer.app.scan.FileNaming
import com.cartoonplayer.app.scan.LibraryBuilder
import com.cartoonplayer.app.scan.NaturalOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fake storage: map of dir id -> children. Ids are plain paths. */
private class FakeSource(private val tree: Map<String, List<DirEntry>>) : DirSource {
    override fun list(dirId: String) = tree[dirId] ?: throw java.io.IOException("missing $dirId")
    override fun uriOf(id: String) = "content://fake/$id"
}

private fun dir(path: String) = DirEntry(path, path.substringAfterLast('/'), true)
private fun file(path: String, size: Long = 100, modified: Long = 1) =
    DirEntry(path, path.substringAfterLast('/'), false, size, modified)

class NaturalOrderTest {
    @Test
    fun numbersCompareByValue() {
        val sorted = listOf("Ep 10", "Ep 2", "Ep 1", "ep 20", "Ep 3").sortedWith(NaturalOrder)
        assertEquals(listOf("Ep 1", "Ep 2", "Ep 3", "Ep 10", "ep 20"), sorted)
    }

    @Test
    fun leadingZerosAndMixedNames() {
        val sorted = listOf("S01E10.mp4", "S01E02.mp4", "S01E01.mp4", "S02E01.mp4").sortedWith(NaturalOrder)
        assertEquals(listOf("S01E01.mp4", "S01E02.mp4", "S01E10.mp4", "S02E01.mp4"), sorted)
    }

    @Test
    fun prefixSortsFirst() {
        assertTrue(NaturalOrder.compare("Bluey", "Bluey 2") < 0)
    }
}

class ShowNameTest {
    @Test
    fun underscoresBecomeSpacesButIdKeepsFolderName() {
        val t = mapOf(
            "r" to listOf(dir("r/Tom_and_Jerry")),
            "r/Tom_and_Jerry" to listOf(file("r/Tom_and_Jerry/a.mp4")),
        )
        val show = LibraryBuilder.build(FakeSource(t), "r").single()
        assertEquals("Tom and Jerry", show.name)
        assertEquals("Tom_and_Jerry", show.id)
        assertEquals("Tom_and_Jerry/a.mp4", show.episodes.single().id)
    }
}

class FileNamingTest {
    @Test
    fun cleansArchiveStyleNames() {
        assertEquals("Tom and Jerry 1940 Cat Fishin", FileNaming.cleanTitle("Tom_and_Jerry.1940.Cat_Fishin.mp4"))
    }
}

class LibraryBuilderTest {
    private val tree = mapOf(
        "root" to listOf(dir("root/Bluey"), dir("root/Peppa Pig"), dir("root/.cartoonplayer"), file("root/readme.txt")),
        "root/Bluey" to listOf(
            file("root/Bluey/poster.jpg"),
            dir("root/Bluey/Season 2"),
            dir("root/Bluey/Season 1"),
        ),
        "root/Bluey/Season 1" to listOf(
            file("root/Bluey/Season 1/Ep 10.mp4"),
            file("root/Bluey/Season 1/Ep 2.mp4"),
            file("root/Bluey/Season 1/Ep 1.mp4"),
            file("root/Bluey/Season 1/Ep 1.jpg"),
            file("root/Bluey/Season 1/notes.txt"),
            file("root/Bluey/Season 1/._Ep 1.mp4"),
        ),
        "root/Bluey/Season 2" to listOf(file("root/Bluey/Season 2/a.mkv")),
        "root/Peppa Pig" to listOf(file("root/Peppa Pig/b.mp4"), file("root/Peppa Pig/a.mp4")),
        "root/.cartoonplayer" to listOf(file("root/.cartoonplayer/x.mp4")),
    )

    @Test
    fun buildsShowsSeasonsAndOrder() {
        val shows = LibraryBuilder.build(FakeSource(tree), "root")
        assertEquals(listOf("Bluey", "Peppa Pig"), shows.map { it.name })

        val bluey = shows[0]
        assertEquals("content://fake/root/Bluey/poster.jpg", bluey.posterUri)
        assertEquals(
            listOf("Bluey/Season 1/Ep 1.mp4", "Bluey/Season 1/Ep 2.mp4", "Bluey/Season 1/Ep 10.mp4", "Bluey/Season 2/a.mkv"),
            bluey.episodes.map { it.id },
        )
        assertEquals(listOf(0, 1, 2, 3), bluey.episodes.map { it.orderIndex })
        assertEquals(listOf(1, 2, 3, 1), bluey.episodes.map { it.episodeNumber })
        assertEquals("content://fake/root/Bluey/Season 1/Ep 1.jpg", bluey.episodes[0].posterUri)
        assertNull(bluey.episodes[1].posterUri)
    }

    @Test
    fun showWithoutSeasonFoldersGetsDefaultSeason() {
        val peppa = LibraryBuilder.build(FakeSource(tree), "root")[1]
        assertEquals(listOf("Peppa Pig/a.mp4", "Peppa Pig/b.mp4"), peppa.episodes.map { it.id })
        assertEquals(setOf(""), peppa.episodes.map { it.seasonName }.toSet())
    }

    @Test
    fun usesCartoonsSubfolderWhenPickedParent() {
        val t = mapOf(
            "usb" to listOf(dir("usb/CARTOONS"), file("usb/CartoonPlayer.apk")),
            "usb/CARTOONS" to listOf(dir("usb/CARTOONS/Show")),
            "usb/CARTOONS/Show" to listOf(file("usb/CARTOONS/Show/e1.mp4")),
        )
        val shows = LibraryBuilder.build(FakeSource(t), "usb")
        assertEquals(listOf("Show"), shows.map { it.name })
    }

    @Test
    fun emptyAndNonVideoFoldersAreIgnored() {
        val t = mapOf(
            "r" to listOf(dir("r/Empty"), dir("r/Docs")),
            "r/Empty" to emptyList(),
            "r/Docs" to listOf(file("r/Docs/a.pdf")),
        )
        assertTrue(LibraryBuilder.build(FakeSource(t), "r").isEmpty())
    }

    @Test(expected = java.io.IOException::class)
    fun storageErrorsPropagateInsteadOfLookingEmpty() {
        LibraryBuilder.build(FakeSource(emptyMap()), "gone")
    }

    @Test
    fun rescanAfterChangesIsConsistent() {
        val first = LibraryBuilder.build(FakeSource(tree), "root")
        val second = LibraryBuilder.build(FakeSource(tree), "root")
        assertEquals(first, second)
        assertEquals(first.flatMap { it.episodes }.size, first.flatMap { it.episodes }.map { it.id }.toSet().size)
    }
}
