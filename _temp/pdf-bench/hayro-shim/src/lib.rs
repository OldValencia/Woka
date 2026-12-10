//! A C ABI over hayro for the JVM (R111-003 prototype). One document is used from one thread.
//! Status codes: 0 ok, 1 password needed or wrong, 2 not a readable PDF, 3 bad argument, 4 panic.
use hayro::hayro_interpret::InterpreterSettings;
use hayro::hayro_interpret::TransformExt;
use hayro::hayro_syntax::{LoadPdfError, Pdf};
use hayro::kurbo::Affine;
use hayro::vello_cpu::color::palette::css::WHITE;
use hayro::vello_cpu::{PixmapMut, RasterizerSettings, RenderContext, Resources, TargetInit};
use hayro::{render_into, RenderCache, RenderSettings};
use std::ffi::{c_char, CStr};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::Arc;

pub struct Document {
    cache: RenderCache<'static>,
    pdf: *mut Pdf,
}

impl Drop for Document {
    fn drop(&mut self) {
        self.cache = RenderCache::new();
        drop(unsafe { Box::from_raw(self.pdf) });
    }
}

fn guarded(body: impl FnOnce() -> i32) -> i32 {
    catch_unwind(AssertUnwindSafe(body)).unwrap_or(4)
}

#[no_mangle]
pub extern "C" fn woka_hayro_open(data: *const u8, len: usize, password: *const c_char, out: *mut *mut Document) -> i32 {
    guarded(|| {
        if data.is_null() || out.is_null() {
            return 3;
        }
        let bytes = unsafe { std::slice::from_raw_parts(data, len) }.to_vec();
        let secret = if password.is_null() { "" } else { unsafe { CStr::from_ptr(password) }.to_str().unwrap_or("") };
        match Pdf::new_with_password(Arc::new(bytes), secret) {
            Ok(pdf) => {
                let pdf = Box::into_raw(Box::new(pdf));
                let document = Document { cache: RenderCache::new(), pdf };
                unsafe { *out = Box::into_raw(Box::new(document)) };
                0
            }
            Err(LoadPdfError::Decryption(_)) => 1,
            Err(LoadPdfError::Invalid) => 2,
        }
    })
}

#[no_mangle]
pub extern "C" fn woka_hayro_page_count(document: *const Document) -> i32 {
    guarded(|| unsafe { (*(*document).pdf).pages().len() as i32 })
}

/// The page's size in points after rotation, as the viewer lays it out.
#[no_mangle]
pub extern "C" fn woka_hayro_page_size(document: *const Document, index: i32, width: *mut f32, height: *mut f32) -> i32 {
    guarded(|| {
        let pages = unsafe { (*(*document).pdf).pages() };
        let Some(page) = pages.get(index as usize) else { return 3 };
        let (w, h) = page.render_dimensions();
        unsafe { (*width, *height) = (w, h) };
        0
    })
}

/// Renders the region of the page at `scale` whose top-left corner is (`left`, `top`) in pixels
/// into `pixels`: `width` × `height` premultiplied RGBA, rows packed.
#[no_mangle]
pub extern "C" fn woka_hayro_render(
    document: *mut Document, index: i32, scale: f64, left: f64, top: f64,
    width: u16, height: u16, pixels: *mut u8,
) -> i32 {
    guarded(|| {
        let document = unsafe { &mut *document };
        let pdf: &'static Pdf = unsafe { &*document.pdf };
        let Some(page) = pdf.pages().get(index as usize) else { return 3 };
        if pixels.is_null() || width == 0 || height == 0 {
            return 3;
        }
        let transform = Affine::translate((-left, -top)) * Affine::scale(scale) * page.initial_transform(true).to_kurbo();
        let mut ctx = RenderContext::new(width, height);
        let settings = InterpreterSettings::default();
        render_into(page, &document.cache, &settings, &RenderSettings::default(), &mut ctx, transform);
        ctx.flush();
        let buffer = unsafe { std::slice::from_raw_parts_mut(pixels, width as usize * height as usize * 4) };
        let target = PixmapMut::new(width, height, buffer).unwrap();
        let raster = RasterizerSettings { target_init: TargetInit::Clear(WHITE), ..Default::default() };
        ctx.render_with(target, &mut Resources::default(), raster);
        0
    })
}

#[no_mangle]
pub extern "C" fn woka_hayro_close(document: *mut Document) {
    if !document.is_null() {
        drop(unsafe { Box::from_raw(document) });
    }
}
