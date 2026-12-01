# -*- mode: python ; coding: utf-8 -*-
"""PyInstaller specification for TubeForge Studio Windows desktop executable."""

from PyInstaller.utils.hooks import collect_all, collect_data_files, collect_submodules

datas = [
    ("static", "static"),
    ("assets", "assets"),
]
binaries = []
hiddenimports = [
    "clr",
    "pythonnet",
    "clr_loader",
    "cffi",
    "multipart",
    "python_multipart",
    "uvicorn.logging",
    "uvicorn.loops.auto",
    "uvicorn.protocols.http.auto",
    "uvicorn.protocols.websockets.auto",
    "uvicorn.lifespan.on",
]

for pkg in ("imageio_ffmpeg", "certifi"):
    datas += collect_data_files(pkg)

wv_datas, wv_bins, wv_hidden = collect_all("webview")
datas += wv_datas
binaries += wv_bins
hiddenimports += wv_hidden

hiddenimports += collect_submodules("yt_dlp")
hiddenimports += collect_submodules("uvicorn")

a = Analysis(
    ["desktop.py"],
    pathex=[],
    binaries=binaries,
    datas=datas,
    hiddenimports=hiddenimports,
    hookspath=[],
    hooksconfig={},
    runtime_hooks=[],
    excludes=["pytest", "httpx"],
    noarchive=False,
    optimize=0,
)

pyz = PYZ(a.pure)

exe = EXE(
    pyz,
    a.scripts,
    [],
    exclude_binaries=True,
    name="TubeForgeStudio",
    debug=False,
    bootloader_ignore_signals=False,
    strip=False,
    upx=False,
    console=False,
    disable_windowed_traceback=False,
    argv_emulation=False,
    target_arch=None,
    codesign_identity=None,
    entitlements_file=None,
    icon="assets/tubeforge.ico",
)

coll = COLLECT(
    exe,
    a.binaries,
    a.datas,
    strip=False,
    upx=False,
    upx_exclude=[],
    name="TubeForgeStudio",
)
