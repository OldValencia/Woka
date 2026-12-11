//! A document's outline (R111-131): each entry's level, title and place, depth first. R111-131's
//! probe of the ISO spec: 823 entries over levels 0–4, each a named destination, each title UTF-16BE.
//! An entry reached a second time is left out: hayro itself refuses a reference back up the chain
//! it is resolving, and this catches one reached by two paths.

use crate::dests::{Book, Place};
use crate::guarded;
use crate::store::Store;
use crate::wire::BAD_REQUEST;
use hayro::hayro_syntax::object::{Dict, String as PdfString};
use hayro::hayro_syntax::Pdf;
use std::collections::HashSet;

/// Past this many entries a file is looping or hostile; what was read is answered.
const MOST_ENTRIES: u32 = 10_000;

/// Entries deeper than this are left out, with their children.
const DEEPEST_LEVEL: u8 = 32;

/// No page: an entry without a destination, or one whose page is not found.
const NO_PAGE: u32 = u32::MAX;

/// `u32 n` entries, each `u8 level` · `u32 n` + UTF-8 title · `u32 page` (`0xFFFFFFFF` for none) ·
/// `f32 top` (NaN for none) (`README.md`, `OUTLINE`).
pub fn outline(store: &Store, doc: u32) -> Result<Vec<u8>, u8> {
    let pdf = store.get(doc).ok_or(BAD_REQUEST)?;
    guarded(|| Ok(read(&pdf)))
}

fn read(pdf: &Pdf) -> Vec<u8> {
    let mut entries = Entries::default();
    let catalog: Option<Dict> = pdf.xref().get(pdf.xref().root_id());
    let first = catalog
        .and_then(|c| c.get::<Dict>(b"Outlines"))
        .and_then(|o| o.get::<Dict>(b"First"));
    let book = Book::new(pdf);
    let mut seen = HashSet::new();
    let mut stack: Vec<(Dict, u8)> = first.map(|item| (item, 0)).into_iter().collect();
    while let Some((item, level)) = stack.pop() {
        if entries.count >= MOST_ENTRIES || item.obj_id().is_some_and(|id| !seen.insert(id)) {
            continue;
        }
        let title = item
            .get::<PdfString>(b"Title")
            .map(|t| text_string(t.as_bytes()))
            .unwrap_or_default();
        entries.keep(level, &title, book.of(&item));
        // The next sibling waits under the children, so the children come first.
        if let Some(next) = item.get::<Dict>(b"Next") {
            stack.push((next, level));
        }
        if level < DEEPEST_LEVEL {
            if let Some(child) = item.get::<Dict>(b"First") {
                stack.push((child, level + 1));
            }
        }
    }
    entries.reply()
}

/// A PDF text string: UTF-16BE after `FE FF`, UTF-8 after `EF BB BF`, else PDFDocEncoding.
pub fn text_string(bytes: &[u8]) -> String {
    if let Some(units) = bytes.strip_prefix(&[0xFE, 0xFF]) {
        let units = units
            .chunks_exact(2)
            .map(|u| u16::from_be_bytes([u[0], u[1]]));
        return char::decode_utf16(units)
            .map(|c| c.unwrap_or(char::REPLACEMENT_CHARACTER))
            .collect();
    }
    if let Some(utf8) = bytes.strip_prefix(&[0xEF, 0xBB, 0xBF]) {
        return String::from_utf8_lossy(utf8).into_owned();
    }
    bytes.iter().map(|&b| pdf_doc(b)).collect()
}

/// PDFDocEncoding: Latin-1, except 0x18–0x1F and 0x80–0xA0 (PDF 32000, Annex D).
fn pdf_doc(byte: u8) -> char {
    const LOW: [char; 8] = ['˘', 'ˇ', 'ˆ', '˙', '˝', '˛', '˚', '˜'];
    const HIGH: [char; 33] = [
        '•', '†', '‡', '…', '—', '–', 'ƒ', '⁄', '‹', '›', '−', '‰', '„', '“', '”', '‘', '’', '‚',
        '™', 'ﬁ', 'ﬂ', 'Ł', 'Œ', 'Š', 'Ÿ', 'Ž', 'ı', 'ł', 'œ', 'š', 'ž', '\u{FFFD}', '€',
    ];
    match byte {
        0x18..=0x1F => LOW[(byte - 0x18) as usize],
        0x80..=0xA0 => HIGH[(byte - 0x80) as usize],
        _ => byte as char,
    }
}

#[derive(Default)]
struct Entries {
    count: u32,
    body: Vec<u8>,
}

impl Entries {
    fn keep(&mut self, level: u8, title: &str, place: Option<Place>) {
        self.count += 1;
        self.body.push(level);
        self.body.extend((title.len() as u32).to_le_bytes());
        self.body.extend(title.as_bytes());
        let (page, top) = place.unwrap_or((NO_PAGE, None));
        self.body.extend(page.to_le_bytes());
        self.body.extend(top.unwrap_or(f32::NAN).to_le_bytes());
    }

    fn reply(self) -> Vec<u8> {
        let mut reply = self.count.to_le_bytes().to_vec();
        reply.extend(self.body);
        reply
    }
}

#[cfg(test)]
mod tests {
    use super::text_string;

    #[test]
    fn a_text_string_is_read_in_each_of_its_encodings() {
        let utf16 = [0xFE, 0xFF, 0x00, 0x44, 0x00, 0xE9, 0xD8, 0x3D, 0xDE, 0x00];
        assert_eq!(text_string(&utf16), "Dé😀");
        assert_eq!(text_string(b"\xEF\xBB\xBFD\xC3\xA9"), "Dé");
        assert_eq!(text_string(b"\x80 caf\xE9 \x84 \xA0"), "• café — €");
        assert_eq!(
            text_string(&[0xFE, 0xFF, 0xD8, 0x3D]),
            "\u{FFFD}",
            "a lone surrogate"
        );
    }
}
