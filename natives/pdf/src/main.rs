//! `woka_pdf`: Woka's PDF worker. hayro in a process of its own, so that nothing it does can end
//! Woka (R111-101, `README.md`). Requests arrive on standard input, replies leave on standard
//! output, one at a time and in order.

// Started from a windowed app: no console window on Windows. Piped standard handles still work.
#![windows_subsystem = "windows"]

mod documents;
mod wire;

use documents::Documents;
use std::io::{self, BufReader, BufWriter, Write};
use std::process::ExitCode;
use wire::{read_request, write_reply, Request, OK, PROTOCOL};

/// hayro recurses over nested content streams and forms; the main thread's 1 MB on Windows is
/// not enough for a deep one, and an overflow ends the process instead of answering.
const STACK: usize = 64 * 1024 * 1024;

const ENGINE: &str = "hayro 0.10.0";

fn main() -> ExitCode {
    std::panic::set_hook(Box::new(|info| {
        let _ = writeln!(io::stderr(), "woka_pdf: panic: {info}");
    }));
    let worker = std::thread::Builder::new().stack_size(STACK).spawn(serve);
    match worker.map(|thread| thread.join()) {
        Ok(Ok(code)) => ExitCode::from(code),
        _ => ExitCode::from(3),
    }
}

/// 0 when the input ends between frames; 2 when a frame cannot be read, which means the two sides
/// are out of step and the client starts a new worker.
fn serve() -> u8 {
    let mut input = BufReader::new(io::stdin().lock());
    let mut output = BufWriter::new(io::stdout().lock());
    let mut documents = Documents::default();
    loop {
        let (tag, request) = match read_request(&mut input) {
            Ok(Some(next)) => next,
            Ok(None) => return 0,
            Err(error) => {
                let _ = writeln!(io::stderr(), "woka_pdf: {error}");
                return 2;
            }
        };
        let (status, body) = match answer(&mut documents, request) {
            Ok(body) => (OK, body),
            Err(status) => (status, Vec::new()),
        };
        if write_reply(&mut output, tag, status, &body).is_err() {
            return 0;
        }
    }
}

fn answer(documents: &mut Documents, request: Request) -> Result<Vec<u8>, u8> {
    match request {
        Request::Hello => {
            let mut body = PROTOCOL.to_le_bytes().to_vec();
            body.extend((ENGINE.len() as u32).to_le_bytes());
            body.extend(ENGINE.as_bytes());
            Ok(body)
        }
        Request::Open {
            doc,
            path,
            password,
        } => {
            let sizes = documents.open(doc, &path, &password)?;
            let mut body = (sizes.len() as u32).to_le_bytes().to_vec();
            for (width, height) in sizes {
                body.extend(width.to_le_bytes());
                body.extend(height.to_le_bytes());
            }
            Ok(body)
        }
        Request::Render {
            doc,
            page,
            scale,
            left,
            top,
            width,
            height,
        } => documents.render(doc, page, scale, left, top, width, height),
        Request::Close { doc } => {
            documents.close(doc);
            Ok(Vec::new())
        }
        Request::Unknown => Err(wire::BAD_REQUEST),
    }
}
