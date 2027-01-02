# -*- coding: utf-8 -*-
"""
悦听启动图标生成（对齐 Lumi adaptive-icon 三层结构）。
源图：source.webp（浅粉底 + 墨绿「屋顶盖/翻开书本」图形）。
产出：
  - mipmap-*/ic_launcher_foreground.png      白天前景（墨绿 #296158，透明底）
  - mipmap-night-*/ic_launcher_foreground.png 黑夜前景（暖白 #F2EDE7，透明底）
背景层由 drawable/ic_launcher_background_light|dark.xml 矢量纯色提供；
adaptive 描述见 mipmap-anydpi-v26 / mipmap-night-anydpi-v26/ic_launcher.xml。
minSdk 26，无需传统 48dp 整图兜底。
"""
from PIL import Image
import os

SRC = r"E:\dev\NovelDesk\iconsrc\source.webp"
RES = r"E:\dev\NovelDesk\androidApp\src\main\res"

# adaptive icon 108dp 基准各密度像素
DENSITIES = {
    "mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432,
}
INK = (41, 97, 88)       # 白天前景墨绿
PALE = (242, 237, 231)  # 黑夜前景暖白
SAFE_RATIO = 0.62       # 前景占安全区比例（108dp 安全区 66dp）

im = Image.open(SRC).convert("RGB")
w, h = im.size
px = im.load()

# 1) 墨绿图形掩膜 + 包围盒
mask = Image.new("L", (w, h), 0)
mp = mask.load()
minx, miny, maxx, maxy = w, h, 0, 0
for y in range(h):
    for x in range(w):
        r, g, b = px[x, y]
        if g > r + 12 and g >= b - 6 and r < 120:
            mp[x, y] = 255
            minx, maxx = min(minx, x), max(maxx, x)
            miny, maxy = min(miny, y), max(maxy, y)

fg = Image.new("RGBA", (maxx - minx, maxy - miny), (0, 0, 0, 0))
fp = fg.load()
for y in range(miny, maxy):
    for x in range(minx, maxx):
        if mp[x, y]:
            fp[x - minx, y - miny] = px[x, y] + (255,)


def recolor(img, rgb):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    op, ip = out.load(), img.load()
    for y in range(img.height):
        for x in range(img.width):
            a = ip[x, y][3]
            if a:
                op[x, y] = rgb + (a,)
    return out


def render(color, night):
    fg_col = recolor(fg, color)
    for d, size in DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{d}" if not night else f"mipmap-night-{d}")
        os.makedirs(folder, exist_ok=True)
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        tw = int(size * SAFE_RATIO)
        th = int(fg_col.height * tw / fg_col.width)
        fg_r = fg_col.resize((tw, th), Image.LANCZOS)
        canvas.alpha_composite(fg_r, ((size - tw) // 2, (size - th) // 2))
        canvas.save(os.path.join(folder, "ic_launcher_foreground.png"))


render(INK, night=False)
render(PALE, night=True)
print("icons ok")
