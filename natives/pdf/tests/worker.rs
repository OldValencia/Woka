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

/// What `pages_pdf` draws on every page: its lower-left 100 × 50 pt filled black.
const BLACK_CORNER: &str = "0 0 0 rg 0 0 100 50 re f";

/// A PDF of `objects`, numbered from 1, the first the catalog, xref offsets computed.
fn pdf_of(objects: &[String]) -> Vec<u8> {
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

/// A stream object of `data`, with `entries` added to its dictionary.
fn stream(entries: &str, data: &str) -> String {
    format!(
        "<< /Length {} {entries} >>\nstream\n{data}\nendstream",
        data.len()
    )
}

/// `n` pages of 200 × 100 pt, each drawing `content`.
fn pages_pdf(n: usize, content: &str) -> Vec<u8> {
    let kids: Vec<String> = (0..n).map(|i| format!("{} 0 R", 3 + 2 * i)).collect();
    let mut objects = vec![
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        format!("<< /Type /Pages /Kids [{}] /Count {n} >>", kids.join(" ")),
    ];
    for i in 0..n {
        objects.push(format!(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents {} 0 R >>",
            4 + 2 * i
        ));
        objects.push(stream("", content));
    }
    pdf_of(&objects)
}

/// One 200 × 100 pt page with "Hi there" in Helvetica, 20 pt, its baseline 40 pt up from 10 pt in.
fn text_pdf() -> Vec<u8> {
    pdf_of(&[
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R \
         /Resources << /Font << /F1 5 0 R >> >> >>"
            .to_string(),
        stream("", "BT /F1 20 Tf 10 40 Td (Hi there) Tj ET"),
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>".to_string(),
    ])
}

/// A `TEXT` reply as (text, left, top, right, bottom) per glyph.
fn glyphs(body: &[u8]) -> Vec<(String, [f32; 4])> {
    let word = |at: usize| u32::from_le_bytes(body[at..at + 4].try_into().unwrap()) as usize;
    let mut at = 4;
    (0..word(0))
        .map(|_| {
            let length = word(at);
            let text = String::from_utf8(body[at + 4..at + 4 + length].to_vec()).unwrap();
            at += 4 + length;
            let sides = [0, 1, 2, 3]
                .map(|i| f32::from_le_bytes(body[at + 4 * i..at + 4 * i + 4].try_into().unwrap()));
            at += 16;
            (text, sides)
        })
        .collect()
}

/// Two 200 × 100 pt pages; the first has a link of each kind the worker reads, and a `/Launch`
/// link it leaves out.
fn links_pdf() -> Vec<u8> {
    let annots = [
        "<< /Subtype /Link /Rect [10 10 50 30] /Dest [5 0 R /XYZ 0 80 null] >>",
        "<< /Subtype /Link /Rect [60 10 100 30] /A << /S /GoTo /D [5 0 R /Fit] >> >>",
        "<< /Subtype /Link /Rect [110 10 150 30] /Dest (chapter) >>",
        "<< /Subtype /Link /Rect [160 10 190 30] /A << /S /URI /URI (https://example.com/a) >> >>",
        "<< /Subtype /Link /Rect [10 60 50 90] /A << /S /Launch /F (calc.exe) >> >>",
        "<< /Subtype /Link /Rect [100 90 60 60] /Dest /old >>",
    ];
    pdf_of(&[
        "<< /Type /Catalog /Pages 2 0 R /Dests << /old [3 0 R /XYZ null null null] >> \
         /Names << /Dests << /Kids [<< /Limits [(a) (d)] \
         /Names [(apple) [3 0 R /Fit] (chapter) << /D [5 0 R /FitH 50] >>] >>] >> >> >>"
            .to_string(),
        "<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>".to_string(),
        format!(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R /Annots [{}] >>",
            annots.join(" ")
        ),
        stream("", ""),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 6 0 R >>".to_string(),
        stream("", ""),
    ])
}

/// A link of a `LINKS` reply: its sides, and its target page and top or its URI.
#[derive(Debug, PartialEq)]
enum Link {
    Place([f32; 4], u32, Option<f32>),
    Uri([f32; 4], String),
}

fn links(body: &[u8]) -> Vec<Link> {
    let word = |at: usize| u32::from_le_bytes(body[at..at + 4].try_into().unwrap());
    let float = |at: usize| f32::from_le_bytes(body[at..at + 4].try_into().unwrap());
    let mut at = 4;
    let links = (0..word(0))
        .map(|_| {
            let sides = [0, 1, 2, 3].map(|i| float(at + 4 * i));
            at += 17;
            match body[at - 1] {
                0 => {
                    at += 8;
                    let top = Some(float(at - 4)).filter(|top| !top.is_nan());
                    Link::Place(sides, word(at - 8), top)
                }
                _ => {
                    let length = word(at) as usize;
                    at += 4 + length;
                    let uri = String::from_utf8(body[at - length..at].to_vec()).unwrap();
                    Link::Uri(sides, uri)
                }
            }
        })
        .collect();
    assert_eq!(at, body.len(), "the reply ends with its last link");
    links
}

/// Two 200 × 100 pt pages and an outline: "Summary" → page 1, "Détails" (UTF-16BE) → a named
/// destination on page 2, and "Costs" → a `/GoTo` on page 2, the first child of both. "Détails"'
/// `/Next` loops back to "Summary", which hayro itself refuses to resolve up its own chain; "Costs",
/// reached twice, is the worker's to stop.
fn outline_pdf() -> Vec<u8> {
    pdf_of(&[
        "<< /Type /Catalog /Pages 2 0 R /Outlines 7 0 R \
         /Names << /Dests << /Names [(two) [5 0 R /XYZ 0 60 0]] >> >> >>"
            .to_string(),
        "<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R >>".to_string(),
        stream("", ""),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 6 0 R >>".to_string(),
        stream("", ""),
        "<< /Type /Outlines /First 8 0 R /Last 9 0 R >>".to_string(),
        "<< /Title (Summary) /Dest [3 0 R /Fit] /Parent 7 0 R /First 10 0 R /Next 9 0 R >>"
            .to_string(),
        "<< /Title <FEFF004400E9007400610069006C0073> /Dest (two) /Parent 7 0 R /First 10 0 R \
         /Next 8 0 R >>"
            .to_string(),
        "<< /Title (Costs) /A << /S /GoTo /D [5 0 R /FitH 30] >> /Parent 9 0 R >>".to_string(),
    ])
}

/// An `OUTLINE` reply as (level, title, page, top) per entry.
fn entries(body: &[u8]) -> Vec<(u8, String, u32, Option<f32>)> {
    let word = |at: usize| u32::from_le_bytes(body[at..at + 4].try_into().unwrap());
    let mut at = 4;
    let entries = (0..word(0))
        .map(|_| {
            let level = body[at];
            let length = word(at + 1) as usize;
            let title = String::from_utf8(body[at + 5..at + 5 + length].to_vec()).unwrap();
            at += 5 + length + 8;
            let top = f32::from_le_bytes(body[at - 4..at].try_into().unwrap());
            (
                level,
                title,
                word(at - 8),
                Some(top).filter(|t| !t.is_nan()),
            )
        })
        .collect();
    assert_eq!(at, body.len(), "the reply ends with its last entry");
    entries
}

/// One 200 × 100 pt page with a 4 × 4 grey image drawn at (10, 10)–(60, 35) in PDF space, the same
/// image at (100, 10)–(150, 35) under a clip of x 100–125, and a stencil mask at (140, 60)–(190, 85).
fn pictures_pdf() -> Vec<u8> {
    let grey = "/Type /XObject /Subtype /Image /Width 4 /Height 4 /ColorSpace /DeviceGray                 /BitsPerComponent 8 /Filter /ASCIIHexDecode";
    let mask = "/Type /XObject /Subtype /Image /Width 8 /Height 1 /ImageMask true                 /BitsPerComponent 1 /Filter /ASCIIHexDecode";
    pdf_of(&[
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100]          /Resources << /XObject << /Im0 5 0 R /Mk 6 0 R >> >> /Contents 4 0 R >>"
            .to_string(),
        stream(
            "",
            "q 50 0 0 25 10 10 cm /Im0 Do Q              q 100 0 25 100 re W n 50 0 0 25 100 10 cm /Im0 Do Q              q 50 0 0 25 140 60 cm /Mk Do Q",
        ),
        stream(grey, &format!("{}>", "80".repeat(16))),
        stream(mask, "AA>"),
    ])
}

