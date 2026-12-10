//! Renders the first pages of a PDF with hayro at 144 DPI and prints timings as TSV.
//! Usage: hayro-bench <file.pdf> <max pages> [first-page.png]
use hayro::hayro_interpret::InterpreterSettings;
use hayro::hayro_syntax::Pdf;
use hayro::vello_cpu::color::palette::css::WHITE;
use hayro::{render, PixmapSettings, RenderCache, RenderSettings};
use std::sync::Arc;
use std::time::Instant;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let max: usize = args[2].parse().unwrap();
    let start = Instant::now();
    let data = std::fs::read(&args[1]).unwrap();
    let pdf = match Pdf::new(Arc::new(data)) {
        Ok(pdf) => pdf,
        Err(e) => { println!("open_failed\t{:?}", e); return; }
    };
    let pages = pdf.pages();
    println!("open_ms\t{:.1}\npages\t{}", start.elapsed().as_secs_f64() * 1e3, pages.len());
    let cache = RenderCache::new();
    let interpreter = InterpreterSettings::default();
    let settings = RenderSettings::default();
    let pixmap = PixmapSettings { x_scale: 2.0, y_scale: 2.0, bg_color: WHITE };
    for (index, page) in pages.iter().take(max).enumerate() {
        let t = Instant::now();
        let image = render(page, &cache, &interpreter, &settings, &pixmap);
        println!("page\t{}\t{:.1}", index, t.elapsed().as_secs_f64() * 1e3);
        if index == 0 && args.len() > 3 {
            std::fs::write(&args[3], image.into_png().unwrap()).unwrap();
        }
    }
}
