//! `woka_pdf`: Woka's PDF worker. hayro in a process of its own, so that nothing it does can end
//! Woka (R111-101, `README.md`). Requests arrive on standard input and are drawn by a pool of
//! threads; replies leave on standard output as each one is ready, matched by tag (R111-122).

// Started from a windowed app: no console window on Windows. Piped standard handles still work.
#![windows_subsystem = "windows"]

mod dests;
mod images;
mod links;
mod outline;
mod render;
mod rights;
mod store;
mod text;
mod wire;

use render::{Region, Renderer};
use std::io::{self, BufReader, BufWriter, Write};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::process::ExitCode;
use std::sync::mpsc::{channel, Receiver, Sender};
use std::sync::{Arc, Mutex, PoisonError};
use std::thread;
use store::Store;
use wire::{read_request, write_reply, Request, BAD_REQUEST, OK, OPS, PANIC, PROTOCOL};

/// hayro recurses over nested content streams and forms; a thread's default stack (1 MB on
/// Windows) is not enough for a deep one, and an overflow ends the process instead of answering.
const STACK: usize = 64 * 1024 * 1024;

const ENGINE: &str = "hayro 0.10.0";

/// Set to a number to fix the pool's size, for a test or a diagnosis.
const THREADS_VARIABLE: &str = "WOKA_PDF_THREADS";

type Reply = (u32, Result<Vec<u8>, u8>);
type Jobs = Arc<Mutex<Receiver<(u32, Request)>>>;

fn main() -> ExitCode {
    std::panic::set_hook(Box::new(|info| {
        let _ = writeln!(io::stderr(), "woka_pdf: panic: {info}");
    }));
    let threads = threads();
    let store = Arc::new(Store::default());
    let (jobs, queued) = channel();
    let queued: Jobs = Arc::new(Mutex::new(queued));
    let (replies, ready) = channel::<Reply>();
    let writer = thread::spawn(move || write_replies(ready));
    for _ in 0..threads {
        let (store, queued, replies) = (store.clone(), queued.clone(), replies.clone());
        let started = thread::Builder::new()
            .stack_size(STACK)
            .spawn(move || draw(&store, &queued, &replies));
        if started.is_err() {
            return ExitCode::from(3);
        }
    }
    let code = read_requests(threads, &store, jobs, replies);
    if code == 0 {
        // Input ended: the pool finishes what it holds, then the writer sends the last replies.
        let _ = writer.join();
    }
    ExitCode::from(code)
}

/// 2 to 4 threads: R111-003 drew the corpus in 4.1 s on one thread, 2.0 s on two, 1.1 s on four.
fn threads() -> usize {
    let asked = std::env::var(THREADS_VARIABLE)
        .ok()
        .and_then(|n| n.parse().ok());
    let cores = thread::available_parallelism().map_or(2, |n| n.get().clamp(2, 4));
    asked.unwrap_or(cores).clamp(1, 16)
}

/// 0 when the input ends between frames; 2 when a frame cannot be read, which means the two sides
/// are out of step and the client starts a new worker.
fn read_requests(
    threads: usize,
    store: &Store,
    jobs: Sender<(u32, Request)>,
    replies: Sender<Reply>,
) -> u8 {
    let mut input = BufReader::new(io::stdin().lock());
    loop {
        let (tag, request) = match read_request(&mut input) {
            Ok(Some(next)) => next,
            Ok(None) => return 0,
            Err(error) => {
                let _ = writeln!(io::stderr(), "woka_pdf: {error}");
                return 2;
            }
        };
        let answered = match request {
            Request::Hello => Some(Ok(hello(threads))),
            Request::Close { doc } => {
                store.close(doc);
                Some(Ok(Vec::new()))
            }
            Request::Unknown => Some(Err(BAD_REQUEST)),
            drawn => {
                if jobs.send((tag, drawn)).is_err() {
                    return 0;
                }
                None
            }
        };
        if let Some(answer) = answered {
            if replies.send((tag, answer)).is_err() {
                return 0;
            }
        }
    }
}

/// One thread of the pool: opens and renders, each request on its own, until the input ends.
fn draw(store: &Store, queued: &Jobs, replies: &Sender<Reply>) {
    let mut renderer = Renderer::default();
    loop {
        let next = queued.lock().unwrap_or_else(PoisonError::into_inner).recv();
        let Ok((tag, request)) = next else { return };
        let answer = match request {
            Request::Open {
                doc,
                path,
                password,
            } => store
                .open(doc, &path, &password)
                .map(|(pages, restricted)| opened(pages, restricted)),
            Request::Render {
                doc,
                page,
                scale,
                left,
                top,
                width,
                height,
            } => {
                let region = Region {
                    page,
                    scale,
                    left,
                    top,
                    width,
                    height,
                };
                renderer.render(store, doc, &region)
            }
            Request::Text { doc, page } => text::page_text(store, doc, page),
            Request::Links { doc, page } => links::page_links(store, doc, page),
            Request::Outline { doc } => outline::outline(store, doc),
            Request::Images { doc, page } => images::page_images(store, doc, page),
            _ => Err(BAD_REQUEST),
        };
        if replies.send((tag, answer)).is_err() {
            return;
        }
    }
}

fn write_replies(ready: Receiver<Reply>) {
    let mut output = BufWriter::new(io::stdout().lock());
    for (tag, answer) in ready {
        let (status, body) = match answer {
            Ok(body) => (OK, body),
            Err(status) => (status, Vec::new()),
        };
        if write_reply(&mut output, tag, status, &body).is_err() {
            return;
        }
    }
}

/// `u32 protocol` · `u32 threads` · `u32 n` + engine · `u32 n` + one byte per operation.
fn hello(threads: usize) -> Vec<u8> {
    let mut body = PROTOCOL.to_le_bytes().to_vec();
    body.extend((threads as u32).to_le_bytes());
    body.extend((ENGINE.len() as u32).to_le_bytes());
    body.extend(ENGINE.as_bytes());
    body.extend((OPS.len() as u32).to_le_bytes());
    body.extend(OPS);
    body
}

/// `u32 pages` · per page `f32 width` `f32 height` · `u32 restrictions` (`rights.rs`).
fn opened(pages: Vec<(f32, f32)>, restricted: u32) -> Vec<u8> {
    let mut body = (pages.len() as u32).to_le_bytes().to_vec();
    for (width, height) in pages {
        body.extend(width.to_le_bytes());
        body.extend(height.to_le_bytes());
    }
    body.extend(restricted.to_le_bytes());
    body
}

/// hayro's own failures are panics; one becomes `PANIC` here instead of ending the worker.
pub fn guarded<T>(body: impl FnOnce() -> Result<T, u8>) -> Result<T, u8> {
    catch_unwind(AssertUnwindSafe(body)).unwrap_or(Err(PANIC))
}
