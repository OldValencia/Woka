//! The built `woka_pdf`, driven over its pipes as Woka drives it.

use std::io::{Read, Write};
use std::path::PathBuf;
use std::process::{Child, ChildStdin, ChildStdout, Command, Stdio};
use std::time::{Duration, Instant};

const OK: u8 = 0;
const INVALID: u8 = 2;
const IO: u8 = 3;
const BAD_REQUEST: u8 = 4;

struct Worker {
    child: Child,
    input: ChildStdin,
    output: ChildStdout,
    tag: u32,
}

impl Worker {
    fn start() -> Worker {
        let mut child = Command::new(env!("CARGO_BIN_EXE_woka_pdf"))
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::inherit())
            .spawn()
            .expect("woka_pdf starts");
        let input = child.stdin.take().unwrap();
        let output = child.stdout.take().unwrap();
        Worker {
            child,
            input,
            output,
            tag: 0,
        }
    }

    fn call(&mut self, op: u8, body: &[u8]) -> (u8, Vec<u8>) {
        let tag = self.send(op, body);
        let (replied, status, reply) = self.receive();
        assert_eq!(replied, tag, "the reply carries the request's tag");
        (status, reply)
    }

    /// Sends a request without waiting for its reply; answers its tag.
    fn send(&mut self, op: u8, body: &[u8]) -> u32 {
        self.tag += 1;
        let mut frame = ((5 + body.len()) as u32).to_le_bytes().to_vec();
        frame.push(op);
        frame.extend(self.tag.to_le_bytes());
        frame.extend(body);
        self.input.write_all(&frame).unwrap();
        self.input.flush().unwrap();
        self.tag
    }

    /// The next reply, whichever request it answers: its tag, status and body.
    fn receive(&mut self) -> (u32, u8, Vec<u8>) {
        let mut head = [0u8; 9];
        self.output.read_exact(&mut head).expect("a reply");
        let length = u32::from_le_bytes(head[0..4].try_into().unwrap()) as usize;
        let tag = u32::from_le_bytes(head[4..8].try_into().unwrap());
        let mut reply = vec![0u8; length - 5];
        self.output.read_exact(&mut reply).unwrap();
        (tag, head[8], reply)
    }

    fn open(&mut self, doc: u32, path: &str) -> (u8, Vec<u8>) {
        let mut body = doc.to_le_bytes().to_vec();
        body.extend((path.len() as u32).to_le_bytes());
        body.extend(path.as_bytes());
        body.extend(0u32.to_le_bytes());
        self.call(1, &body)
    }

    #[allow(clippy::too_many_arguments)]
    fn render(
        &mut self,
        doc: u32,
        page: u32,
        scale: f32,
        left: f32,
        top: f32,
        width: u16,
        height: u16,
    ) -> (u8, Vec<u8>) {
        let body = [
            &doc.to_le_bytes()[..],
            &page.to_le_bytes(),
            &scale.to_le_bytes(),
            &left.to_le_bytes(),
            &top.to_le_bytes(),
            &width.to_le_bytes(),
            &height.to_le_bytes(),
        ]
        .concat();
        let (status, body) = self.call(2, &body);
        (status, pixels(status, body))
    }
}

fn render_body(doc: u32, width: u16, height: u16) -> Vec<u8> {
    [
        &doc.to_le_bytes()[..],
        &0u32.to_le_bytes(),
        &1f32.to_le_bytes(),
        &0f32.to_le_bytes(),
        &0f32.to_le_bytes(),
        &width.to_le_bytes(),
        &height.to_le_bytes(),
    ]
    .concat()
}

/// A drawn region's pixels, after the format byte, which must be RGBA8 premultiplied (0).
fn pixels(status: u8, body: Vec<u8>) -> Vec<u8> {
    if status != OK {
        return body;
    }
    assert_eq!(body[0], 0, "RGBA8, premultiplied");
    body[1..].to_vec()
}

