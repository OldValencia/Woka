//! Drawing, on one of the worker's threads. hayro's `RenderCache` holds `Rc`s and borrows the
//! `Pdf` it caches, so each thread keeps its own, paired with the document it borrows from in a
//! `self_cell` — the owner-and-borrow pair the compiler checks, where R111-101 used `unsafe`.

use crate::guarded;
use crate::store::Store;
use crate::wire::{BAD_REQUEST, PANIC};
use hayro::hayro_interpret::{InterpreterSettings, TransformExt};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::Affine;
use hayro::vello_cpu::color::palette::css::WHITE;
use hayro::vello_cpu::{PixmapMut, RasterizerSettings, RenderContext, Resources, TargetInit};
use hayro::{render_into, RenderCache, RenderSettings};
use self_cell::self_cell;
use std::collections::HashMap;
use std::sync::Arc;

/// The largest window one `RENDER` draws: 4096 × 4096, 64 MB. The client tiles anything larger.
pub const MAX_PIXELS: usize = 4096 * 4096;
pub const MAX_SCALE: f32 = 64.0;

/// The first byte of a `RENDER` reply: RGBA8, premultiplied, rows top-down. Another engine in this
/// worker may answer another format; the client reads this byte rather than assuming.
pub const RGBA8_PREMULTIPLIED: u8 = 0;

type Cache<'a> = RenderCache<'a>;

self_cell!(
    struct Cached {
        owner: Arc<Pdf>,

        #[not_covariant]
        dependent: Cache,
    }
);

/// One region of one page, as `RENDER` asks for it.
pub struct Region {
    pub page: u32,
    pub scale: f32,
    pub left: f32,
    pub top: f32,
    pub width: u16,
    pub height: u16,
}

/// One thread's caches, by `doc`. A cache for a document that was closed or replaced is dropped at
/// this thread's next render, so a closed document's memory comes back without a message to every
/// thread.
#[derive(Default)]
pub struct Renderer {
    caches: HashMap<u32, Cached>,
}

impl Renderer {
    /// The format byte, then the window's pixels on white paper.
    pub fn render(&mut self, store: &Store, doc: u32, region: &Region) -> Result<Vec<u8>, u8> {
        if !region.is_sane() {
            return Err(BAD_REQUEST);
        }
        let pdf = store.get(doc).ok_or(BAD_REQUEST)?;
        self.caches
            .retain(|held, cached| store.holds(*held, cached.borrow_owner()));
        let cached = self
            .caches
            .entry(doc)
            .or_insert_with(|| Cached::new(pdf, |_| RenderCache::new()));
        let drawn = guarded(|| cached.with_dependent(|pdf, cache| draw(pdf, cache, region)));
        if drawn == Err(PANIC) {
            // The cache may be half-written; the document itself is untouched and stays open.
            self.caches.remove(&doc);
        }
        store.rendered(doc, region.page);
        drawn
    }
}

impl Region {
    fn is_sane(&self) -> bool {
        let pixels = self.width as usize * self.height as usize;
        self.scale.is_finite()
            && self.scale > 0.0
            && self.scale <= MAX_SCALE
            && self.left.is_finite()
            && self.top.is_finite()
            && pixels > 0
            && pixels <= MAX_PIXELS
    }
}

fn draw<'a>(pdf: &'a Arc<Pdf>, cache: &Cache<'a>, region: &Region) -> Result<Vec<u8>, u8> {
    let page = pdf.pages().get(region.page as usize).ok_or(BAD_REQUEST)?;
    let transform = Affine::translate((-region.left as f64, -region.top as f64))
        * Affine::scale(region.scale as f64)
        * page.initial_transform(true).to_kurbo();
    let mut context = RenderContext::new(region.width, region.height);
    render_into(
        page,
        cache,
        &InterpreterSettings::default(),
        &RenderSettings::default(),
        &mut context,
        transform,
    );
    context.flush();
    let pixels = region.width as usize * region.height as usize;
    let mut reply = vec![0u8; 1 + pixels * 4];
    reply[0] = RGBA8_PREMULTIPLIED;
    let target = PixmapMut::new(region.width, region.height, &mut reply[1..]).ok_or(BAD_REQUEST)?;
    let raster = RasterizerSettings {
        target_init: TargetInit::Clear(WHITE),
        ..Default::default()
    };
    context.render_with(target, &mut Resources::default(), raster);
    Ok(reply)
}
