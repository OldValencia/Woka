package com.woka.feature.editor.engine.video.render

import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.ExportFormat
import com.woka.feature.editor.core.ExportFormats
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.chapterFrameMs
import com.woka.feature.editor.tools.trim.chaptersOf
import com.woka.feature.editor.tools.trim.onResult
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * What a render is told beyond the edit (R110-004): the file's own chapters, on the whole-file
 * clip, which the document's marks override; and the container the export dialog picked for an
 * AVI with chapters, or null for `renderExtension`'s answer.
 */
internal class RenderChoices(val embedded: List<ChapterMark> = emptyList(), val container: String? = null)

/**
 * The Format group for an AVI with chapters (R110-004), which AVI cannot hold: MKV first, as it
 * takes any stream an AVI does; MP4 only where [mp4] says its codecs copy; AVI, without them.
 */
internal fun aviFormats(mp4: Boolean): ExportFormats {
    val keeps = "Keeps the chapters. Video and sound are copied as they are."
    val mkv = ExportFormat("mkv", "MKV", keeps)
    val avi = ExportFormat("avi", "AVI", "AVI cannot hold chapters, so this copy has none.")
    val choices = listOfNotNull(mkv, ExportFormat("mp4", "MP4", keeps).takeIf { mp4 }, avi)
    return ExportFormats(choices, "A resized video is encoded to MP4, which keeps the chapters.")
}

/** The chapters a render of [document], cut into [clips], carries — on the result. */
internal fun renderChapters(document: EditDocument, embedded: List<ChapterMark>, clips: List<TrimClip>, fps: Double?): List<ChapterRange> =
    chaptersOf(TrimTool.chaptersIn(document), embedded, clips).onResult(clips, chapterFrameMs(fps))

/**
 * The muxers a render writes chapters into (R110-004): `m4v` is written by `mp4`'s. AVI holds
 * none; everything the encode path does not keep comes out as `mp4`, which does.
 */
private val CHAPTER_KEEPS = setOf("mp4", "mov", "matroska", "webm")

/** [chapters] where muxer [format] holds them, none where it does not. */
internal fun chaptersFor(format: String, chapters: List<ChapterRange>): List<ChapterRange> =
    if (format in CHAPTER_KEEPS) chapters else emptyList()

/**
 * Writes [chapters] into the finished encoded render [file] of muxer [format] (R110-004): a
 * second pass that copies every packet as it is into a new file whose context holds the
 * chapters before its header, then takes [file]'s place.
 *
 * **A pass of its own because the recorder has no door for them**: `FFmpegFrameRecorder` keeps
 * its output context private and writes the header inside `start()`, so the encode path cannot
 * add a chapter before the muxer reads them; a copy is written by `CopyMuxer`, which can.
 * Nothing without chapters or into a muxer that holds none. A cancel leaves [file] as it was,
 * for the caller to delete. Throws on a failure.
 */
internal fun writeChapters(file: File, format: String, chapters: List<ChapterRange>, alive: () -> Boolean) {
    if (chaptersFor(format, chapters).isEmpty() || !alive()) return
    val remuxed = File(file.parentFile, "${file.name}.chapters").also { it.deleteOnExit() }
    try {
        val written = remux(file, remuxed, format, chapters, alive)
        if (written) Files.move(remuxed.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    } finally {
        remuxed.delete()
    }
}
