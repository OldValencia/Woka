package com.woka.probe

import java.io.File
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * R111-001 (`docs/features/implemented/release-1.1.1/foundation/tickets/R111-001-pdf-engine-spike.md`): PDFBox
 * against PDFium on real documents. **It reports, it does not assert.**
 *
 * Driven by environment variables, because the corpus is the author's own files and never enters
 * the repo; without `WOKA_PDF_CORPUS` it does nothing, so `agentTest` passes it by.
 * - `WOKA_PDF_CORPUS` — folders or files, `;`-separated. Labelled `d01`… in the output; the
 *   label → name map goes to `labels.txt` in the output folder only.
 * - `WOKA_PDF_OUT` — where the report, the page PNGs and the fixtures go.
 * - `WOKA_PDFIUM_DLL` — the PDFium library: `pdfium.dll`, `libpdfium.so` or `libpdfium.dylib`;
 *   PDFium is skipped without it.
 * - `WOKA_PDF_ENGINES` — `pdfbox`, `pdfium` or both (default), for memory measured per engine.
 * - `WOKA_PDFBOX_FONTCACHE` — an empty folder measures PDFBox's first-use font scan.
 *
 *     ./gradlew.bat :shared:probeTest --tests "com.woka.probe.PdfEngineProbe"
 */
class PdfEngineProbe {

    @Test
    fun measure() {
        val corpus = System.getenv("WOKA_PDF_CORPUS") ?: return
        val out = File(System.getenv("WOKA_PDF_OUT") ?: error("WOKA_PDF_OUT is required"))
        System.getenv("WOKA_PDFBOX_FONTCACHE")?.let { System.setProperty("pdfbox.fontcache", it) }
        val engines = engines()
        val fixtures = PdfProbeFixtures.generate(File(out, "fixtures"))
        engines.forEach { it.measure(fixtures.first().file, null, 4, through = false) }
        val documents = documents(corpus, out) + fixtures
        val report = StringBuilder()
        report.appendLine("PDFBox first font lookup: ${PdfProbeFixtures.fontScanMs} ms")
        val rows = mutableListOf<List<String>>()
        val comparisons = mutableListOf<List<String>>()
        for (document in documents) {
            val reports = engines.map { it.measure(document.file, document.password, 20, through = true) }
            reports.forEach { rows += row(document.label, it) }
            savePages(out, document.label, reports)
            if (reports.size == 2) comparisons += compare(document.label, reports[0], reports[1])
        }
        report.appendLine(renderTable(ROW_HEADERS, rows))
        report.appendLine()
        report.appendLine(renderTable(listOf("doc", "text agreement", "page 1 differs", "last page differs"), comparisons))
        val (workingSet, peak) = workingSetMb()
        val runtime = Runtime.getRuntime()
        val heap = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        report.appendLine("\nEngines: ${engines.joinToString { it.name }}. Working set $workingSet MB, peak $peak MB, heap used $heap MB")
        File(out, "report.md").writeText(report.toString())
        println(report)
    }

    private fun engines(): List<ProbeEngine> {
        val wanted = (System.getenv("WOKA_PDF_ENGINES") ?: "pdfbox,pdfium").lowercase()
        val pdfium = System.getenv("WOKA_PDFIUM_DLL")
            ?.takeIf { "pdfium" in wanted }
            ?.let { PdfiumProbeEngine(PdfiumProbeBinding(Path.of(it))) }
        return listOfNotNull(PdfBoxProbeEngine.takeIf { "pdfbox" in wanted }, pdfium)
    }

    private fun documents(corpus: String, out: File): List<ProbeFixture> {
        val files = corpus.split(';')
            .map { File(it.trim()) }
            .flatMap { if (it.isDirectory) it.listFiles().orEmpty().toList() else listOf(it) }
            .filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
        val labelled = files.mapIndexed { index, file -> ProbeFixture(file, null, "d%02d".format(index + 1)) }
        out.mkdirs()
        File(out, "labels.txt").writeText(labelled.joinToString("\n") { "${it.label}\t${it.file.name}" })
        return labelled
    }

    private fun row(label: String, report: EngineReport): List<String> {
        val times = report.renderMs
        return listOf(
            label,
            report.pages.toString(),
            report.engine,
            report.openMs.toString(),
            times.firstOrNull()?.toString() ?: "—",
            if (times.isEmpty()) "—" else times.average().toInt().toString(),
            times.maxOrNull()?.toString() ?: "—",
            report.thumbMs.toString(),
            report.throughMs?.toString() ?: "—",
            report.textMs.toString(),
            report.text.count { !it.isWhitespace() }.toString(),
            polishLetters(report.text).toString(),
            report.links.toString(),
            report.outline.toString(),
            report.failure?.replace('|', '/')?.take(80) ?: ""
        )
    }

    private fun compare(label: String, a: EngineReport, b: EngineReport): List<String> = listOf(
        label,
        textAgreement(a.text, b.text),
        pixelsDiffering(a.firstPage, b.firstPage),
        pixelsDiffering(a.lastPage, b.lastPage)
    )

    private fun savePages(out: File, label: String, reports: List<EngineReport>) {
        val folder = File(out, "png").apply { mkdirs() }
        val name = label.replace(Regex("[^A-Za-z0-9-]"), "_")
        for (report in reports) {
            report.firstPage?.let { ImageIO.write(it, "png", File(folder, "$name-${report.engine}-first.png")) }
            report.lastPage?.let { ImageIO.write(it, "png", File(folder, "$name-${report.engine}-last.png")) }
        }
    }

    private companion object {
        val ROW_HEADERS = listOf(
            "doc", "pages", "engine", "open", "p1", "mean", "max", "thumb", "all thumbs",
            "text", "chars", "pl", "links", "outline", "failure"
        )
    }
}
