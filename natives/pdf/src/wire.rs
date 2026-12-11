//! The worker's framing, little-endian (`README.md`, "Protocol"). Requests may arrive before
//! earlier ones are answered; each reply carries its request's tag.

use std::io::{self, Read, Write};

pub const PROTOCOL: u32 = 7;

/// The operations this worker answers, as `HELLO` lists them.
pub const OPS: [u8; 8] = [0, 1, 2, 3, 4, 5, 6, 7];

/// A request frame larger than this is the two sides out of step, not a real request: the
/// largest real one is an `OPEN` with a long path and a password.
pub const MAX_REQUEST: u32 = 64 * 1024;

pub const OK: u8 = 0;
pub const PASSWORD: u8 = 1;
pub const INVALID: u8 = 2;
pub const IO: u8 = 3;
pub const BAD_REQUEST: u8 = 4;
pub const PANIC: u8 = 5;

#[derive(Debug, PartialEq)]
pub enum Request {
    Hello,
    Open {
        doc: u32,
        path: String,
        password: String,
    },
    Render {
        doc: u32,
        page: u32,
        scale: f32,
        left: f32,
        top: f32,
        width: u16,
        height: u16,
    },
    Close {
        doc: u32,
    },
    /// A page's text and glyph boxes (R111-103).
    Text {
        doc: u32,
        page: u32,
    },
    /// A page's links and where they go (R111-130).
    Links {
        doc: u32,
        page: u32,
    },
    /// The document's outline (R111-131).
    Outline {
        doc: u32,
    },
    /// Where a page draws its pictures, for night reading (R111-132).
    Images {
        doc: u32,
        page: u32,
    },
    /// An op this worker does not know, or a body that does not parse: answered `BAD_REQUEST`.
    Unknown,
}

/// The next request and its tag; `None` when the input ends cleanly between frames.
pub fn read_request(input: &mut impl Read) -> io::Result<Option<(u32, Request)>> {
    let mut length = [0u8; 4];
    let mut got = 0;
    while got < 4 {
        let n = input.read(&mut length[got..])?;
        if n == 0 {
            return if got == 0 {
                Ok(None)
            } else {
                Err(cut("frame length"))
            };
        }
        got += n;
    }
    let length = u32::from_le_bytes(length);
    if !(5..=MAX_REQUEST).contains(&length) {
        return Err(io::Error::new(
            io::ErrorKind::InvalidData,
            format!("frame of {length} bytes"),
        ));
    }
    let mut frame = vec![0u8; length as usize];
    input.read_exact(&mut frame).map_err(|_| cut("frame"))?;
    let tag = u32::from_le_bytes(frame[1..5].try_into().unwrap());
    let body = Body {
        bytes: &frame[5..],
        at: 0,
    };
    Ok(Some((
        tag,
        parse(frame[0], body).unwrap_or(Request::Unknown),
    )))
}

pub fn write_reply(output: &mut impl Write, tag: u32, status: u8, body: &[u8]) -> io::Result<()> {
    let length = (4 + 1 + body.len()) as u32;
    output.write_all(&length.to_le_bytes())?;
    output.write_all(&tag.to_le_bytes())?;
    output.write_all(&[status])?;
    output.write_all(body)?;
    output.flush()
}

fn parse(op: u8, mut body: Body) -> Option<Request> {
    let request = match op {
        0 => Request::Hello,
        1 => Request::Open {
            doc: body.u32()?,
            path: body.text()?,
            password: body.text()?,
        },
        2 => Request::Render {
            doc: body.u32()?,
            page: body.u32()?,
            scale: body.f32()?,
            left: body.f32()?,
            top: body.f32()?,
            width: body.u16()?,
            height: body.u16()?,
        },
        3 => Request::Close { doc: body.u32()? },
        4 => Request::Text {
            doc: body.u32()?,
            page: body.u32()?,
        },
        5 => Request::Links {
            doc: body.u32()?,
            page: body.u32()?,
        },
        6 => Request::Outline { doc: body.u32()? },
        7 => Request::Images {
            doc: body.u32()?,
            page: body.u32()?,
        },
        _ => return None,
    };
    body.done().then_some(request)
}

fn cut(what: &str) -> io::Error {
    io::Error::new(
        io::ErrorKind::UnexpectedEof,
        format!("input ended inside a {what}"),
    )
}

struct Body<'a> {
    bytes: &'a [u8],
    at: usize,
}

