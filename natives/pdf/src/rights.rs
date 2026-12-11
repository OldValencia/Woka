//! What the owner of a PDF restricted (R111-128). hayro keeps the trailer and the permission bits
//! crate-private (R111-003), so the worker finds the encryption dictionary itself: the last
//! `/Encrypt N G R` in the file's bytes is the newest trailer's, and its object is read through the
//! public `xref`. An `/Encrypt` written as a direct dictionary is not read: writers put it in an
//! object of its own, and a file read wrong here says nothing rather than something false.

use hayro::hayro_syntax::object::dict::keys::P;
use hayro::hayro_syntax::object::{Dict, ObjectIdentifier};
use hayro::hayro_syntax::Pdf;

/// The `OPEN` reply's bits (`README.md`).
pub const PRINTING: u32 = 1;
pub const COPYING_TEXT: u32 = 2;
pub const CHANGES: u32 = 4;

const ENCRYPT: &[u8] = b"/Encrypt";

/// What the owner of `pdf` restricted, as the `OPEN` reply's bits; 0 for a file not encrypted.
pub fn restrictions(pdf: &Pdf) -> u32 {
    let Some(id) = encrypt_ref(pdf.data().as_ref()) else {
        return 0;
    };
    pdf.xref()
        .get::<Dict<'_>>(id)
        .and_then(|dict| dict.get::<i64>(P))
        .map_or(0, |p| restricted(p as u32))
}

/// ISO 32000-1, table 22, counting from 1: bit 3 printing, bit 4 changes, bit 5 copying text. A
/// clear bit is a restriction.
fn restricted(p: u32) -> u32 {
    let mut bits = 0;
    if p & (1 << 2) == 0 {
        bits |= PRINTING;
    }
    if p & (1 << 4) == 0 {
        bits |= COPYING_TEXT;
    }
    if p & (1 << 3) == 0 {
        bits |= CHANGES;
    }
    bits
}

/// The object the last `/Encrypt N G R` names; `/EncryptMetadata` and a direct dictionary are not one.
fn encrypt_ref(bytes: &[u8]) -> Option<ObjectIdentifier> {
    let at = bytes.windows(ENCRYPT.len()).rposition(|w| w == ENCRYPT)?;
    let rest = &bytes[at + ENCRYPT.len()..];
    let rest = &rest[..rest.len().min(32)];
    let text = String::from_utf8_lossy(rest);
    let mut words = text
        .split(|c: char| c.is_ascii_whitespace())
        .filter(|w| !w.is_empty());
    let number = words.next()?.parse().ok()?;
    let generation = words.next()?.parse().ok()?;
    words
        .next()?
        .starts_with('R')
        .then(|| ObjectIdentifier::new(number, generation))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_clear_bit_is_a_restriction() {
        assert_eq!(
            restricted(-28i32 as u32),
            COPYING_TEXT | CHANGES,
            "the ISO spec"
        );
        assert_eq!(
            restricted(-3376i32 as u32),
            PRINTING | CHANGES,
            "R111-003's owner-only-r6.pdf"
        );
        assert_eq!(restricted(-8i32 as u32), PRINTING);
        assert_eq!(restricted(-4i32 as u32), 0);
        assert_eq!(restricted(-64i32 as u32), PRINTING | COPYING_TEXT | CHANGES);
    }

    #[test]
    fn the_last_reference_is_the_newest_trailer() {
        let bytes = b"trailer << /Encrypt 5 0 R >> ... trailer <</Encrypt 12 0 R/ID[<a><b>]>>";
        assert_eq!(encrypt_ref(bytes), Some(ObjectIdentifier::new(12, 0)));
    }

    #[test]
    fn a_direct_dictionary_or_metadata_flag_is_not_a_reference() {
        assert_eq!(encrypt_ref(b"trailer << /Encrypt << /P -4 >> >>"), None);
        assert_eq!(encrypt_ref(b"<< /EncryptMetadata false >>"), None);
        assert_eq!(encrypt_ref(b"no encryption here"), None);
    }
}
