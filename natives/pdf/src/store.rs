//! The documents the worker holds open, shared by every drawing thread: the caller's `doc`
//! number → its parsed `Pdf`. hayro's `Pdf` is `Send + Sync` (R111-003), so one parse serves all
//! threads; what is not shareable, the render cache, lives with each thread (`render.rs`).

use crate::guarded;
use crate::wire::{INVALID, IO, PASSWORD};
use hayro::hayro_syntax::{LoadPdfError, Pdf};
use std::collections::HashMap;
use std::sync::{Arc, PoisonError, RwLock, RwLockReadGuard, RwLockWriteGuard};

#[derive(Default)]
pub struct Store {
    open: RwLock<HashMap<u32, Arc<Pdf>>>,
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
        self.write().insert(doc, Arc::new(pdf));
        Ok(sizes)
    }

    /// The document open as `doc`, for one render; a close meanwhile does not free it under it.
    pub fn get(&self, doc: u32) -> Option<Arc<Pdf>> {
        self.read().get(&doc).cloned()
    }

    /// Whether `doc` is still this very `pdf`, and not closed or replaced since a thread cached it.
    pub fn holds(&self, doc: u32, pdf: &Arc<Pdf>) -> bool {
        self.read()
            .get(&doc)
            .is_some_and(|open| Arc::ptr_eq(open, pdf))
    }

    pub fn close(&self, doc: u32) {
        let closed = self.write().remove(&doc);
        // Dropped outside the lock: freeing a large document must not stall the other threads.
        drop(closed);
    }

    /// A panic is caught before it reaches a lock (`guarded`), so a poisoned lock still holds a
    /// consistent map.
    fn read(&self) -> RwLockReadGuard<'_, HashMap<u32, Arc<Pdf>>> {
        self.open.read().unwrap_or_else(PoisonError::into_inner)
    }

    fn write(&self) -> RwLockWriteGuard<'_, HashMap<u32, Arc<Pdf>>> {
        self.open.write().unwrap_or_else(PoisonError::into_inner)
    }
}
