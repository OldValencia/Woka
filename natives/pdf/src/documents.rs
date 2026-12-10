//! The documents the worker holds open, keyed by the caller's `doc` number.

use crate::wire::{BAD_REQUEST, INVALID, IO, PANIC, PASSWORD};
use hayro::hayro_interpret::{InterpreterSettings, TransformExt};
use hayro::hayro_syntax::{LoadPdfError, Pdf};
use hayro::kurbo::Affine;
use hayro::vello_cpu::color::palette::css::WHITE;
use hayro::vello_cpu::{PixmapMut, RasterizerSettings, RenderContext, Resources, TargetInit};
use hayro::{render_into, RenderCache, RenderSettings};
use std::collections::HashMap;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::Arc;

/// The largest window one `RENDER` draws: 4096 × 4096, 64 MB. The client tiles anything larger.
pub const MAX_PIXELS: usize = 4096 * 4096;
pub const MAX_SCALE: f32 = 64.0;

/// A `Pdf` and the cache that borrows it. The cache is declared, and so dropped, first; the
/// `Pdf` lives on the heap behind a pointer that nothing else holds, so the borrow is sound for
/// as long as this value lives (the R111-003 shim's layout).
struct Open {
    cache: RenderCache<'static>,
    pdf: *mut Pdf,
}

impl Drop for Open {
    fn drop(&mut self) {
        self.cache = RenderCache::new();
        drop(unsafe { Box::from_raw(self.pdf) });
    }
}

#[derive(Default)]
pub struct Documents {
    open: HashMap<u32, Open>,
}

impl Documents {
    /// Opens `path` as `doc`, replacing what `doc` held; answers each page's size in points,
    /// rotation applied, as the viewer lays the pages out.
    pub fn open(&mut self, doc: u32, path: &str, password: &str) -> Result<Vec<(f32, f32)>, u8> {
        self.open.remove(&doc);
        let bytes = std::fs::read(path).map_err(|_| IO)?;
        let loaded = guarded(|| match Pdf::new_with_password(Arc::new(bytes), password) {
            Ok(pdf) => Ok(pdf),
            Err(LoadPdfError::Decryption(_)) => Err(PASSWORD),
            Err(LoadPdfError::Invalid) => Err(INVALID),
        })?;
        let pdf = Box::into_raw(Box::new(loaded));
        let sizes = guarded(|| {
            Ok(unsafe { &*pdf }
                .pages()
                .iter()
                .map(|p| p.render_dimensions())
                .collect())
        });
        let entry = Open {
            cache: RenderCache::new(),
            pdf,
        };
        if sizes.is_ok() {
            self.open.insert(doc, entry);
        }
        sizes
    }

    /// The `width` × `height` window at (`left`, `top`) of `page` drawn at `scale` pixels per
    /// point: premultiplied RGBA8, rows top-down, on white paper.
    #[allow(clippy::too_many_arguments)]
    pub fn render(
        &mut self,
        doc: u32,
        page: u32,
        scale: f32,
        left: f32,
        top: f32,
        width: u16,
        height: u16,
    ) -> Result<Vec<u8>, u8> {
        let pixels = width as usize * height as usize;
        let sane = scale.is_finite()
            && scale > 0.0
            && scale <= MAX_SCALE
            && left.is_finite()
            && top.is_finite();
        if !sane || pixels == 0 || pixels > MAX_PIXELS {
            return Err(BAD_REQUEST);
        }
        let open = self.open.get(&doc).ok_or(BAD_REQUEST)?;
        let pdf: &'static Pdf = unsafe { &*open.pdf };
        let drawn = guarded(|| {
            let page = pdf.pages().get(page as usize).ok_or(BAD_REQUEST)?;
            let transform = Affine::translate((-left as f64, -top as f64))
                * Affine::scale(scale as f64)
                * page.initial_transform(true).to_kurbo();
            let mut context = RenderContext::new(width, height);
            render_into(
                page,
                &open.cache,
                &InterpreterSettings::default(),
                &RenderSettings::default(),
                &mut context,
                transform,
            );
            context.flush();
            let mut buffer = vec![0u8; pixels * 4];
            let target = PixmapMut::new(width, height, &mut buffer).ok_or(BAD_REQUEST)?;
            let raster = RasterizerSettings {
                target_init: TargetInit::Clear(WHITE),
                ..Default::default()
            };
            context.render_with(target, &mut Resources::default(), raster);
            Ok(buffer)
        });
        if drawn == Err(PANIC) {
            // Its cache may be half-written; the client opens it again if it wants it.
            self.open.remove(&doc);
        }
        drawn
    }

    pub fn close(&mut self, doc: u32) {
        self.open.remove(&doc);
    }
}

/// hayro's own failures are panics; one becomes `PANIC` here instead of ending the worker.
fn guarded<T>(body: impl FnOnce() -> Result<T, u8>) -> Result<T, u8> {
    catch_unwind(AssertUnwindSafe(body)).unwrap_or(Err(PANIC))
}