impl Body<'_> {
    fn take(&mut self, n: usize) -> Option<&[u8]> {
        let slice = self.bytes.get(self.at..self.at.checked_add(n)?)?;
        self.at += n;
        Some(slice)
    }
    fn u16(&mut self) -> Option<u16> {
        Some(u16::from_le_bytes(self.take(2)?.try_into().ok()?))
    }
    fn u32(&mut self) -> Option<u32> {
        Some(u32::from_le_bytes(self.take(4)?.try_into().ok()?))
    }
    fn f32(&mut self) -> Option<f32> {
        Some(f32::from_le_bytes(self.take(4)?.try_into().ok()?))
    }
    fn text(&mut self) -> Option<String> {
        let n = self.u32()? as usize;
        String::from_utf8(self.take(n)?.to_vec()).ok()
    }
    fn done(&self) -> bool {
        self.at == self.bytes.len()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn frame(op: u8, tag: u32, body: &[u8]) -> Vec<u8> {
        let mut out = ((5 + body.len()) as u32).to_le_bytes().to_vec();
        out.push(op);
        out.extend(tag.to_le_bytes());
        out.extend(body);
        out
    }

    fn text(s: &str) -> Vec<u8> {
        let mut out = (s.len() as u32).to_le_bytes().to_vec();
        out.extend(s.as_bytes());
        out
    }

    fn one(bytes: &[u8]) -> io::Result<Option<(u32, Request)>> {
        read_request(&mut &bytes[..])
    }

    #[test]
    fn every_request_round_trips_through_bytes() {
        assert_eq!(one(&frame(0, 7, &[])).unwrap(), Some((7, Request::Hello)));
        let open = [
            9u32.to_le_bytes().to_vec(),
            text("C:/Документы/a.pdf"),
            text("пароль"),
        ]
        .concat();
        assert_eq!(
            one(&frame(1, 8, &open)).unwrap(),
            Some((
                8,
                Request::Open {
                    doc: 9,
                    path: "C:/Документы/a.pdf".into(),
                    password: "пароль".into()
                }
            ))
        );
        let render = [
            &3u32.to_le_bytes()[..],
            &4u32.to_le_bytes(),
            &1.5f32.to_le_bytes(),
            &10f32.to_le_bytes(),
            &20f32.to_le_bytes(),
            &300u16.to_le_bytes(),
            &200u16.to_le_bytes(),
        ]
        .concat();
        assert_eq!(
            one(&frame(2, 1, &render)).unwrap(),
            Some((
                1,
                Request::Render {
                    doc: 3,
                    page: 4,
                    scale: 1.5,
                    left: 10.0,
                    top: 20.0,
                    width: 300,
                    height: 200
                }
            ))
        );
        assert_eq!(
            one(&frame(3, 2, &5u32.to_le_bytes())).unwrap(),
            Some((2, Request::Close { doc: 5 }))
        );
        let text = [5u32.to_le_bytes(), 6u32.to_le_bytes()].concat();
        assert_eq!(
            one(&frame(4, 3, &text)).unwrap(),
            Some((3, Request::Text { doc: 5, page: 6 }))
        );
        assert_eq!(
            one(&frame(5, 4, &text)).unwrap(),
            Some((4, Request::Links { doc: 5, page: 6 }))
        );
        assert_eq!(
            one(&frame(6, 5, &5u32.to_le_bytes())).unwrap(),
            Some((5, Request::Outline { doc: 5 }))
        );
        assert_eq!(
            one(&frame(7, 6, &text)).unwrap(),
            Some((6, Request::Images { doc: 5, page: 6 }))
        );
    }

    #[test]
    fn an_unknown_op_or_a_body_of_the_wrong_size_is_unknown() {
        assert_eq!(
            one(&frame(42, 1, &[])).unwrap(),
            Some((1, Request::Unknown))
        );
        assert_eq!(
            one(&frame(3, 1, &[1, 2])).unwrap(),
            Some((1, Request::Unknown))
        );
        assert_eq!(
            one(&frame(3, 1, &[0; 8])).unwrap(),
            Some((1, Request::Unknown))
        );
    }

    #[test]
    fn a_clean_end_is_none_and_a_frame_cut_short_is_an_error() {
        assert_eq!(one(&[]).unwrap(), None);
        assert!(one(&[9, 0]).is_err());
        let whole = frame(3, 1, &5u32.to_le_bytes());
        assert!(one(&whole[..whole.len() - 1]).is_err());
        assert!(one(&(MAX_REQUEST + 1).to_le_bytes()).is_err());
    }

    #[test]
    fn a_reply_carries_its_length_tag_status_and_body() {
        let mut out = Vec::new();
        write_reply(&mut out, 0x01020304, PANIC, &[9, 9]).unwrap();
        assert_eq!(out, vec![7, 0, 0, 0, 4, 3, 2, 1, PANIC, 9, 9]);
    }
}
