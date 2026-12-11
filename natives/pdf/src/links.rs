//! A page's links (R111-130): each link annotation's rectangle and where it goes, a place in the
//! document or a URI. R111-130's probe of the ISO spec: 3966 links, 3915 of them named destinations
//! through the catalog's `/Names` → `/Dests` tree, 51 URIs. Explicit arrays, `/GoTo` actions and
//! the catalog's own `/Dests` (PDF 1.1) are read too. Anything else (`/Launch`, `/GoToR`,
//! JavaScript, a page not found) is left out.

use crate::dests::Book;
use crate::guarded;
use crate::store::Store;
use crate::wire::BAD_REQUEST;
use hayro::hayro_interpret::TransformExt;
use hayro::hayro_syntax::object::{Array, Dict, Name, String as PdfString};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::{Point, Rect};

const PLACE: u8 = 0;
const URI: u8 = 1;

enum Target {
    /// A page, counted from 0, and the height to bring to the top, in its points, y down.
    Place(u32, Option<f32>),
    Uri(Vec<u8>),
}

/// `u32 n` links, each `f32 left top right bottom` in the page's points, y down, rotation applied,
/// then `u8` 0 + `u32 page` `f32 top` (NaN for none), or `u8` 1 + `u32 n` + UTF-8 URI
/// (`README.md`, `LINKS`).
pub fn page_links(store: &Store, doc: u32, page: u32) -> Result<Vec<u8>, u8> {
    let pdf = store.get(doc).ok_or(BAD_REQUEST)?;
    guarded(|| read(&pdf, page))
}

fn read(pdf: &Pdf, index: u32) -> Result<Vec<u8>, u8> {
    let page = pdf.pages().get(index as usize).ok_or(BAD_REQUEST)?;
    let mut links = Links::default();
    let Some(annots) = page.raw().get::<Array>(b"Annots") else {
        return Ok(links.reply());
    };
    let place = page.initial_transform(true).to_kurbo();
    let book = Book::new(pdf);
    for annot in annots.iter::<Dict>() {
        if !annot
            .get::<Name>(b"Subtype")
            .is_some_and(|n| n.as_str() == "Link")
        {
            continue;
        }
        let Some([x0, y0, x1, y1]) = annot.get::<[f64; 4]>(b"Rect") else {
            continue;
        };
        let corners = Rect::from_points(place * Point::new(x0, y0), place * Point::new(x1, y1));
        if corners.abs().area() <= 0.0 {
            continue;
        }
        if let Some(target) = target(&book, &annot) {
            links.keep(corners.abs(), target);
        }
    }
    Ok(links.reply())
}

/// A URI action's URI, or else the place the annotation's destination names.
fn target(book: &Book, annot: &Dict) -> Option<Target> {
    let uri = annot
        .get::<Dict>(b"A")
        .filter(|a| a.get::<Name>(b"S").is_some_and(|s| s.as_str() == "URI"));
    match uri {
        Some(action) => Some(Target::Uri(
            action.get::<PdfString>(b"URI")?.as_bytes().to_vec(),
        )),
        None => book.of(annot).map(|(page, top)| Target::Place(page, top)),
    }
}

#[derive(Default)]
struct Links {
    count: u32,
    body: Vec<u8>,
}

impl Links {
    fn keep(&mut self, bounds: Rect, target: Target) {
        self.count += 1;
        for side in [bounds.x0, bounds.y0, bounds.x1, bounds.y1] {
            self.body.extend((side as f32).to_le_bytes());
        }
        match target {
            Target::Place(page, top) => {
                self.body.push(PLACE);
                self.body.extend(page.to_le_bytes());
                self.body.extend(top.unwrap_or(f32::NAN).to_le_bytes());
            }
            Target::Uri(bytes) => {
                let uri = String::from_utf8_lossy(&bytes);
                self.body.push(URI);
                self.body.extend((uri.len() as u32).to_le_bytes());
                self.body.extend(uri.as_bytes());
            }
        }
    }

    fn reply(self) -> Vec<u8> {
        let mut reply = self.count.to_le_bytes().to_vec();
        reply.extend(self.body);
        reply
    }
}