/// An `IMAGES` reply as `[left, top, right, bottom]` per rectangle.
fn rectangles(body: &[u8]) -> Vec<[f32; 4]> {
    let count = u32::from_le_bytes(body[0..4].try_into().unwrap()) as usize;
    assert_eq!(
        body.len(),
        4 + count * 16,
        "the reply ends with its last rectangle"
    );
    (0..count)
        .map(|i| {
            let at = 4 + i * 16;
            [0, 4, 8, 12].map(|o| f32::from_le_bytes(body[at + o..at + o + 4].try_into().unwrap()))
        })
        .collect()
}

/// One 200 × 100 pt page covered by a 16 × 16 grey image, its left half a gradient and its right
/// half a checker: what a scan is to the resampling that R111-003 saw seam.
fn image_page_pdf() -> Vec<u8> {
    let samples: String = (0..16)
        .flat_map(|y| {
            (0..16).map(move |x| match x < 8 {
                true => format!("{:02x}", (x * 16 + y * 8) % 256),
                false => format!("{:02x}", if (x + y) % 2 == 0 { 0 } else { 255 }),
            })
        })
        .collect();
    let image = "/Type /XObject /Subtype /Image /Width 16 /Height 16 /ColorSpace /DeviceGray \
                 /BitsPerComponent 8 /Filter /ASCIIHexDecode";
    pdf_of(&[
        "<< /Type /Catalog /Pages 2 0 R >>".to_string(),
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".to_string(),
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] \
         /Resources << /XObject << /Im0 5 0 R >> >> /Contents 4 0 R >>"
            .to_string(),
        stream("", "q 200 0 0 100 0 0 cm /Im0 Do Q"),
        stream(image, &format!("{samples}>")),
    ])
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
    assert_eq!(word(0), 7, "protocol");
    assert!((1..=16).contains(&word(4)), "threads");
    assert_eq!(word(8), 12);
    assert_eq!(&body[12..24], b"hayro 0.10.0");
    assert_eq!(word(24), 8);
    assert_eq!(&body[28..], &[0, 1, 2, 3, 4, 5, 6, 7]);
}

