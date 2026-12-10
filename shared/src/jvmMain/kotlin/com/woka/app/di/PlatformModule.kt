package com.woka.app.di

import com.woka.core.data.HdrView
import com.woka.core.data.SettingsRepository
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.core.data.WokaStorage
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfEngine
import com.woka.core.pdf.worker.PdfScheduler
import com.woka.core.pdf.worker.PdfWorkerLog
import com.woka.core.pdf.worker.WorkerPdfEngine
import com.woka.core.system.BundledNatives
import com.woka.feature.editor.di.editorModule
import com.woka.feature.viewer.document.PageBitmaps
import org.koin.dsl.module
import org.koin.dsl.onClose
import java.io.File

/**
 * `editorModule` is composed here rather than listed in `initKoin`, because
 * `initKoin` lives in `commonMain` and cannot name a JVM symbol.
 */
actual val platformModule = module {
    includes(editorModule)
    // Installing here rather than in a module of its own, for the reason `EditorModule`
    // installs `AppliedStillEdits` beside what it wraps: the decode path reads the mode
    // from a holder because it resolves nothing from Koin, and the holder's one source is
    // this repository. A supplier, so nothing observes the flow and pushes (ME-119).
    single<SettingsRepository> {
        SettingsRepositoryImpl().also { repo ->
            HdrView.install { repo.settings.value.hdrViewMode }
        }
    }
    // The PDF worker (R111-101) is found when it is first needed, not when Koin starts: a missing
    // program then fails the PDF that asked, as `PdfFailure.Unavailable`, and nothing else. Its
    // stderr goes to `woka_pdf.log` beside the settings, so a crash leaves its message (R111-122).
    single<PdfEngine> {
        val scheduler = PdfScheduler(
            command = { listOf(BundledNatives.executable("woka_pdf").absolutePath) },
            log = PdfWorkerLog(File(WokaStorage.root, "woka_pdf.log"))
        )
        WorkerPdfEngine(scheduler)
    } onClose { engine -> engine?.close() }
    // The documents the grid and the viewer draw from, opened once per file (R111-119).
    single { PdfDocumentCache(get()) }
    single { PageBitmaps(get()) }
}
