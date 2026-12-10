//! The documents the worker holds open, shared by every drawing thread: the caller's `doc`
//! number → its parsed `Pdf`. hayro's `Pdf` is `Send + Sync` (R111-003), so one parse serves all
//! threads; what is not shareable, the render cache, lives with each thread (`render.rs`).
//!
//! hayro's caches only grow (R111-003: one cache over 756 pages ends at 79 MB, the document
//! reopened every 50 pages stays flat at 57–58 MB), so every [RENEW_EVERY]th render of a document
//! parses its bytes again and puts the new `Pdf` in place (R111-120). The bytes are shared, not
//! read again, and each thread's cache bound to the old one is dropped at its next render.

use crate::guarded;
use crate::wire::{INVALID, IO, PASSWORD};
use hayro::hayro_syntax::{LoadPdfError, Pdf};
use std::collections::HashMap;
use std::sync::{Arc, PoisonError, RwLock, RwLockReadGuard, RwLockWriteGuard};

/// How many renders of one document before it is parsed again.
pub const RENEW_EVERY: u32 = 50;

struct Held {
    pdf: Arc<Pdf>,
    password: String,
    renders: u32,
}

#[derive(Default)]
pub struct Store {
    open: RwLock<HashMap<u32, Held>>,
}

impl Store {
    /// Opens `path` as `doc`, replacing what `doc` held; answers each page's size in points,
    /// rotation applied, as the viewer lays the pages out.
    pub fn open(&self, doc: u32, path: &str, password: &str) -> Result<Vec<(f32, f32)>, u8> {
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
        let held = Held {
            pdf: Arc::new(pdf),
            password: password.to_owned(),
            renders: 0,
        };
        self.write().insert(doc, held);
        Ok(sizes)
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

    /// Counts a render of `doc`; on every [RENEW_EVERY]th, parses the same bytes again, outside
    /// the lock, and puts the new `Pdf` in place unless `doc` was closed or replaced meanwhile.
    pub fn rendered(&self, doc: u32) {
        let (data, password, old) = {
            let mut open = self.write();
            let Some(held) = open.get_mut(&doc) else {
                return;
            };
            held.renders += 1;
            if held.renders % RENEW_EVERY != 0 {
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