/// A 200 × 100 pt page whose lower-left 100 × 50 pt is filled black, xref offsets computed.
fn one_page_pdf() -> Vec<u8> {
    let content = "0 0 0 rg 0 0 100 50 re f";
    let objects = [
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R >>".to_string(),
        format!(
            "<< /Length {} >>\nstream\n{content}\nendstream",
            content.len()
        ),
    ];
    let mut pdf = b"%PDF-1.7\n".to_vec();
    let mut offsets = Vec::new();
    for (i, object) in objects.iter().enumerate() {
        offsets.push(pdf.len());
        pdf.extend(format!("{} 0 obj\n{object}\nendobj\n", i + 1).as_bytes());
    }
    let xref = pdf.len();
    pdf.extend(format!("xref\n0 {}\n0000000000 65535 f \n", objects.len() + 1).as_bytes());
    for offset in offsets {
        pdf.extend(format!("{offset:010} 00000 n \n").as_bytes());
    }
    pdf.extend(
        format!(
            "trailer\n<< /Size {} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n",
            objects.len() + 1
        )
        .as_bytes(),
    );
    pdf
}

fn fixture(name: &str, bytes: &[u8]) -> String {
    let path: PathBuf =
        std::env::temp_dir().join(format!("woka_pdf_{}_{name}", std::process::id()));
    std::fs::write(&path, bytes).unwrap();
    path.to_str().unwrap().to_string()
}

fn pixel(rgba: &[u8], width: usize, x: usize, y: usize) -> [u8; 4] {
    rgba[(y * width + x) * 4..][..4].try_into().unwrap()
}

const BLACK: [u8; 4] = [0, 0, 0, 255];
const WHITE: [u8; 4] = [255, 255, 255, 255];

#[test]
fn hello_names_the_protocol_threads_engine_and_operations() {
    let (status, body) = Worker::start().call(0, &[]);
    assert_eq!(status, OK);
    let word = |at: usize| u32::from_le_bytes(body[at..at + 4].try_into().unwrap());
    assert_eq!(word(0), 2, "protocol");
    assert!((1..=16).contains(&word(4)), "threads");
    assert_eq!(word(8), 12);
    assert_eq!(&body[12..24], b"hayro 0.10.0");
    assert_eq!(word(24), 4);
    assert_eq!(&body[28..], &[0, 1, 2, 3]);
}

#[test]
fn requests_in_flight_together_are_each_answered_by_tag() {
    let mut worker = Worker::start();
    let path = fixture("flight.pdf", &one_page_pdf());
    assert_eq!(worker.open(1, &path).0, OK);
    assert_eq!(worker.open(2, &path).0, OK);
    let sent: Vec<(u32, u16)> = (0..6)
        .map(|i| {
            let width = 20 + i as u16;
            (worker.send(2, &render_body(1 + i % 2, width, 10)), width)
        })
        .collect();
    let mut answered = Vec::new();
    for _ in 0..sent.len() {
        let (tag, status, body) = worker.receive();
        assert_eq!(status, OK);
        answered.push((tag, (body.len() - 1) / 40));
    }
    answered.sort();
    let expected: Vec<(u32, usize)> = sent.iter().map(|(t, w)| (*t, *w as usize)).collect();
    assert_eq!(
        answered, expected,
        "each reply is the size its own request asked for"
    );
}

#[test]
fn a_page_opens_with_its_size_and_draws_where_its_content_is() {
    let mut worker = Worker::start();
    let path = fixture("page.pdf", &one_page_pdf());
    let (status, body) = worker.open(7, &path);
    assert_eq!(status, OK);
    assert_eq!(
        body,
        [
            &1u32.to_le_bytes()[..],
            &200f32.to_le_bytes(),
            &100f32.to_le_bytes()
        ]
        .concat()
    );

    let (status, whole) = worker.render(7, 0, 1.0, 0.0, 0.0, 200, 100);
    assert_eq!(status, OK);
    assert_eq!(whole.len(), 200 * 100 * 4);
    assert_eq!(pixel(&whole, 200, 10, 75), BLACK);
    assert_eq!(pixel(&whole, 200, 150, 25), WHITE);

    let (_, window) = worker.render(7, 0, 1.0, 50.0, 50.0, 100, 50);
    for y in 0..50 {
        for x in 0..100 {
            assert_eq!(
                pixel(&window, 100, x, y),
                pixel(&whole, 200, 50 + x, 50 + y),
                "a window is the same pixels as the whole page at ({x}, {y})"
            );
        }
    }

    let (status, double) = worker.render(7, 0, 2.0, 0.0, 0.0, 400, 200);
    assert_eq!(status, OK);
    assert_eq!(pixel(&double, 400, 20, 150), BLACK);
    assert_eq!(pixel(&double, 400, 300, 50), WHITE);
}

