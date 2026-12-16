#!/usr/bin/env python3
"""按 v1.1 布局参数(dp)画示意图 dist/layout-preview.png, 对照真机截图自查。"""
import os
from PIL import Image, ImageDraw, ImageFont

S = 3  # px per dp
W = 412  # dp, 主流手机宽
TOP, KEY_H, GAP, PAD = 81, 48, 1.5, 3  # 0.0.17 两行顶栏常驻
BOTTOM_SAFE = 16
H = TOP + 1 + 4 * KEY_H + 2 * PAD + BOTTOM_SAFE
img = Image.new("RGB", (W * S, H * S), (244, 248, 254))
d = ImageDraw.Draw(img)
def font(size):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
              "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"):
        if os.path.exists(p):
            try: return ImageFont.truetype(p, int(size * S))
            except Exception: pass
    return ImageFont.load_default()
BLUE, INK, SUB, LINE = (47,127,208), (22,50,79), (185,207,232), (214,228,245)

# 顶栏: 组词 + 候选 + 图标
d.text((8*S, 14*S), "dazi", fill=BLUE, font=font(11))
x = 48
for i, w in enumerate(["打字","大字","大事","达孜","大","打"]):
    d.text((x*S, 11*S), w, fill=BLUE if i == 0 else INK, font=font(13))
    x += 18 + len(w) * 15
# 语音胶囊 + 剪贴板/设置/收起小图标
d.rounded_rectangle([(W-150)*S, 6*S, (W-122)*S, 36*S], radius=15*S, fill=(255,255,255), outline=LINE, width=2)
d.text(((W-136)*S, 21*S), "mic", fill=INK, font=font(8), anchor="mm")
for i, icon in enumerate(["clip", "set", "hide"]):
    cx = (W - 20 - (2 - i) * 40) * S
    if i == 0: continue
    d.ellipse([cx-11*S, 10*S, cx+11*S, 32*S], outline=BLUE, width=2)
    d.text((cx, 21*S), icon, fill=INK, font=font(7), anchor="mm")
d.line([0, TOP*S, W*S, TOP*S], fill=LINE, width=2)

def key(xu, row, wu, label, sub="", special=False, big=False):
    unit = (W - 2 * PAD) / 10
    x0 = (PAD + xu * unit + GAP) * S
    x1 = (PAD + (xu + wu) * unit - GAP) * S
    y0 = (TOP + 1 + PAD + row * KEY_H + GAP) * S
    y1 = (TOP + 1 + PAD + (row + 1) * KEY_H - GAP) * S
    d.rounded_rectangle([x0, y0, x1, y1], radius=5*S,
                        fill=(227,238,250) if special else (255,255,255),
                        outline=LINE, width=2)
    if sub and label:
        d.text(((x0+x1)/2, y0+3*S), sub, fill=SUB, font=font(8), anchor="ma")
    if label:
        d.text(((x0+x1)/2, (y0+y1)/2 + (3*S if sub else 0)), label,
               fill=INK, font=font(17 if big else (11 if special else 15)), anchor="mm")
    elif sub:
        d.text(((x0+x1)/2, (y0+y1)/2), sub, fill=(127,166,204), font=font(9), anchor="mm")

rows = [("QWERTYUIOP", "1234567890", 0), ("ASDFGHJKL", "!@#$%^&*()", 0.5),
        ("ZXCVBNM", "-_=+[]{}", 1.5)]
for r, (letters, ups, pad) in enumerate(rows):
    for i, c in enumerate(letters):
        key(pad + i, r, 1, c, ups[i] if i < len(ups) else "")
key(0, 2, 1.5, "⇧", special=True, big=True)
key(8.5, 2, 1.5, "⌫", special=True)
bottom = [(0, 1.2, "上一页", "", True), (1.2, 1.2, "下一页", "", True),
          (2.4, 0.9, "，", "<", False), (3.3, 3.3, "", "中文", True),
          (6.6, 0.9, "。", ">", False), (7.5, 1.2, "中", "En", True),
          (8.7, 1.3, "换行", "", True)]
for xu, wu, label, sub, sp in bottom:
    key(xu, 3, wu, label, sub, special=sp, big=False)
# 手势条
gy = (H - 8) * S
d.rounded_rectangle([W*0.35*S, gy, W*0.65*S, gy+4*S], radius=2*S, fill=(120,130,140))
out = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "dist", "layout-preview.png")
os.makedirs(os.path.dirname(out), exist_ok=True)
img.save(out)
print(out, img.size, f"键盘总高约 {H}dp (v1 约 314dp)")
