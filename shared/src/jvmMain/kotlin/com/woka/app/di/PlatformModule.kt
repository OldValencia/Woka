package com.woka.app.di

import com.woka.core.data.HdrView
import com.woka.core.data.SettingsRepository
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.core.system.BundledNatives
import com.woka.feature.editor.di.editorModule
import com.woka.feature.viewer.pdf.PdfEngine
import com.woka.feature.viewer.pdf.PdfWorkerProcess
import com.woka.feature.viewer.pdf.WorkerPdfEngine
import org.koin.dsl.module
import org.koin.dsl.onClose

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
    // program then fails the PDF that asked, as `PdfFailure.Unavailable`, and nothing else.
    single<PdfEngine> {
        WorkerPdfEngine(PdfWorkerProcess { listOf(BundledNatives.executable("woka_pdf").absolutePath) })
    } onClose { engine -> (engine as? WorkerPdfEngine)?.close() }
}
