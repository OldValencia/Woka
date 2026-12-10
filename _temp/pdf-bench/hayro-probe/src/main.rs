//! Probes hayro for the reader seam (R111-003).
//! pw <file> [password]       open and report the error kind
//! text <file> <page>          text from glyph runs, in drawing order, one line per baseline
//! tile <file> <page> <scale>  a 512 px region against the same region of a full render
//! outline <file>              outline entries and link annotations, read through raw dictionaries
//! mem <file> <every>          resident memory while rendering every page, cache renewed every N pages (0: never)
//! par <threads> <pages> <files...>  render the first pages of every file on N threads
use hayro::hayro_interpret::font::GlyphRun;
use hayro::hayro_interpret::hayro_cmap::BfString;
use hayro::hayro_interpret::TransformExt;
use hayro::hayro_interpret::{
    interpret_page, BlendMode, ClipPath, Context, Device, DrawMode, DrawProps, Image,
    ImageDrawProps, InterpreterCache, InterpreterSettings, SoftMask,
};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::{Affine, BezPath, Point, Rect};
use hayro::vello_cpu::color::palette::css::WHITE;
use hayro::vello_cpu::{Pixmap, RasterizerSettings, RenderContext, Resources, TargetInit};
use hayro::{render, render_into, PixmapSettings, RenderCache, RenderSettings};
use std::sync::Arc;
use std::time::Instant;

const _: () = {
    const fn shared<T: Send + Sync>() {}
    shared::<Pdf>();
};

fn open(path: &str, password: &str) -> Result<Pdf, String> {
    let data = std::fs::read(path).map_err(|e| e.to_string())?;
    Pdf::new_with_password(Arc::new(data), password).map_err(|e| format!("{:?}", e))
}

fn main() {
    let a: Vec<String> = std::env::args().collect();
    match a[1].as_str() {
        "pw" => match open(&a[2], a.get(3).map(|s| s.as_str()).unwrap_or("")) {
            Ok(pdf) => {
                let page = &pdf.pages()[0];
                let px = render(page, &RenderCache::new(), &InterpreterSettings::default(),
                    &RenderSettings::default(), &PixmapSettings { x_scale: 1.0, y_scale: 1.0, bg_color: WHITE });
                let ink = px.data_as_u8_slice().chunks(4).filter(|p| p[0] < 128).count();
                println!("opened\tpages={}\tdark_px={}", pdf.pages().len(), ink)
            }
            Err(e) => println!("failed\t{}", e),
        },
        "text" => text(&a[2], a[3].parse().unwrap()),
        "tile" => tile(&a[2], a[3].parse().unwrap(), a[4].parse().unwrap()),
        "outline" => outline(&a[2]),
        "mem" => mem(&a[2], a[3].parse().unwrap()),
        "reopen" => reopen(&a[2], a[3].parse().unwrap()),
        "par" => par(a[2].parse().unwrap(), a[3].parse().unwrap(), &a[4..]),
        _ => panic!("unknown command"),
    }
}

struct TextDevice {
    lines: Vec<(f64, String)>,
}

