#!/usr/bin/env sh
# Builds woka_pdf (release) and copies it to desktopApp/appResources/<os>-<arch>/.
# The toolchain is pinned by rust-toolchain.toml; rustup installs it on first use.
# Usage: ./build.sh        Needs: rustup (cargo), network access to crates.io on the first build.
set -eu

here=$(cd "$(dirname "$0")" && pwd)

case "$(uname -s)" in
  Darwin) os=macos ;;
  Linux)  os=linux ;;
  *) echo "unsupported OS: $(uname -s) (use build.ps1 on Windows)" >&2; exit 1 ;;
esac

case "$(uname -m)" in
  arm64|aarch64) arch=arm64 ;;
  x86_64|amd64)  arch=x64 ;;
  *) echo "unsupported arch: $(uname -m)" >&2; exit 1 ;;
esac

cd "$here"
cargo build --release --locked

dest="$here/../../desktopApp/appResources/$os-$arch"
mkdir -p "$dest"
cp target/release/woka_pdf "$dest/"
chmod +x "$dest/woka_pdf"
echo "copied woka_pdf -> $dest"

# Show the dynamic dependencies so a non-system one is noticed, then the hash and the size.
if [ "$os" = macos ]; then otool -L "$dest/woka_pdf"; else ldd "$dest/woka_pdf" || true; fi
if command -v sha256sum >/dev/null; then sha256sum "$dest/woka_pdf"; else shasum -a 256 "$dest/woka_pdf"; fi
wc -c < "$dest/woka_pdf"
