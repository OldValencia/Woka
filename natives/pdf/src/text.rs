//! A page's text for find and selection (R111-103): each glyph's Unicode and its box, in drawing
//! order, as R111-003's probe read them. The interpreter hands every glyph to a `Device`, invisible
//! ones too (render mode 3, the text layer of an OCR'd scan); this one keeps the text and the box
//! and draws nothing.

use crate::guarded;
use crate::store::Store;
use crate::wire::BAD_REQUEST;
use hayro::hayro_interpret::font::{Glyph, GlyphRun};
use hayro::hayro_interpret::hayro_cmap::BfString;
use hayro::hayro_interpret::{
    interpret_page, BlendMode, ClipPath, Context, Device, DrawMode, DrawProps, Image,
    ImageDrawProps, InterpreterCache, InterpreterSettings, SoftMask, TransformExt,
};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::{BezPath, Point, Rect};

/// A glyph's em square in glyph space, units per em 1000: from the baseline's descent to its ascent.
const DESCENT: f64 = -200.0;
const ASCENT: f64 = 800.0;

/// An advance for a glyph whose font gives none: half an em.
const NO_ADVANCE: f64 = 500.0;

/// `u32 n` glyphs, each `u32 n` + UTF-8 text and `f32 left top right bottom` in the page's points,
/// y down, rotation applied (`README.md`, `TEXT`).
pub fn page_text(store: &Store, doc: u32, page: u32) -> Result<Vec<u8>, u8> {
    let pdf = store.get(doc).ok_or(BAD_REQUEST)?;
    guarded(|| read(&pdf, page))
}

fn read(pdf: &Pdf, index: u32) -> Result<Vec<u8>, u8> {
    let page = pdf.pages().get(index as usize).ok_or(BAD_REQUEST)?;
    let (width, height) = page.render_dimensions();
    let cache = InterpreterCache::new();
    let mut context = Context::new(
        page.initial_transform(true).to_kurbo(),
        Rect::new(0.0, 0.0, width as f64, height as f64),
        &cache,
        page.xref(),
        InterpreterSettings::default(),
    );
    let mut glyphs = Glyphs::default();
    interpret_page(page, &mut context, &mut glyphs);
    Ok(glyphs.reply())
}

#[derive(Default)]
struct Glyphs {
    count: u32,
    body: Vec<u8>,
}

impl Glyphs {
    fn keep(&mut self, text: &str, bounds: Rect) {
        self.count += 1;
        self.body.extend((text.len() as u32).to_le_bytes());
        self.body.extend(text.as_bytes());
        for side in [bounds.x0, bounds.y0, bounds.x1, bounds.y1] {
            self.body.extend((side as f32).to_le_bytes());
        }
    }

    fn reply(self) -> Vec<u8> {
        let mut reply = self.count.to_le_bytes().to_vec();
        reply.extend(self.body);
        reply
    }
}

impl<'a> Device<'a> for Glyphs {
    fn draw_path(&mut self, _: &BezPath, _: DrawProps<'a>, _: &DrawMode) {}
    fn push_clip_path(&mut self, _: &ClipPath) {}
    fn push_transparency_group(
        &mut self,
        _: f32,
        _: Option<SoftMask<'a>>,
        _: BlendMode,
        _: bool,
        _: bool,
    ) {
    }

    fn draw_glyph_run(&mut self, run: &GlyphRun<'_, 'a>, props: DrawProps<'a>, _: &DrawMode) {
        for glyph in run.glyphs() {
            // A glyph without Unicode cannot be found or copied: it is left out.
            let text = match glyph.as_unicode() {
                Some(BfString::Char(c)) => c.to_string(),
                Some(BfString::String(s)) => s,
                None => continue,
            };
            let advance = match &**glyph {
                Glyph::Outline(outline) => outline.advance_width(),
                Glyph::Type3(type3) => type3.advance_width(),
            };
            let advance = advance.map_or(NO_ADVANCE, f64::from);
            let place = props.transform * glyph.transform();
            let corners = [
                (0.0, DESCENT),
                (advance, DESCENT),
                (advance, ASCENT),
                (0.0, ASCENT),
            ]
            .map(|(x, y)| place * Point::new(x, y));
            let bounds = corners
                .iter()
                .skip(1)
                .fold(Rect::from_points(corners[0], corners[0]), |sum, corner| {
                    sum.union_pt(*corner)
                });
            self.keep(&text, bounds);
        }
    }

    fn draw_image(&mut self, _: Image<'a, '_>, _: ImageDrawProps<'a>) {}
    fn pop_clip(&mut self) {}
    fn pop_transparency_group(&mut self) {}
}
