package ro.cristiancasapu.karaoke.library.cleanup

import ro.cristiancasapu.karaoke.library.FileOpResult
import ro.cristiancasapu.karaoke.library.FileOps
import ro.cristiancasapu.karaoke.library.Kind
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.tags.Field
import ro.cristiancasapu.karaoke.library.tags.TagFile
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.meta.MetaStore
import ro.cristiancasapu.karaoke.meta.Origin
import ro.cristiancasapu.karaoke.meta.ownedBy
import ro.cristiancasapu.karaoke.meta.withoutBorrowed
import java.io.File

/**
 * "Ascultă și alege" (owner, 2026-12-07): the owner listened to an unsure file and picked (or typed) its artist and
 * title. The file gets the name and the tags, and the app keeps it as the owner's (source no. 1, never overwritten).
 */
object OwnerChoice {
    /** The file as it is now and the report with its line settled; null when the file is gone or cannot be renamed. */
    fun apply(
        report: Report,
        index: Int,
        artist: String,
        title: String,
        kind: Kind,
        store: MetaStore,
        onMoved: (Map<File, File>) -> Unit,
    ): Pair<File, Report>? {
        val l = report.lines.getOrNull(index) ?: return null
        val a = artist.trim()
        val t = title.trim()
        if (a.isEmpty() || t.isEmpty()) return null
        val f = l.path?.let(::File)?.takeIf { it.isFile } ?: return null
        val wanted = TargetName.base(a, t, kind)
        var file = f
        if (!TargetName.sameAs(f.nameWithoutExtension, wanted)) {
            when (val r = FileOps.rename(f, TargetName.free(f.parentFile!!, wanted, f.extension, emptySet()))) {
                is FileOpResult.Ok -> file = r.file
                else -> return null
            }
            onMoved(mapOf(f to file))
            store.remap(mapOf(f.path to file.path))
        }
        val wrote = TagFile.write(file, Tags(a, t, null, null, null), setOf(Field.ARTIST, Field.TITLE))
        // The owner's names: the credits stay when the names are the ones the song had, else they go (see ownedBy).
        store.put(file.path, store.get(file.path)?.withoutBorrowed().ownedBy(a, t).copy(titleChecked = true))
        val line = l.copy(
            to = file.name, status = LineStatus.RENAMED, source = Source.APP.name, path = file.path, choices = emptyList(),
            reason = if (wrote is ro.cristiancasapu.karaoke.library.tags.WriteResult.Ok) null else Reasons.TAGS_FAILED,
        )
        val lines = report.lines.toMutableList().also { it[index] = line }
        return file to report.copy(
            lines = lines,
            unsure = lines.count { it.status == LineStatus.UNSURE },
            renamed = lines.count { it.status != LineStatus.UNCHANGED && it.status != LineStatus.DEFERRED && it.to != null && it.to != it.from },
            tagFailures = lines.count { it.reason == Reasons.TAGS_FAILED },
        )
    }
}