#[test]
fn requests_in_flight_together_are_each_answered_by_tag() {
    let mut worker = Worker::start();
    let path = fixture("flight.pdf", &pages_pdf(1, BLACK_CORNER));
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
    let path = fixture("page.pdf", &pages_pdf(1, BLACK_CORNER));
    let (status, body) = worker.open(7, &path);
    assert_eq!(status, OK);
    assert_eq!(
        body,
        [
            &1u32.to_le_bytes()[..],
            &200f32.to_le_bytes(),
            &100f32.to_le_bytes(),
            &0u32.to_le_bytes()
        ]
        .concat(),
        "one page, 200 × 100 pt, nothing restricted"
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
fn a_page_answers_its_text_with_each_glyphs_box() {
    let mut worker = Worker::start();
    let path = fixture("text.pdf", &text_pdf());
    assert_eq!(worker.open(1, &path).0, OK);
    let page = |n: u32| [&1u32.to_le_bytes()[..], &n.to_le_bytes()].concat();
    let (status, body) = worker.call(4, &page(0));
    assert_eq!(status, OK);
    let glyphs = glyphs(&body);
    let text: String = glyphs.iter().map(|(text, _)| text.as_str()).collect();
    assert_eq!(text, "Hi there");
    let [left, top, right, bottom] = glyphs[0].1;
    assert!((left - 10.0).abs() < 0.5, "H starts 10 pt in: {left}");
    assert!(
        (top - 44.0).abs() < 0.5,
        "the em's top, 16 pt above the baseline at 60: {top}"
    );
    assert!(
        (bottom - 64.0).abs() < 0.5,
        "its descent, 4 pt below: {bottom}"
    );
    assert!(
        right > left && right < glyphs[1].1[0] + 0.5,
        "H ends where i starts"
    );
    assert_eq!(
        worker.call(4, &page(1)).0,
        BAD_REQUEST,
        "a page it does not have"
    );
}

#[test]
fn a_page_answers_its_links_with_where_each_goes() {
    let mut worker = Worker::start();
    let path = fixture("links.pdf", &links_pdf());
    assert_eq!(worker.open(1, &path).0, OK);
    let page = |n: u32| [&1u32.to_le_bytes()[..], &n.to_le_bytes()].concat();
    let (status, body) = worker.call(5, &page(0));
    assert_eq!(status, OK);
    assert_eq!(
        links(&body),
        vec![
            Link::Place([10.0, 70.0, 50.0, 90.0], 1, Some(20.0)),
            Link::Place([60.0, 70.0, 100.0, 90.0], 1, None),
            Link::Place([110.0, 70.0, 150.0, 90.0], 1, Some(50.0)),
            Link::Uri([160.0, 70.0, 190.0, 90.0], "https://example.com/a".into()),
            Link::Place([60.0, 10.0, 100.0, 40.0], 0, None),
        ],
        "y down; the named one through the tree, the old one through /Dests, /Launch left out"
    );
    let (status, body) = worker.call(5, &page(1));
    assert_eq!((status, links(&body)), (OK, vec![]), "a page without links");
    assert_eq!(
        worker.call(5, &page(2)).0,
        BAD_REQUEST,
        "a page it does not have"
    );
}

#[test]
fn a_document_answers_its_outline_depth_first() {
    let mut worker = Worker::start();
    assert_eq!(
        worker.open(1, &fixture("outline.pdf", &outline_pdf())).0,
        OK
    );
    let (status, body) = worker.call(6, &1u32.to_le_bytes());
    assert_eq!(status, OK);
    assert_eq!(
        entries(&body),
        vec![
            (0, "Summary".to_string(), 0, None),
            (1, "Costs".to_string(), 1, Some(70.0)),
            (0, "Détails".to_string(), 1, Some(40.0)),
        ],
        "children before the next sibling; Costs once; the loop back to Summary ends the walk"
    );
    assert_eq!(
        worker.open(2, &fixture("bare.pdf", &pages_pdf(1, ""))).0,
        OK
    );
    let (status, body) = worker.call(6, &2u32.to_le_bytes());
    assert_eq!((status, entries(&body)), (OK, vec![]), "no /Outlines");
    assert_eq!(
        worker.call(6, &9u32.to_le_bytes()).0,
        BAD_REQUEST,
        "a document it does not hold"
    );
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
    worker.open(2, &fixture("bounds.pdf", &pages_pdf(1, BLACK_CORNER)));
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
    let path = fixture("renewed.pdf", &pages_pdf(60, BLACK_CORNER));
    assert_eq!(worker.open(4, &path).0, OK);
    let (_, first) = worker.render(4, 0, 1.0, 0.0, 0.0, 200, 100);
    // Past a renewal (every 50 different pages, `store.rs`).
    for page in 1..60 {
        assert_eq!(worker.render(4, page, 1.0, 0.0, 0.0, 200, 100).0, OK);
    }
    let (status, again) = worker.render(4, 0, 1.0, 0.0, 0.0, 200, 100);
    assert_eq!(status, OK);
    assert!(
        again == first,
        "page 1 draws after the renewal what it did before"
    );
}

/// The side of a deep zoom's tile (R111-123).
const TILE: usize = 512;

/// Page `page` of `doc` at `scale`, `width` × `height` px, drawn in `TILE`-sided tiles and stitched.
fn stitched(
    worker: &mut Worker,
    doc: u32,
    page: u32,
    scale: f32,
    width: usize,
    height: usize,
) -> Vec<u8> {
    let mut whole = vec![0u8; width * height * 4];
    for top in (0..height).step_by(TILE) {
        for left in (0..width).step_by(TILE) {
            let (w, h) = (TILE.min(width - left), TILE.min(height - top));
            let (status, tile) = worker.render(
                doc,
                page,
                scale,
                left as f32,
                top as f32,
                w as u16,
                h as u16,
            );
            assert_eq!(status, OK, "the tile at ({left}, {top})");
            for y in 0..h {
                let at = ((top + y) * width + left) * 4;
                whole[at..at + w * 4].copy_from_slice(&tile[y * w * 4..(y + 1) * w * 4]);
            }
        }
    }
    whole
}

/// How many pixels of `a` and `b` differ, and by how many levels at most in one channel.
fn difference(a: &[u8], b: &[u8]) -> (usize, u8) {
    let pixels = a.chunks(4).zip(b.chunks(4)).filter(|(p, q)| p != q).count();
    let most = a
        .iter()
        .zip(b)
        .map(|(p, q)| p.abs_diff(*q))
        .max()
        .unwrap_or(0);
    (pixels, most)
}

/// R111-123's seams: a page drawn in tiles is the page drawn whole, to the pixel on vectors and
/// within 2 levels on an image (R111-003 saw single columns of a scan differ).
#[test]
fn tiles_stitch_to_the_whole_page() {
    let mut worker = Worker::start();
    let pages = [
        (
            "vector",
            fixture("seams-vector.pdf", &pages_pdf(1, BLACK_CORNER)),
        ),
        ("image", fixture("seams-image.pdf", &image_page_pdf())),
    ];
    for (doc, (kind, path)) in pages.iter().enumerate() {
        let doc = doc as u32 + 1;
        assert_eq!(worker.open(doc, path).0, OK);
        let (status, whole) = worker.render(doc, 0, 8.0, 0.0, 0.0, 1600, 800);
        assert_eq!(status, OK);
        assert!(whole.chunks(4).any(|p| p != WHITE), "the {kind} page draws");
        let tiles = stitched(&mut worker, doc, 0, 8.0, 1600, 800);
        let (pixels, most) = difference(&whole, &tiles);
        println!("{kind}: {pixels} of 1280000 pixels differ, by {most} levels at most");
        match *kind {
            "vector" => assert_eq!(pixels, 0, "vector tiles stitch to the pixel"),
            _ => assert!(most <= 2, "image tiles differ by {most} levels"),
        }
    }
}

/// The same over page 1 of the PDF named by `WOKA_PDF_SCAN` at 6×, cut to 4096 px a side, with the
/// share of differing pixels on the seams and inside the tiles. Run by hand:
/// `WOKA_PDF_SCAN=… cargo test --release -- --ignored --nocapture tiles_stitch_on_a_scan`.
#[test]
#[ignore]
fn tiles_stitch_on_a_scan() {
    let path = std::env::var("WOKA_PDF_SCAN").expect("WOKA_PDF_SCAN names a scanned PDF");
    let mut worker = Worker::start();
    let (status, body) = worker.open(1, &path);
    assert_eq!(status, OK);
    let width = f32::from_le_bytes(body[4..8].try_into().unwrap());
    let height = f32::from_le_bytes(body[8..12].try_into().unwrap());
    let (w, h) = (
        ((width * 6.0) as usize).min(4096),
        ((height * 6.0) as usize).min(4096),
    );
    let (status, whole) = worker.render(1, 0, 6.0, 0.0, 0.0, w as u16, h as u16);
    assert_eq!(status, OK);
    let tiles = stitched(&mut worker, 1, 0, 6.0, w, h);
    let (pixels, most) = difference(&whole, &tiles);
    println!(
        "scan {w} × {h}: {pixels} of {} pixels differ, by {most} levels at most",
        w * h
    );
    // A seam would be a line of differences; a resampling phase is spread over the whole tile.
    let on_seam = |x: usize, y: usize| {
        (x > 0 && x < w - 1 && matches!(x % TILE, 0 | 511))
            || (y > 0 && y < h - 1 && matches!(y % TILE, 0 | 511))
    };
    let mut counts = [[0usize; 2]; 2];
    for y in 0..h {
        for x in 0..w {
            let at = (y * w + x) * 4;
            let differs = whole[at..at + 4] != tiles[at..at + 4];
            counts[on_seam(x, y) as usize][differs as usize] += 1;
        }
    }
    for (name, [same, differ]) in [("inside a tile", counts[0]), ("at a seam", counts[1])] {
        let share = 100.0 * differ as f64 / (same + differ) as f64;
        println!(
            "{name}: {differ} of {} pixels differ, {share:.2} %",
            same + differ
        );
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

#[test]
fn a_page_answers_where_its_pictures_are_drawn() {
    let mut worker = Worker::start();
    assert_eq!(
        worker.open(1, &fixture("pictures.pdf", &pictures_pdf())).0,
        OK
    );
    let page = [1u32.to_le_bytes(), 0u32.to_le_bytes()].concat();
    let (status, body) = worker.call(7, &page);
    assert_eq!(status, OK);
    assert_eq!(
        rectangles(&body),
        vec![[10.0, 65.0, 60.0, 90.0], [100.0, 65.0, 125.0, 90.0]],
        "y down; the second cut by its clip; the stencil mask is ink, not a picture"
    );
    assert_eq!(
        worker
            .open(2, &fixture("no-pictures.pdf", &pages_pdf(1, "")))
            .0,
        OK
    );
    let none = [2u32.to_le_bytes(), 0u32.to_le_bytes()].concat();
    let (status, body) = worker.call(7, &none);
    assert_eq!(
        (status, rectangles(&body)),
        (OK, vec![]),
        "a page with no image"
    );
    let past = [1u32.to_le_bytes(), 5u32.to_le_bytes()].concat();
    assert_eq!(
        worker.call(7, &past).0,
        BAD_REQUEST,
        "a page it does not have"
    );
}
