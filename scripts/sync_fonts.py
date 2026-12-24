#!/usr/bin/env python3
"""
一键同步原项目字体到 app/src/main/assets/fonts/（完全离线，无需 Google Play 服务）。
依赖：pip install fonttools brotli
用法：python3 scripts/sync_fonts.py
"""
import io
import urllib.request
from pathlib import Path

try:
    from fontTools.ttLib import TTFont
except ImportError:
    raise SystemExit("请先安装依赖：pip install fonttools brotli")

OUT_DIR = Path(__file__).resolve().parent.parent / "app/src/main/assets/fonts"
OUT_DIR.mkdir(parents=True, exist_ok=True)

BASE = "https://raw.githubusercontent.com/Wynstella/better-music-party/main/music-party/public/fonts"

WOFF2_MAP = {
    "BodoniModaVF.woff2": "BodoniModa-Regular.ttf",
    "OutfitVF.woff2": "Outfit-Regular.ttf",
    "ShipporiMincho-Medium.woff2": "ShipporiMincho-Medium.ttf",
    "ShipporiMincho-Bold.woff2": "ShipporiMincho-Bold.ttf",
}

for src_name, dst_name in WOFF2_MAP.items():
    url = f"{BASE}/{src_name}"
    print(f"Downloading {src_name} -> {dst_name} ...")
    data = urllib.request.urlopen(url, timeout=30).read()
    font = TTFont(io.BytesIO(data))
    font.flavor = None
    font.save(OUT_DIR / dst_name)

print(f"完成！字体已写入 {OUT_DIR}")
print("提示：如需中文字体离线打包，可将 NotoSerifSC-Regular.ttf / NotoSansSC-Regular.ttf 放入同一目录。")
