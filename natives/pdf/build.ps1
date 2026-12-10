# Builds woka_pdf.exe (release, x64, static CRT) and copies it to desktopApp/appResources/windows-x64/.
# The toolchain is pinned by rust-toolchain.toml; rustup installs it on first use. Cargo finds the
# Visual Studio linker itself (the x64 C++ tools must be installed).
# Usage: ./build.ps1        Needs: rustup, Visual Studio with the x64 C++ tools.
$ErrorActionPreference = 'Stop'

$here = $PSScriptRoot
$dest = Join-Path $here '..\..\desktopApp\appResources\windows-x64'
$target = 'x86_64-pc-windows-msvc'

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) { throw 'cargo not found: install rustup' }

Push-Location $here
try {
    & rustup target add $target
    if ($LASTEXITCODE -ne 0) { throw "rustup target add failed ($LASTEXITCODE)" }
    # Static CRT: the exe needs no Visual C++ runtime on the user's machine.
    $env:RUSTFLAGS = '-C target-feature=+crt-static'
    & cargo build --release --locked --target $target
    if ($LASTEXITCODE -ne 0) { throw "cargo build failed ($LASTEXITCODE)" }
} finally {
    Remove-Item Env:\RUSTFLAGS -ErrorAction SilentlyContinue
    Pop-Location
}

New-Item -ItemType Directory -Force $dest | Out-Null
$exe = Join-Path $here "target\$target\release\woka_pdf.exe"
Copy-Item $exe $dest -Force
$copied = Join-Path (Resolve-Path $dest).Path 'woka_pdf.exe'
Write-Host "copied woka_pdf.exe -> $copied"
Write-Host "SHA-256 $((Get-FileHash $copied -Algorithm SHA256).Hash)"
Write-Host "size $((Get-Item $copied).Length) bytes"

# The imports, so a VCRUNTIME or MSVCP dependency is noticed (dumpbin is on PATH in a VS prompt).
if (Get-Command dumpbin -ErrorAction SilentlyContinue) { & dumpbin /nologo /dependents $copied }