#[test]
fn what_cannot_be_opened_or_drawn_says_why() {
    let mut worker = Worker::start();
    assert_eq!(
        worker.open(1, &fixture("junk.pdf", b"not a pdf!")).0,
        INVALID
    );
    assert_eq!(worker.open(1, "/no/such/file.pdf").0, IO);
    assert_eq!(worker.render(99, 0, 1.0, 0.0, 0.0, 10, 10).0, BAD_REQUEST);
    worker.open(2, &fixture("bounds.pdf", &one_page_pdf()));
    assert_eq!(worker.render(2, 1, 1.0, 0.0, 0.0, 10, 10).0, BAD_REQUEST);
    assert_eq!(
        worker.render(2, 0, 1.0, 0.0, 0.0, 5000, 5000).0,
        BAD_REQUEST
    );
    assert_eq!(
        worker.render(2, 0, f32::NAN, 0.0, 0.0, 10, 10).0,
        BAD_REQUEST
    );
    assert_eq!(worker.call(42, &[]).0, BAD_REQUEST);
    worker.call(3, &2u32.to_le_bytes());
    assert_eq!(
        worker.render(2, 0, 1.0, 0.0, 0.0, 10, 10).0,
        BAD_REQUEST,
        "closed"
    );
}

#[test]
fn the_worker_ends_when_its_input_does() {
    let Worker {
        mut child, input, ..
    } = Worker::start();
    drop(input);
    let deadline = Instant::now() + Duration::from_secs(2);
    loop {
        if let Some(status) = child.try_wait().unwrap() {
            assert_eq!(status.code(), Some(0));
            return;
        }
        assert!(
            Instant::now() < deadline,
            "still running 2 s after its input closed"
        );
        std::thread::sleep(Duration::from_millis(20));
    }
}

#[test]
fn a_document_renewed_along_the_way_draws_the_same_pixels() {
    let mut worker = Worker::start();
    let path = fixture("renewed.pdf", &one_page_pdf());
    assert_eq!(worker.open(4, &path).0, OK);
    let (_, first) = worker.render(4, 0, 1.0, 0.0, 0.0, 200, 100);
    // Past two renewals (every 50 renders, `store.rs`).
    for round in 1..120 {
        let (status, again) = worker.render(4, 0, 1.0, 0.0, 0.0, 200, 100);
        assert_eq!(status, OK, "render {round}");
        assert!(again == first, "render {round} draws what the first did");
    }
}

/// The worker's resident memory, from `/proc` (Linux only).
fn resident_mb(worker: &Worker) -> f64 {
    let status = std::fs::read_to_string(format!("/proc/{}/status", worker.child.id())).unwrap();
    let line = status
        .lines()
        .find(|line| line.starts_with("VmRSS:"))
        .unwrap();
    let kb: f64 = line.split_whitespace().nth(1).unwrap().parse().unwrap();
    kb / 1024.0
}

/// R111-120's measurement: every page of the PDF named by `WOKA_PDF_LONG` (the ISO spec, 756
/// pages) at 144 DPI, resident memory every 50 pages. Run by hand:
/// `WOKA_PDF_LONG=… cargo test --release -- --ignored --nocapture long_document_memory`.
#[test]
#[ignore]
fn long_document_memory() {
    let path = std::env::var("WOKA_PDF_LONG").expect("WOKA_PDF_LONG names a long PDF");
    let mut worker = Worker::start();
    let (status, body) = worker.open(1, &path);
    assert_eq!(status, OK);
    let pages = u32::from_le_bytes(body[0..4].try_into().unwrap());
    println!("page 0: {:.1} MB", resident_mb(&worker));
    let started = Instant::now();
    for page in 0..pages {
        let at = 4 + page as usize * 8;
        let width = f32::from_le_bytes(body[at..at + 4].try_into().unwrap());
        let height = f32::from_le_bytes(body[at + 4..at + 8].try_into().unwrap());
        let (w, h) = ((width * 2.0).ceil() as u16, (height * 2.0).ceil() as u16);
        let bytes = [
            &1u32.to_le_bytes()[..],
            &page.to_le_bytes(),
            &2f32.to_le_bytes(),
            &0f32.to_le_bytes(),
            &0f32.to_le_bytes(),
            &w.to_le_bytes(),
            &h.to_le_bytes(),
        ]
        .concat();
        assert_eq!(worker.call(2, &bytes).0, OK, "page {}", page + 1);
        if (page + 1) % 50 == 0 || page + 1 == pages {
            println!("page {}: {:.1} MB", page + 1, resident_mb(&worker));
        }
    }
    println!("{pages} pages in {:.1} s", started.elapsed().as_secs_f64());
}
