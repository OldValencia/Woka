//! A page's links (R111-130): each link annotation's rectangle and where it goes, a place in the
//! document or a URI. R111-130's probe of the ISO spec: 3966 links, 3915 of them named destinations
//! through the catalog's `/Names` → `/Dests` tree, 51 URIs. Explicit arrays, `/GoTo` actions and
//! the catalog's own `/Dests` (PDF 1.1) are read too. Anything else (`/Launch`, `/GoToR`,
//! JavaScript, a page not found) is left out.

use crate::guarded;
use crate::store::Store;
use crate::wire::BAD_REQUEST;
use hayro::hayro_interpret::TransformExt;
use hayro::hayro_syntax::object::{
    Array, Dict, Name, Object, ObjectIdentifier, String as PdfString,
};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::{Point, Rect};
use std::collections::HashMap;

/// How deep a name tree, or a chain of destinations, is followed: past it, a file is looping.
const DEEPEST: u32 = 32;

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
        if let Some(target) = book.target(&annot) {
            links.keep(corners.abs(), target);
        }
    }
    Ok(links.reply())
}

/// The document's pages by object id, and its catalog, to resolve a destination.
struct Book<'a> {
    pdf: &'a Pdf,
    pages: HashMap<ObjectIdentifier, u32>,
    catalog: Option<Dict<'a>>,
}

impl<'a> Book<'a> {
    fn new(pdf: &'a Pdf) -> Self {
        let pages = pdf.pages().iter().enumerate();
        Self {
            pdf,
            pages: pages
                .filter_map(|(i, page)| Some((page.raw().obj_id()?, i as u32)))
                .collect(),
            catalog: pdf.xref().get(pdf.xref().root_id()),
        }
    }

    fn target(&self, annot: &Dict<'a>) -> Option<Target> {
        if let Some(dest) = annot.get::<Object>(b"Dest") {
            return self.place(dest, 0);
        }
        let action = annot.get::<Dict>(b"A")?;
        match action.get::<Name>(b"S")?.as_str() {
            "URI" => Some(Target::Uri(
                action.get::<PdfString>(b"URI")?.as_bytes().to_vec(),
            )),
            "GoTo" => self.place(action.get::<Object>(b"D")?, 0),
            _ => None,
        }
    }

    /// A destination in any of its forms: an array, a name, a string, a dictionary with `/D`.
    fn place(&self, dest: Object<'a>, depth: u32) -> Option<Target> {
        if depth > DEEPEST {
            return None;
        }
        let next = match dest {
            Object::Array(array) => return self.explicit(&array),
            Object::Dict(dict) => dict.get::<Object>(b"D")?,
            Object::Name(name) => self
                .catalog
                .as_ref()?
                .get::<Dict>(b"Dests")?
                .get::<Object>(name)?,
            Object::String(name) => {
                let tree = self
                    .catalog
                    .as_ref()?
                    .get::<Dict>(b"Names")?
                    .get::<Dict>(b"Dests")?;
                looked_up(&tree, name.as_bytes(), 0)?
            }
            _ => return None,
        };
        self.place(next, depth + 1)
    }

    /// `[page /XYZ left top zoom]`, `[page /FitH top]`, `[page /FitR left bottom right top]`…
    fn explicit(&self, array: &Array<'a>) -> Option<Target> {
        let mut items = array.iter::<Object>();
        let page = match items.next()? {
            Object::Dict(page) => *self.pages.get(&page.obj_id()?)?,
            Object::Number(n) => u32::try_from(n.as_f64() as i64).ok()?,
            _ => return None,
        };
        let target = self.pdf.pages().get(page as usize)?;
        let at = match items.next().and_then(Object::into_name)?.as_str() {
            "XYZ" => 3,
            "FitH" | "FitBH" => 2,
            "FitR" => 5,
            _ => 0,
        };
        let top = (at > 0)
            .then(|| array.iter::<Object>().nth(at)?.into_f32())
            .flatten()
            .filter(|top| top.is_finite())
            .map(|top| {
                let shown = target.initial_transform(true).to_kurbo() * Point::new(0.0, top as f64);
                shown.y as f32
            });
        Some(Target::Place(page, top))
    }
}

/// [key]'s value in a name tree: down `/Kids` whose `/Limits` hold it, then in `/Names`' pairs.
fn looked_up<'a>(node: &Dict<'a>, key: &[u8], depth: u32) -> Option<Object<'a>> {
    if depth > DEEPEST {
        return None;
    }
    if let Some(names) = node.get::<Array>(b"Names") {
        let mut pairs = names.iter::<Object>();
        while let (Some(name), Some(value)) = (pairs.next(), pairs.next()) {
            if matches!(&name, Object::String(name) if name.as_bytes() == key) {
                return Some(value);
            }
        }
        return None;
    }
    for kid in node.get::<Array>(b"Kids")?.iter::<Dict>() {
        let limits: Vec<PdfString> = kid
            .get::<Array>(b"Limits")
            .map(|l| l.iter::<PdfString>().collect())
            .unwrap_or_default();
        if let [low, high] = &limits[..] {
            if key < low.as_bytes() || key > high.as_bytes() {
                continue;
            }
        }
        if let Some(found) = looked_up(&kid, key, depth + 1) {
            return Some(found);
        }
    }
    None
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
