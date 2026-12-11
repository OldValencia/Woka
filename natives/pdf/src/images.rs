//! Where a page draws its pictures, for night reading (R111-132): the viewer darkens the page and
//! draws these rectangles again as they are. A raster image is a picture, a scan's page included;
//! a stencil mask is one-bit ink in the fill colour, and darkens like text. Each rectangle is the
//! image's own, cut by the clip it is drawn under, so a cropped photo keeps only what shows.

use crate::guarded;
use crate::store::Store;
use crate::wire::BAD_REQUEST;
use hayro::hayro_interpret::font::GlyphRun;
use hayro::hayro_interpret::{
    interpret_page, BlendMode, ClipPath, Context, Device, DrawMode, DrawProps, Image,
    ImageDrawProps, InterpreterCache, InterpreterSettings, SoftMask, TransformExt,
};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::{BezPath, Rect, Shape};

/// The most rectangles a page answers; past them the rest darken with the page.
pub const MAX_PICTURES: u32 = 4096;

/// `u32 n` rectangles, each `f32 left top right bottom` in the page's points, y down, rotation
/// applied (`README.md`, `IMAGES`).
pub fn page_images(store: &Store, doc: u32, page: u32) -> Result<Vec<u8>, u8> {
    let pdf = store.get(doc).ok_or(BAD_REQUEST)?;
    guarded(|| read(&pdf, page))
}

fn read(pdf: &Pdf, index: u32) -> Result<Vec<u8>, u8> {
    let page = pdf.pages().get(index as usize).ok_or(BAD_REQUEST)?;
    let (width, height) = page.render_dimensions();
    let whole = Rect::new(0.0, 0.0, width as f64, height as f64);
    let cache = InterpreterCache::new();
    let mut context = Context::new(
        page.initial_transform(true).to_kurbo(),
        whole,
        &cache,
        page.xref(),
        InterpreterSettings::default(),
    );
    let mut pictures = Pictures {
        clips: vec![whole],
        count: 0,
        body: Vec::new(),
    };
    interpret_page(page, &mut context, &mut pictures);
    Ok(pictures.reply())
}

struct Pictures {
    /// The visible area under each clip pushed: the page, then each clip cut by the one before.
    clips: Vec<Rect>,
    count: u32,
    body: Vec<u8>,
}

impl Pictures {
    fn visible(&self) -> Rect {
        *self.clips.last().expect("the page is always at the bottom")
    }

    fn keep(&mut self, area: Rect) {
        if self.count == MAX_PICTURES || area.width() <= 0.0 || area.height() <= 0.0 {
            return;
        }
        self.count += 1;
        for side in [area.x0, area.y0, area.x1, area.y1] {
            self.body.extend((side as f32).to_le_bytes());
        }
    }

    fn reply(self) -> Vec<u8> {
        let mut reply = self.count.to_le_bytes().to_vec();
        reply.extend(self.body);
        reply
    }
}

impl<'a> Device<'a> for Pictures {
    fn draw_path(&mut self, _: &BezPath, _: DrawProps<'a>, _: &DrawMode) {}

    fn push_clip_path(&mut self, clip: &ClipPath) {
        let cut = self.visible().intersect(clip.path.bounding_box());
        self.clips.push(cut);
    }

    fn push_transparency_group(
        &mut self,
        _: f32,
        _: Option<SoftMask<'a>>,
        _: BlendMode,
        _: bool,
        _: bool,
    ) {
    }

    fn draw_glyph_run(&mut self, _: &GlyphRun<'_, 'a>, _: DrawProps<'a>, _: &DrawMode) {}

    fn draw_image(&mut self, image: Image<'a, '_>, props: ImageDrawProps<'a>) {
        if let Image::Stencil(_) = image {
            return;
        }
        // The transform takes the image's pixels, width × height, onto the page.
        let pixels = Rect::new(0.0, 0.0, image.width() as f64, image.height() as f64);
        let drawn = props.transform.transform_rect_bbox(pixels);
        self.keep(drawn.intersect(self.visible()));
    }

    fn pop_clip(&mut self) {
        // The page itself is never popped: an unbalanced pop leaves it.
        if self.clips.len() > 1 {
            self.clips.pop();
        }
    }

    fn pop_transparency_group(&mut self) {}
}