impl<'a> Device<'a> for TextDevice {
    fn draw_path(&mut self, _: &BezPath, _: DrawProps<'a>, _: &DrawMode) {}
    fn push_clip_path(&mut self, _: &ClipPath) {}
    fn push_transparency_group(&mut self, _: f32, _: Option<SoftMask<'a>>, _: BlendMode, _: bool, _: bool) {}
    fn draw_glyph_run(&mut self, run: &GlyphRun<'_, 'a>, props: DrawProps<'a>, _: &DrawMode) {
        for glyph in run.glyphs() {
            let origin = (props.transform * glyph.transform()) * Point::ORIGIN;
            let text = match glyph.as_unicode() {
                Some(BfString::Char(c)) => c.to_string(),
                Some(BfString::String(s)) => s,
                None => "\u{FFFD}".to_string(),
            };
            match self.lines.last_mut() {
                Some((y, line)) if (*y - origin.y).abs() < 2.0 => line.push_str(&text),
                _ => self.lines.push((origin.y, text)),
            }
        }
    }
    fn draw_image(&mut self, _: Image<'a, '_>, _: ImageDrawProps<'a>) {}
    fn pop_clip(&mut self) {}
    fn pop_transparency_group(&mut self) {}
}

fn text(path: &str, index: usize) {
    let pdf = open(path, "").unwrap();
    let page = &pdf.pages()[index];
    let cache = InterpreterCache::new();
    let (w, h) = page.render_dimensions();
    let target = Rect::new(0.0, 0.0, w as f64, h as f64);
    let transform = page.initial_transform(true).to_kurbo();
    let mut ctx = Context::new(transform, target, &cache, page.xref(), InterpreterSettings::default());
    let mut device = TextDevice { lines: Vec::new() };
    interpret_page(page, &mut ctx, &mut device);
    for (_, line) in device.lines {
        println!("{}", line);
    }
}

fn raster(ctx: &mut RenderContext) -> Pixmap {
    ctx.flush();
    let mut pixmap = Pixmap::new(ctx.width(), ctx.height());
    let settings = RasterizerSettings { target_init: TargetInit::Clear(WHITE), ..Default::default() };
    ctx.render_with(&mut pixmap, &mut Resources::default(), settings);
    pixmap
}

fn tile(path: &str, index: usize, scale: f64) {
    let pdf = open(path, "").unwrap();
    let page = &pdf.pages()[index];
    let cache = RenderCache::new();
    let (settings, rs) = (InterpreterSettings::default(), RenderSettings::default());
    let base = Affine::scale(scale) * page.initial_transform(true).to_kurbo();
    let (w, h) = page.render_dimensions();
    let t = Instant::now();
    let mut full = RenderContext::new((w as f64 * scale) as u16, (h as f64 * scale) as u16);
    render_into(page, &cache, &settings, &rs, &mut full, base);
    let full = raster(&mut full);
    let full_ms = t.elapsed().as_secs_f64() * 1e3;
    let (x0, y0, side) = (full.width() as u32 / 3, full.height() as u32 / 3, 512u32);
    let t = Instant::now();
    let mut part = RenderContext::new(side as u16, side as u16);
    render_into(page, &cache, &settings, &rs, &mut part, Affine::translate((-(x0 as f64), -(y0 as f64))) * base);
    let part = raster(&mut part);
    let tile_ms = t.elapsed().as_secs_f64() * 1e3;
    let (mut diff, mut max) = (0u64, 0u8);
    for y in 0..side {
        for x in 0..side {
            let p = full.data_as_u8_slice();
            let i = (((y0 + y) * full.width() as u32 + x0 + x) * 4) as usize;
            let j = ((y * side + x) * 4) as usize;
            for c in 0..3 {
                let d = p[i + c].abs_diff(part.data_as_u8_slice()[j + c]);
                if d > 2 { diff += 1; }
                max = max.max(d);
            }
        }
    }
    if let Ok(dir) = std::env::var("TILE_DUMP") {
        let mut crop = Pixmap::new(side as u16, side as u16);
        for y in 0..side {
            for x in 0..side {
                crop.set_pixel(x as u16, y as u16, full.sample((x0 + x) as u16, (y0 + y) as u16));
            }
        }
        std::fs::write(format!("{}/full.png", dir), crop.into_png().unwrap()).unwrap();
        std::fs::write(format!("{}/tile.png", dir), part.clone().into_png().unwrap()).unwrap();
    }
    println!("full\t{}x{}\t{:.0} ms\ttile 512\t{:.0} ms\tchannels >2 off\t{}\tmax\t{}",
        full.width(), full.height(), full_ms, tile_ms, diff, max);
}

fn par(threads: usize, pages: usize, files: &[String]) {
    let t = Instant::now();
    let next = std::sync::atomic::AtomicUsize::new(0);
    std::thread::scope(|s| {
        for _ in 0..threads {
            s.spawn(|| loop {
                let i = next.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
                let Some(path) = files.get(i) else { break };
                let Ok(pdf) = open(path, "") else { continue };
                let cache = RenderCache::new();
                let px = PixmapSettings { x_scale: 2.0, y_scale: 2.0, bg_color: WHITE };
                for page in pdf.pages().iter().take(pages) {
                    render(page, &cache, &InterpreterSettings::default(), &RenderSettings::default(), &px);
                }
            });
        }
    });
    println!("threads\t{}\twall_ms\t{:.0}", threads, t.elapsed().as_secs_f64() * 1e3);
}

fn outline(path: &str) {
    use hayro::hayro_syntax::object::{Array, Dict, Name, String as PdfString};
    let pdf = open(path, "").unwrap();
    let root: Dict = pdf.xref().get(pdf.xref().root_id()).unwrap();
    let mut stack: Vec<Dict> = root.get::<Dict>(b"Outlines").and_then(|o| o.get::<Dict>(b"First")).into_iter().collect();
    let (mut entries, mut shown) = (0, Vec::new());
    while let Some(item) = stack.pop() {
        entries += 1;
        if shown.len() < 4 {
            if let Some(title) = item.get::<PdfString>(b"Title") {
                shown.push(std::string::String::from_utf8_lossy(title.as_bytes()).into_owned());
            }
        }
        if let Some(next) = item.get::<Dict>(b"Next") { stack.push(next); }
        if let Some(first) = item.get::<Dict>(b"First") { stack.push(first); }
    }
    let (mut links, mut uris) = (0, 0);
    for page in pdf.pages().iter() {
        let Some(annots) = page.raw().get::<Array>(b"Annots") else { continue };
        for annot in annots.iter::<Dict>() {
            if annot.get::<Name>(b"Subtype").is_some_and(|n| n.as_str() == "Link") {
                links += 1;
                if annot.get::<Dict>(b"A").and_then(|a| a.get::<PdfString>(b"URI")).is_some() { uris += 1; }
            }
        }
    }
    println!("outline entries\t{}\tfirst\t{:?}\tlinks\t{}\turi\t{}", entries, shown, links, uris);
}

fn rss_mb() -> f64 {
    let status = std::fs::read_to_string("/proc/self/status").unwrap();
    let line = status.lines().find(|l| l.starts_with("VmRSS:")).unwrap();
    line.split_whitespace().nth(1).unwrap().parse::<f64>().unwrap() / 1024.0
}

fn mem(path: &str, every: usize) {
    let pdf = open(path, "").unwrap();
    let px = PixmapSettings { x_scale: 2.0, y_scale: 2.0, bg_color: WHITE };
    let settings = InterpreterSettings::default();
    let mut cache = RenderCache::new();
    let t = Instant::now();
    for (i, page) in pdf.pages().iter().enumerate() {
        if every > 0 && i > 0 && i % every == 0 {
            cache = RenderCache::new();
        }
        drop(render(page, &cache, &settings, &RenderSettings::default(), &px));
        if i % 150 == 0 || i + 1 == pdf.pages().len() {
            println!("page\t{}\trss_mb\t{:.0}", i, rss_mb());
        }
    }
    println!("every\t{}\twall_ms\t{:.0}", every, t.elapsed().as_secs_f64() * 1e3);
}

fn reopen(path: &str, every: usize) {
    let count = open(path, "").unwrap().pages().len();
    let px = PixmapSettings { x_scale: 2.0, y_scale: 2.0, bg_color: WHITE };
    let settings = InterpreterSettings::default();
    let mut start = 0;
    while start < count {
        let pdf = open(path, "").unwrap();
        let cache = RenderCache::new();
        for page in pdf.pages().iter().skip(start).take(every) {
            drop(render(page, &cache, &settings, &RenderSettings::default(), &px));
        }
        start += every;
        if start % 150 == 0 || start >= count {
            println!("page\t{}\trss_mb\t{:.0}", start, rss_mb());
        }
    }
}
