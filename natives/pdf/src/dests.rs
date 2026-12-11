//! Destinations (R111-130, R111-131): where a link or an outline entry goes, a page and the height
//! to bring to the top. An explicit array, a name in the catalog's `/Names` → `/Dests` tree, a name
//! in the catalog's own `/Dests` (PDF 1.1), or a dictionary with `/D`; `/GoTo` actions carry one.

use hayro::hayro_interpret::TransformExt;
use hayro::hayro_syntax::object::{
    Array, Dict, Name, Object, ObjectIdentifier, String as PdfString,
};
use hayro::hayro_syntax::Pdf;
use hayro::kurbo::Point;
use std::collections::HashMap;

/// How deep a name tree, or a chain of destinations, is followed: past it, a file is looping.
const DEEPEST: u32 = 32;

/// A page, counted from 0, and the height to bring to the top, in its points, y down.
pub type Place = (u32, Option<f32>);

/// The document's pages by object id, and its catalog, to resolve a destination.
pub struct Book<'a> {
    pdf: &'a Pdf,
    pages: HashMap<ObjectIdentifier, u32>,
    catalog: Option<Dict<'a>>,
}

impl<'a> Book<'a> {
    pub fn new(pdf: &'a Pdf) -> Self {
        let pages = pdf.pages().iter().enumerate();
        Self {
            pdf,
            pages: pages
                .filter_map(|(i, page)| Some((page.raw().obj_id()?, i as u32)))
                .collect(),
            catalog: pdf.xref().get(pdf.xref().root_id()),
        }
    }

    /// Where a link annotation or an outline entry goes: its `/Dest`, or its `/A` when that is `/GoTo`.
    pub fn of(&self, item: &Dict<'a>) -> Option<Place> {
        if let Some(dest) = item.get::<Object>(b"Dest") {
            return self.place(dest, 0);
        }
        let action = item.get::<Dict>(b"A")?;
        match action.get::<Name>(b"S")?.as_str() {
            "GoTo" => self.place(action.get::<Object>(b"D")?, 0),
            _ => None,
        }
    }

    /// A destination in any of its forms: an array, a name, a string, a dictionary with `/D`.
    fn place(&self, dest: Object<'a>, depth: u32) -> Option<Place> {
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
    fn explicit(&self, array: &Array<'a>) -> Option<Place> {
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
        Some((page, top))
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
