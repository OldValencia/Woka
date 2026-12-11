//! The documents the worker holds open, shared by every drawing thread: the caller's `doc`
//! number → its parsed `Pdf`. hayro's `Pdf` is `Send + Sync` (R111-003), so one parse serves all
//! threads; what is not shareable, the render cache, lives with each thread (`render.rs`).
//!
//! hayro's caches only grow with the pages drawn (R111-003: one cache over 756 pages ends at 79 MB,
//! the document reopened every 50 pages stays flat at 57–58 MB), so once [RENEW_EVERY] different
//! pages of a document are drawn it parses its bytes again and puts the new `Pdf` in place
//! (R111-120). Pages, not renders: a deep zoom draws one page in dozens of tiles (R111-123), and
//! counting those would reparse every two screens and drop each thread's decoded fonts and images.
//! The bytes are shared, not read again, and each thread's cache bound to the old one is dropped at
//! its next render.

use crate::guarded;
use crate::rights::restrictions;
use crate::wire::{INVALID, IO, PASSWORD};
use hayro::hayro_syntax::{LoadPdfError, Pdf};
use std::collections::{HashMap, HashSet};
use std::sync::{Arc, PoisonError, RwLock, RwLockReadGuard, RwLockWriteGuard};

/// How many different pages of one document are drawn before it is parsed again.
pub const RENEW_EVERY: usize = 50;

/// The different pages drawn since the document was last parsed.
#[derive(Default)]
struct PagesDrawn(HashSet<u32>);

impl PagesDrawn {
    /// Counts `page`; true, and the count starts again, once [RENEW_EVERY] pages are drawn.
    fn drawn(&mut self, page: u32) -> bool {
        self.0.insert(page);
        if self.0.len() < RENEW_EVERY {
            return false;
        }
        self.0.clear();
        true
    }
}

struct Held {
    pdf: Arc<Pdf>,
    password: String,
    pages: PagesDrawn,
}

#[derive(Default)]
pub struct Store {
    open: RwLock<HashMap<u32, Held>>,
}

impl Store {
    /// Opens `path` as `doc`, replacing what `doc` held; answers each page's size in points,
    /// rotation applied, as the viewer lays the pages out, and what its owner restricted
    /// (`rights.rs`, R111-128).
    pub fn open(&self, doc: u32, path: &str, password: &str) -> Result<(Vec<(f32, f32)>, u32), u8> {
        self.close(doc);
        let bytes = std::fs::read(path).map_err(|_| IO)?;
        let pdf = guarded(|| match Pdf::new_with_password(bytes, password) {
            Ok(pdf) => Ok(pdf),
            Err(LoadPdfError::Decryption(_)) => Err(PASSWORD),
            Err(LoadPdfError::Invalid) => Err(INVALID),
        })?;
        let sizes = guarded(|| {
            Ok(pdf
                .pages()
                .iter()
                .map(|page| page.render_dimensions())
                .collect())
        })?;
        let restricted = guarded(|| Ok(restrictions(&pdf)))?;
        let held = Held {
            pdf: Arc::new(pdf),
            password: password.to_owned(),
            pages: PagesDrawn::default(),
        };
        self.write().insert(doc, held);
        Ok((sizes, restricted))
    }

    /// The document open as `doc`, for one render; a close meanwhile does not free it under it.
    pub fn get(&self, doc: u32) -> Option<Arc<Pdf>> {
        self.read().get(&doc).map(|held| held.pdf.clone())
    }

    /// Whether `doc` is still this very `pdf`, and not closed or replaced since a thread cached it.
    pub fn holds(&self, doc: u32, pdf: &Arc<Pdf>) -> bool {
        self.read()
            .get(&doc)
            .is_some_and(|held| Arc::ptr_eq(&held.pdf, pdf))
    }

    /// Counts a render of `page` of `doc`; at the [RENEW_EVERY]th different page, parses the same
    /// bytes again, outside the lock, and puts the new `Pdf` in place unless `doc` was closed or
    /// replaced meanwhile.
    pub fn rendered(&self, doc: u32, page: u32) {
        let (data, password, old) = {
            let mut open = self.write();
            let Some(held) = open.get_mut(&doc) else {
                return;
            };
            if !held.pages.drawn(page) {
                return;
            }
            (
                held.pdf.data().clone(),
                held.password.clone(),
                held.pdf.clone(),
            )
        };
        let Ok(fresh) = guarded(|| Pdf::new_with_password(data, &password).map_err(|_| INVALID))
        else {
            return;
        };
        let mut open = self.write();
        let stale = match open.get_mut(&doc) {
            Some(held) if Arc::ptr_eq(&held.pdf, &old) => {
                std::mem::replace(&mut held.pdf, Arc::new(fresh))
            }
            _ => return,
        };
        drop(open);
        drop(stale);
    }

    pub fn close(&self, doc: u32) {
        let closed = self.write().remove(&doc);
        // Dropped outside the lock: freeing a large document must not stall the other threads.
        drop(closed);
    }

    /// A panic is caught before it reaches a lock (`guarded`), so a poisoned lock still holds a
    /// consistent map.
    fn read(&self) -> RwLockReadGuard<'_, HashMap<u32, Held>> {
        self.open.read().unwrap_or_else(PoisonError::into_inner)
    }

    fn write(&self) -> RwLockWriteGuard<'_, HashMap<u32, Held>> {
        self.open.write().unwrap_or_else(PoisonError::into_inner)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn one_page_drawn_again_and_again_never_renews() {
        let mut pages = PagesDrawn::default();
        assert!((0..120).all(|_| !pages.drawn(0)));
    }

    #[test]
    fn the_fiftieth_different_page_renews_and_the_count_starts_again() {
        let mut pages = PagesDrawn::default();
        assert!((0..49).all(|page| !pages.drawn(page)));
        assert!(!pages.drawn(48), "a page drawn twice counts once");
        assert!(pages.drawn(49));
        assert!((0..49).all(|page| !pages.drawn(page)));
        assert!(pages.drawn(49));
    }
}
