package com.cartoonplayer.app.scan

/** A file or folder as seen by the scanner. */
data class DirEntry(
    val id: String,
    val name: String,
    val isDir: Boolean,
    val size: Long = 0,
    val modified: Long = 0,
)

/** Abstraction over the storage so the scanner can be tested without Android. */
interface DirSource {
    fun list(dirId: String): List<DirEntry>
    fun uriOf(id: String): String
}

data class ScannedEpisode(
    val id: String,
    val seasonName: String,
    val seasonOrder: Int,
    val episodeNumber: Int,
    val orderIndex: Int,
    val title: String,
    val uri: String,
    val size: Long,
    val modified: Long,
    val posterUri: String?,
)

data class ScannedShow(
    val id: String,
    val name: String,
    val posterUri: String?,
    val episodes: List<ScannedEpisode>,
)

/** Compares strings so that "Ep 2" comes before "Ep 10". */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var ie = i
                while (ie < a.length && a[ie].isDigit()) ie++
                var je = j
                while (je < b.length && b[je].isDigit()) je++
                val na = a.substring(i, ie).trimStart('0')
                val nb = b.substring(j, je).trimStart('0')
                if (na.length != nb.length) return na.length.compareTo(nb.length)
                val c = na.compareTo(nb)
                if (c != 0) return c
                i = ie
                j = je
            } else {
                val la = ca.lowercaseChar()
                val lb = cb.lowercaseChar()
                if (la != lb) return la.compareTo(lb)
                i++
                j++
            }
        }
        val rest = (a.length - i).compareTo(b.length - j)
        return if (rest != 0) rest else a.compareTo(b)
    }
}

object FileNaming {
    val VIDEO_EXT = setOf("mp4", "mkv", "webm", "m4v")
    val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp")
    val POSTER_NAMES = listOf("poster", "folder", "cover", "show", "thumb")

    fun ext(name: String): String =
        if (name.contains('.')) name.substringAfterLast('.').lowercase() else ""

    fun baseName(name: String): String =
        if (name.contains('.')) name.substringBeforeLast('.') else name

    fun isVideo(e: DirEntry) = !e.isDir && ext(e.name) in VIDEO_EXT
    fun isImage(e: DirEntry) = !e.isDir && ext(e.name) in IMAGE_EXT
    fun isHidden(name: String) = name.startsWith(".")

    /** Folder name shown to the user: underscores become spaces. */
    fun cleanShowName(folderName: String): String {
        val cleaned = folderName.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        return cleaned.ifEmpty { folderName }
    }

    fun cleanTitle(fileName: String): String {
        val base = baseName(fileName)
        val cleaned = base.replace('_', ' ').replace('.', ' ').replace(Regex("\\s+"), " ").trim()
        return cleaned.ifEmpty { base }
    }
}

object LibraryBuilder {
    private val byName = Comparator<DirEntry> { a, b -> NaturalOrder.compare(a.name, b.name) }

    /**
     * Reads Show -> Season -> Episode. Errors from [source] are not caught here on purpose:
     * a failed scan must never be mistaken for an empty library.
     */
    fun build(source: DirSource, rootId: String): List<ScannedShow> {
        var rootEntries = source.list(rootId)
        val cartoons = rootEntries.firstOrNull { it.isDir && it.name.equals("CARTOONS", ignoreCase = true) }
        if (cartoons != null) rootEntries = source.list(cartoons.id)

        return rootEntries
            .filter { it.isDir && !FileNaming.isHidden(it.name) }
            .sortedWith(byName)
            .mapNotNull { buildShow(source, it) }
    }

    private fun buildShow(source: DirSource, dir: DirEntry): ScannedShow? {
        val children = source.list(dir.id).filter { !FileNaming.isHidden(it.name) }

        val images = children.filter { FileNaming.isImage(it) }
        val poster = FileNaming.POSTER_NAMES.firstNotNullOfOrNull { wanted ->
            images.firstOrNull { FileNaming.baseName(it.name).equals(wanted, ignoreCase = true) }
        }

        val episodes = ArrayList<ScannedEpisode>()
        var seasonOrder = 0

        fun addSeason(seasonName: String, prefix: String, entries: List<DirEntry>) {
            val videos = entries.filter { FileNaming.isVideo(it) }.sortedWith(byName)
            if (videos.isEmpty()) return
            val art = entries.filter { FileNaming.isImage(it) }
                .associateBy { FileNaming.baseName(it.name).lowercase() }
            videos.forEachIndexed { i, v ->
                episodes += ScannedEpisode(
                    id = prefix + v.name,
                    seasonName = seasonName,
                    seasonOrder = seasonOrder,
                    episodeNumber = i + 1,
                    orderIndex = episodes.size,
                    title = FileNaming.cleanTitle(v.name),
                    uri = source.uriOf(v.id),
                    size = v.size,
                    modified = v.modified,
                    posterUri = art[FileNaming.baseName(v.name).lowercase()]?.let { source.uriOf(it.id) },
                )
            }
            seasonOrder++
        }

        addSeason("", dir.name + "/", children)
        for (sd in children.filter { it.isDir }.sortedWith(byName)) {
            val entries = source.list(sd.id).filter { !FileNaming.isHidden(it.name) }
            addSeason(sd.name, dir.name + "/" + sd.name + "/", entries)
        }

        if (episodes.isEmpty()) return null
        return ScannedShow(dir.name, FileNaming.cleanShowName(dir.name), poster?.let { source.uriOf(it.id) }, episodes)
    }
}
