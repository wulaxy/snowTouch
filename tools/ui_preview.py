#!/usr/bin/env python3
"""UI 预览:按 ImeService 色板/比例画各界面(0.0.28:翻译复用顶栏两行上原文下译文,右侧语言切换框,无翻译栏)。
云端有 Noto Sans CJK,中文可读;emoji 用单色字形示意,只看排版比例。"""
import math, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 3
W = 412
CJK = "C:/Windows/Fonts/msyh.ttc"
CJK_BOLD = "C:/Windows/Fonts/msyhbd.ttc"
CJK_LINUX = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
DEJA = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
EMOJI_FONT = "C:/Windows/Fonts/seguiemj.ttf"
EMOJI_LINUX = "/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf"
def font(size, bold=False):
    cands = (CJK_BOLD, CJK) if bold else (CJK, CJK_LINUX, DEJA)
    for p in cands:
        if os.path.exists(p):
            try: return ImageFont.truetype(p, int(size * S))
            except Exception: pass
    return ImageFont.load_default()

BLUE=(43,125,224); DEEP=(27,98,188); INK=(24,42,64); MUTED=(100,126,156); COMP=(78,147,220); COMP_CURSOR=(240,165,0)  # 拼音淡蓝/光标黄
SUB=(180,198,220); KEY_SUB=INK; PANEL_BTN=(248,251,254); LINE=(216,227,240); VLINE=(169,194,222); TOP_LINE=(199,216,236); TOP_LINE_W=2  # 顶部格子线:同色同粗(0.5dp)
BG=(226,235,246); TOP=(247,250,254)
FUNC=(210,222,238); TINT=(225,237,250); WHITE=(255,255,255); ICON=(66,89,122)
KEYFACE=WHITE; KEYSHADOW=(205,216,232)
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "dist")
os.makedirs(OUT, exist_ok=True)

LIGHT_PALETTE = dict(BLUE=BLUE, DEEP=DEEP, INK=INK, MUTED=MUTED, COMP=COMP,
    COMP_CURSOR=COMP_CURSOR, SUB=SUB, KEY_SUB=KEY_SUB, PANEL_BTN=PANEL_BTN,
    LINE=LINE, VLINE=VLINE, TOP_LINE=TOP_LINE, BG=BG, TOP=TOP, FUNC=FUNC,
    TINT=TINT, WHITE=WHITE, ICON=ICON, KEYFACE=KEYFACE, KEYSHADOW=KEYSHADOW)
DARK_PALETTE = dict(BLUE=(94,160,255), DEEP=(126,183,255), INK=(230,237,245),
    MUTED=(166,184,203), COMP=(127,179,240), COMP_CURSOR=(255,194,77),
    SUB=(111,131,152), KEY_SUB=(230,237,245), PANEL_BTN=(29,39,51),
    LINE=(51,70,92), VLINE=(58,76,96), TOP_LINE=(58,76,96), BG=(18,24,32),
    TOP=(26,36,48), FUNC=(42,57,73), TINT=(29,53,80), WHITE=(255,255,255),
    ICON=(198,214,230), KEYFACE=(35,47,61), KEYSHADOW=(8,12,18))

def apply_palette(p):
    global BLUE, DEEP, INK, MUTED, COMP, COMP_CURSOR, SUB, KEY_SUB, PANEL_BTN
    global LINE, VLINE, TOP_LINE, BG, TOP, FUNC, TINT, WHITE, ICON, KEYFACE, KEYSHADOW
    BLUE=p["BLUE"]; DEEP=p["DEEP"]; INK=p["INK"]; MUTED=p["MUTED"]
    COMP=p["COMP"]; COMP_CURSOR=p["COMP_CURSOR"]; SUB=p["SUB"]
    KEY_SUB=p["KEY_SUB"]; PANEL_BTN=p["PANEL_BTN"]; LINE=p["LINE"]
    VLINE=p["VLINE"]; TOP_LINE=p["TOP_LINE"]; BG=p["BG"]; TOP=p["TOP"]
    FUNC=p["FUNC"]; TINT=p["TINT"]; WHITE=p["WHITE"]; ICON=p["ICON"]
    KEYFACE=p["KEYFACE"]; KEYSHADOW=p["KEYSHADOW"]

def rr(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle([box[0]*S, box[1]*S, box[2]*S, box[3]*S],
                        radius=r*S, fill=fill, outline=outline, width=int(width*S))

def text(d, xy, s, size=13, fill=INK, anchor="la"):
    d.text((xy[0]*S, xy[1]*S), s, fill=fill, font=font(size), anchor=anchor)

def sel_line(d, cx, y, w):
    # 选中态 S2:蓝字+下划线,无底色(全局统一)
    d.line([(cx-w/2)*S, y*S, (cx+w/2)*S, y*S], fill=DEEP, width=int(2*S))

def icon(d, kind, cx, cy, u=1.0, color=ICON):
    wdt = max(2, int(1.7*u*S))
    if kind in ("menu", "menu_back", "menu_expand", "menu_voice"):
        # 四宫格四态:格6.8u 间距2.4u 中心(±4.6u,±4.6u),
        # 小图标包围盒中心与格心重合,严格对齐居中
        gi, gj = {"menu": (0, 0), "menu_back": (0, 1),
                  "menu_expand": (1, 0), "menu_voice": (1, 1)}[kind]
        cell, half = 6.8*u, 4.6*u
        for i in range(2):
            for j in range(2):
                if i == gi and j == gj: continue
                ccx = cx + (-half if j == 0 else half)
                ccy = cy + (-half if i == 0 else half)
                rr(d, (ccx-cell/2, ccy-cell/2, ccx+cell/2, ccy+cell/2),
                   2.0*u, outline=color, width=1.1*u)
        gx = cx + (-half if gj == 0 else half)
        gy = cy + (-half if gi == 0 else half)
        if kind == "menu":
            rr(d, (gx-cell/2, gy-cell/2, gx+cell/2, gy+cell/2),
               2.0*u, fill=DEEP)
        elif kind == "menu_back":
            # 半圆弧回退(↩式):外弧r2.6/内弧r1.1同心(gx+0.5,gy+0.3),
            # 箭头尖在上横带左端,包围盒中心对齐右上格心
            import math as _m
            acx, acy = gx + 0.5*u, gy + 0.3*u
            pts = [(gx-3.1*u, gy-1.55*u), (gx-0.9*u, gy-2.9*u),
                   (gx-0.9*u, gy-2.3*u), (acx, acy-2.6*u)]
            for k in range(1, 25):  # 外半圆弧 -90..90
                a = _m.radians(-90 + 180*k/24)
                pts.append((acx + 2.6*u*_m.cos(a), acy + 2.6*u*_m.sin(a)))
            pts.append((acx, acy+1.1*u))
            for k in range(1, 25):  # 内半圆弧 90..-90
                a = _m.radians(90 - 180*k/24)
                pts.append((acx + 1.1*u*_m.cos(a), acy + 1.1*u*_m.sin(a)))
            pts += [(gx-0.9*u, gy-0.8*u), (gx-0.9*u, gy-0.2*u)]
            d.polygon([(x*S, y*S) for x, y in pts], fill=DEEP)
        elif kind == "menu_expand":
            pts = [(gx-0.8*u, gy-3.2*u), (gx+0.8*u, gy-3.2*u),
                   (gx+0.8*u, gy+0.6*u), (gx+2.2*u, gy+0.6*u),
                   (gx, gy+3.2*u), (gx-2.2*u, gy+0.6*u),
                   (gx-0.8*u, gy+0.6*u)]
            d.polygon([(x*S, y*S) for x, y in pts], fill=DEEP)
        else:
            sr = 3.2*u
            pts = []
            tips = [(gx, gy-sr), (gx+sr, gy), (gx, gy+sr), (gx-sr, gy)]
            for i in range(4):
                p0, p2 = tips[i], tips[(i+1) % 4]
                for k in range(12):
                    t = k/12
                    pts.append(((1-t)**2*p0[0]+2*(1-t)*t*gx+t*t*p2[0],
                                (1-t)**2*p0[1]+2*(1-t)*t*gy+t*t*p2[1]))
            d.polygon([(x*S, y*S) for x, y in pts], fill=DEEP)
    elif kind == "emoji":
        d.ellipse([(cx-8.5*u)*S,(cy-8.5*u)*S,(cx+8.5*u)*S,(cy+8.5*u)*S], outline=color, width=wdt)
        for dx in (-3.2, 3.2):
            d.ellipse([(cx+dx*u-1.15*u)*S,(cy-2.95*u)*S,(cx+dx*u+1.15*u)*S,(cy-0.65*u)*S], fill=color)
        d.arc([(cx-4.6*u)*S,(cy-3.4*u)*S,(cx+4.6*u)*S,(cy+4.4*u)*S], 25, 155, fill=color, width=wdt)
    elif kind == "clip":
        rr(d, (cx-6.5*u, cy-8*u, cx+6.5*u, cy+9*u), 2*u, outline=color, width=1.7*u)
        rr(d, (cx-3*u, cy-10*u, cx+3*u, cy-5.5*u), 1.6*u, fill=TOP, outline=color, width=1.7*u)
        d.line([(cx-3.4*u)*S,(cy+0.5*u)*S,(cx+3.4*u)*S,(cy+0.5*u)*S], fill=color, width=wdt)
        d.line([(cx-3.4*u)*S,(cy+4.5*u)*S,(cx+1.5*u)*S,(cy+4.5*u)*S], fill=color, width=wdt)
    elif kind == "lift":
        # 应用窗 + 上箭头
        rr(d, (cx-8.5*u, cy-1*u, cx+8.5*u, cy+9*u), 2*u,
           outline=color, width=1.7*u)
        d.line([(cx)*S,(cy+5.5*u)*S,(cx)*S,(cy-8.5*u)*S], fill=color, width=wdt)
        d.line([(cx-3.8*u)*S,(cy-4.8*u)*S,(cx)*S,(cy-8.8*u)*S,
                (cx+3.8*u)*S,(cy-4.8*u)*S], fill=color, width=wdt, joint="curve")
    elif kind == "float":
        # 小键盘窗悬空:后窗错位 + 前窗键点
        rr(d, (cx-4*u, cy-9.5*u, cx+9.5*u, cy+1*u), 2.4*u,
           outline=color, width=1.7*u)
        rr(d, (cx-9.5*u, cy-2.5*u, cx+5.5*u, cy+9*u), 2.4*u,
           fill=TOP, outline=color, width=1.7*u)
        for r in range(2):
            for c in range(3):
                px, py = cx+(-6+c*4)*u, cy+(1.5+r*4)*u
                d.ellipse([(px-1.05*u)*S,(py-1.05*u)*S,
                           (px+1.05*u)*S,(py+1.05*u)*S], fill=color)
    elif kind == "gear":
        import math
        for i in range(8):
            a = i*math.pi/4
            d.line([(cx+math.cos(a)*7.0*u)*S,(cy+math.sin(a)*7.0*u)*S,
                    (cx+math.cos(a)*9.2*u)*S,(cy+math.sin(a)*9.2*u)*S], fill=color, width=wdt)
        d.ellipse([(cx-6.8*u)*S,(cy-6.8*u)*S,(cx+6.8*u)*S,(cy+6.8*u)*S], outline=color, width=wdt)
        d.ellipse([(cx-2.4*u)*S,(cy-2.4*u)*S,(cx+2.4*u)*S,(cy+2.4*u)*S], outline=color, width=wdt)
    elif kind == "edit":
        pts=[(cx-7*u,cy+7*u),(cx-5.6*u,cy+2.2*u),(cx+3.4*u,cy-6.8*u),
             (cx+6.8*u,cy-3.4*u),(cx-2.2*u,cy+5.6*u)]
        d.polygon([(x*S,y*S) for x,y in pts], outline=color, width=wdt)
        d.line([(cx+1.2*u)*S,(cy-4.6*u)*S,(cx+4.6*u)*S,(cy-1.2*u)*S], fill=color, width=wdt)
    elif kind == "sparkle":
        # 优化星芒:大四角星 + 右上小星,无文字
        def star_pts(cx2, cy2, r):
            tips = [(cx2, cy2-r), (cx2+r, cy2), (cx2, cy2+r), (cx2-r, cy2)]
            pts = []
            for i in range(4):
                p0 = tips[i]; p2 = tips[(i+1) % 4]
                for j in range(12):
                    t = j/12; u2 = 1-t
                    pts.append((u2*u2*p0[0] + 2*u2*t*cx2 + t*t*p2[0],
                                u2*u2*p0[1] + 2*u2*t*cy2 + t*t*p2[1]))
            return pts
        d.polygon([(x*S, y*S) for x, y in star_pts(cx-2.5*u, cy+1.5*u, 8.5*u)],
                  fill=color)
        d.polygon([(x*S, y*S) for x, y in star_pts(cx+6.5*u, cy-6.5*u, 3.6*u)],
                  fill=color)
    elif kind == "chev":
        d.line([(cx-5.5*u)*S,(cy-2.5*u)*S,cx*S,(cy+3.5*u)*S,(cx+5.5*u)*S,(cy-2.5*u)*S],
               fill=color, width=wdt, joint="curve")
    elif kind == "chev_up":
        d.line([(cx-5.5*u)*S,(cy+2.5*u)*S,cx*S,(cy-3.5*u)*S,(cx+5.5*u)*S,(cy+2.5*u)*S],
               fill=color, width=wdt, joint="curve")
    elif kind == "handle":  # ∧○∨:左右上下严格对称居中
        hw = max(2, int(1.8*u*S))
        d.line([(cx-6*u)*S,(cy-5*u)*S,cx*S,(cy-10*u)*S,(cx+6*u)*S,(cy-5*u)*S],
               fill=color, width=hw, joint="curve")
        d.ellipse([(cx-2.8*u)*S,(cy-2.8*u)*S,(cx+2.8*u)*S,(cy+2.8*u)*S],
                  outline=color, width=hw)
        d.line([(cx-6*u)*S,(cy+5*u)*S,cx*S,(cy+10*u)*S,(cx+6*u)*S,(cy+5*u)*S],
               fill=color, width=hw, joint="curve")
    elif kind == "shift":
        pts=[(cx,cy-11*u),(cx+10*u,cy-1*u),(cx+4.5*u,cy-1*u),(cx+4.5*u,cy+9*u),
             (cx-4.5*u,cy+9*u),(cx-4.5*u,cy-1*u),(cx-10*u,cy-1*u)]
        d.polygon([(x*S,y*S) for x,y in pts], outline=color, width=wdt)
    elif kind == "back":
        pts=[(cx-8*u,cy-9.5*u),(cx+13*u,cy-9.5*u),(cx+13*u,cy+9.5*u),
             (cx-8*u,cy+9.5*u),(cx-13*u,cy)]
        d.polygon([(x*S,y*S) for x,y in pts], outline=color, width=wdt)
        d.line([(cx-1*u)*S,(cy-3.5*u)*S,(cx+6*u)*S,(cy+3.5*u)*S], fill=color, width=wdt)
        d.line([(cx+6*u)*S,(cy-3.5*u)*S,(cx-1*u)*S,(cy+3.5*u)*S], fill=color, width=wdt)

def topbar_left(d, trad_on=False, trans_on=False):
    # 左侧四键 2 列×2 行:编辑/剪贴板、繁简/译,每键32x40.5
    # 表情与符号在底行,设置齿轮去掉(设置进四宫格)
    icon(d, "edit", 18, 20.25, 0.95)
    icon(d, "clip", 50, 20.25, 0.95)
    text(d, (13, 55.5), "简", 11, DEEP if trad_on else ICON, "mm")
    text(d, (23, 66), "繁", 11, DEEP if trad_on else ICON, "mm")
    if trad_on: sel_line(d, 18, 76, 16)
    text(d, (45, 55.5), "文", 12, DEEP if trans_on else ICON, "mm")
    text(d, (55, 66), "A", 10.5, DEEP if trans_on else ICON, "mm")
    if trans_on: sel_line(d, 50, 76, 16)
    # 四键之间的十字分割线与左右竖线连贯成格:竖线 x=34
    # 贯通两行(y8-73,同左右竖线内缩),横线贯通左区
    # (x2-66)与竖线相交、接上中/右横线,同色同粗
    d.line([34*S, 8*S, 34*S, 73*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([2*S, 42*S, 66*S, 42*S], fill=TOP_LINE, width=TOP_LINE_W)

def handle(d, raised=False):
    if raised: rr(d, (W-38, 5, W-6, 37), 10, fill=BLUE)
    icon(d, "handle", W-22, 21, 1.0, WHITE if raised else ICON)

TOP_H = 81  # 两行顶栏:42 + 分割线 + 38,常驻恒定不跳

def cand_chip(d, x, cy, w, first=False):
    wd = 14 + len(w)*16  # 0.0.26 左右内边距 7dp
    text(d, (x+wd/2, cy), w, 15.5, DEEP if first else INK, "mm")
    if first: sel_line(d, x+wd/2, cy+11, len(w)*16)
    return x + wd + 2

def paste_emoji_top(d, e, cx, cy, size=21):
    ep = EMOJI_FONT if os.path.exists(EMOJI_FONT) else EMOJI_LINUX
    efont = ImageFont.truetype(ep, 109)
    img = d._image
    tile = Image.new("RGBA", (140,140), (0,0,0,0))
    ImageDraw.Draw(tile).text((70,70), e, font=efont, anchor="mm", embedded_color=True)
    tile = tile.resize((int(size*S), int(size*S)), Image.LANCZOS)
    img.paste(tile, (int(cx*S-size*S/2), int(cy*S-size*S/2)), tile)

def wrap_text(d, s, max_w, size):
    lines, cur = [], ""
    for ch in s:
        if cur and d.textlength(cur + ch, font=font(size)) / S > max_w:
            lines.append(cur); cur = ch
        else:
            cur += ch
    if cur: lines.append(cur)
    return lines[:2]


def cat_picker(d, labels, sel):
    # 分类选择框:中间固定框,分类格68宽横滑穿过,进框的选中;
    # 两端留白首尾也能居中(首分类时左边空、尾分类时右边空)
    cx0, cy, item = 219, 62, 68
    for i, lab in enumerate(labels):
        cx = cx0 + (i-sel)*item
        if cx < 68 or cx > 370: continue
        text(d, (cx, cy), lab, 13, DEEP if i == sel else MUTED, "mm")
        if i == sel: sel_line(d, cx, cy+11, len(lab)*13)
    rr(d, (cx0-36, cy-16, cx0+36, cy+16), 16, outline=BLUE, width=1.5)
    d.rectangle([370*S, 42*S, W*S, TOP_H*S], fill=TOP)
    d.rectangle([64*S, 42*S, 68*S, TOP_H*S], fill=TOP)


def swipe_pick(d, labels, sel, x0, x1, cy=21, item=58, box_w=62, box=True):
    # 通用横滑选择条:中间固定框,选项横滑进框选中(S2 蓝字+下划线)
    mid = (x0 + x1) / 2
    for i, lab in enumerate(labels):
        cx = mid + (i - sel) * item
        tw = d.textlength(lab, font=font(13)) / S
        if cx - tw/2 < x0 + 2 or cx + tw/2 > x1 - 2:
            continue
        text(d, (cx, cy), lab, 13, DEEP if i == sel else MUTED, "mm")
        if i == sel: sel_line(d, cx, cy + 11, tw)
    if box:
        rr(d, (mid - box_w/2, cy - 16, mid + box_w/2, cy + 16),
           16, outline=BLUE, width=1.5)

def comp_strip(d, left, caret, right):
    # 拼音从最左边起横在两排中间替代分隔线:条长随拼音伸缩
    # (短串线短/长串线长,不整宽死占),底同顶栏遮住占的那段
    # 线,余下分隔线照常露;淡蓝字母+黄光标。返回条右端 x
    _pw = lambda t: d.textlength(t, font=font(12.5)) / S
    end = 4 + _pw(left + caret + right) + 6
    d.rectangle([0, 33*S, end*S, 51*S], fill=TOP)
    _x = 4
    text(d, (_x, 42), left, 12.5, COMP, "lm"); _x += _pw(left)
    text(d, (_x, 42), caret, 12.5, COMP_CURSOR, "lm"); _x += _pw(caret)
    text(d, (_x, 42), right, 12.5, COMP, "lm")
    return end

def topbar(d, mode="cand", raised=False, menu=None, trad_on=False):
    # 左侧四键 2×2;组词拼音从最左起横在两排中间替代分隔线,
    # 条长随拼音伸缩(淡蓝字母/黄光标);右上∧○∨把手、下展开。
    # 空闲不显示剪贴板胶囊:第一排短语横滑,第二排表情横滑。
    d.rectangle([0,0,W*S,TOP_H*S], fill=TOP)
    topbar_left(d, trad_on=trad_on, trans_on=mode.startswith("translate"))
    comp_end = None
    if mode == "cand":
        comp_end = comp_strip(d, "woxiangshuruyichangchuanpinyin", "|", "")
        x = 68
        for i, w in enumerate(["打字", "大字", "大事", "达孜", "打的"]):
            x = cand_chip(d, x, 21, w, i == 0)
        x = 68
        for w in ["搭子", "大子", "大紫", "大自", "打字员"]:
            x = cand_chip(d, x, 62, w)
    elif mode == "cand_lai":
        comp_end = comp_strip(d, "lai", "|", "")
        x = 68
        for i, w in enumerate(["来", "来了", "来说", "来到", "来自"]):
            x = cand_chip(d, x, 21, w, i == 0)
        x = 68
        for w in ["赖", "莱", "睐", "涞", "崃", "癞", "籁"]:
            x = cand_chip(d, x, 62, w)
    elif mode in ("idle", "voice_short", "voice_error"):
        # 空闲无剪贴板胶囊:第一排全部短语横滑(右端露半个示意可滑),
        # 第二排表情横滑多放;voice_short 同空闲(太短不显提示)
        x = 68
        for w in ["好的", "谢谢", "收到", "马上到", "等一下", "没问题",
                  "辛苦了", "早安", "晚安", "哈哈", "可以的", "我看看"]:
            wd = 14 + len(w)*14
            if x > W-43: break
            text(d, (x+wd/2, 21), w, 14, INK, "mm")
            x += wd + 4
        for i, e in enumerate("👍 🥰 😊 😄 😁 🤣 😍 😘 😎 🤔".split()):
            cx = 68 + 18 + i*36
            if cx - 18 > W-43: break
            paste_emoji_top(d, e, cx, 62)
        # 右侧把手列盖住滑出界的部分,像真机横滑裁剪
        d.rectangle([(W-42)*S, 0, W*S, TOP_H*S], fill=TOP)
    elif mode in ("emoji", "symbols"):
        # 上排排序(常用/时间/自定义/默认),下排才是分类;
        # 常用/最近是排序不是分类。表情上排搜索框+排序,
        # 符号无搜索上排只放排序。底栏类目栏已删,返回走四宫格。
        def cat_tab(x, cy, label, sel, h=32, pad=22):
            w = pad + len(label)*13
            text(d, (x+w/2, cy), label, 13.5 if h == 32 else 13,
                 DEEP if sel else MUTED, "mm")
            if sel: sel_line(d, x+w/2, cy+11, len(label)*13)
            return x + w + 2
        if mode == "emoji":
            rr(d,(74,5,158,37),16,fill=KEYFACE,outline=LINE,width=0.75)
            d.ellipse([82*S,15*S,94*S,27*S],outline=MUTED,width=int(1.6*S))
            d.line([93*S,26*S,98*S,31*S],fill=MUTED,width=int(1.6*S))
            text(d,(104,21),"搜索",13,MUTED,"lm")
            swipe_pick(d, ["常用","时间","自定义","默认"], 0, 162, W-43, 21, 58)
            cat_picker(d, ["笑脸","人物","动物","食物","活动","旅行","物体","符号","旗帜","颜文字"], 0)
        else:
            swipe_pick(d, ["常用","时间","自定义","默认"], 0, 70, W-43, 21, 58)
            cat_picker(d, ["标点","数学","货币单位","箭头特殊","希腊","其他文字"], 0)
    elif mode.startswith("clipboard"):
        # 第一行:搜索框填满页签旁空旷处+本地/云端页签靠右;
        # 第二行:排序点击切换(优先/最新/常用/固定)+关闭靠右。
        # 同步只在剪贴板态四宫格,不混通用功能
        cloud = mode == "clipboard_cloud"
        searching = mode == "clipboard_search"
        rr(d,(74,5,196,37),16,fill=KEYFACE,outline=LINE,width=0.75)
        d.ellipse([(82)*S,(15)*S,(94)*S,(27)*S],outline=MUTED,width=int(1.6*S))
        d.line([93*S,26*S,98*S,31*S],fill=MUTED,width=int(1.6*S))
        text(d,(104,21),"示例" if searching else "搜索",13,
             INK if searching else MUTED,"lm")
        if searching:
            text(d,(184,21),"×",15,MUTED,"mm")
        swipe_pick(d, ["本地 10", "云端 8"], 1 if cloud else 0,
                   202, W-43, 21, 62, 66)
        swipe_pick(d, ["最新","优先","常用","固定"],
                   2 if searching else 0, 70, 318, 62, 56, 60)
        text(d,(333,62),"同步",13,MUTED,"mm")  # 动作无底色,不冒充选中
    elif mode == "record":
        pass  # 录音状态全在空格上方气泡,顶栏两行空着不重复显示
    elif mode == "voice":
        # 语音四行紧凑拼:上排原文两行(无×),下排优化结果两行;
        # 优化入口是右下四宫格位置的无字星芒图标;点下排替换上屏
        orig = "我觉的这个输入法很好用就是有时候识别会出错希望优化一下"
        opt = "我觉得这个输入法很好用，就是有时候识别会出错，希望优化一下。"
        for i, line in enumerate(wrap_text(d, orig, 282, 14.5)):
            text(d, (78, 12 + i*19), line, 14.5, INK, "lm")
        for i, line in enumerate(wrap_text(d, opt, 278, 14.5)):
            text(d, (78, 53 + i*18), line, 14.5, DEEP, "lm")
    elif mode.startswith("translate"):
        # 双行可输入:上中下英,点哪行焦点在哪行(选中无底+蓝下划线+光标),
        # 另一行译文+行尾上屏胶囊;右侧框上语言/⇄/下语言三段,
        # 上下各自点按弹窗选,中间 ⇄ 互换。
        # translate_typing=组词中:输入行保留原文不动,另一行
        # 一排拼音候选(同表情搜索上栏搜索框/下栏候选),
        # 两行全变候选会把原文顶没
        bottom_input = mode == "translate_bottom"
        if mode == "translate_typing":
            comp_end = comp_strip(d, "henhao", "|", "")
            text(d, (78, 21), "今天天气", 15, INK, "lm")
            sel_line(d, 78+18, 33, 36)
            tw = d.textlength("今天天气", font=font(15)) / S
            cx = 78 + tw + 3
            d.line([cx*S, 12*S, cx*S, 30*S], fill=BLUE, width=int(2*S))
            text(d, (W-103, 21), "×", 15, MUTED, "mm")
            x = 68
            for i, w in enumerate(["很好", "很号", "很耗", "很蒿"]):
                x = cand_chip(d, x, 62, w, i == 0)
            text(d, (W-63, 20), "中", 13, DEEP, "mm")
            sel_line(d, W-63, 31, 16)
            text(d, (W-63, 40.5), "⇄", 14, DEEP, "mm")
            text(d, (W-63, 61), "英", 13, MUTED, "mm")
        else:
            rows = [(21, "今天天气很好", "打字即译"),
                    (62, "The weather is nice today", "译文")]
            for i, (cy, txt, ph) in enumerate(rows):
                is_input = (i == 1) == bottom_input
                if mode == "translate_blank":
                    txt = ph
                if is_input:
                    text(d, (78, cy), txt, 15, INK, "lm")
                    sel_line(d, 78+18, cy+12, 36)
                    # 光标竖线贴文本尾
                    tw = d.textlength(txt, font=font(15)) / S
                    cx = 78 + tw + 3
                    d.line([cx*S, (cy-9)*S, cx*S, (cy+9)*S],
                           fill=BLUE, width=int(2*S))
                    if mode != "translate_blank":
                        text(d, (W-103, cy), "×", 15, MUTED, "mm")
                else:
                    text(d, (78, cy), txt, 14.5,
                         MUTED if mode == "translate_blank" else DEEP, "lm")
                    if mode != "translate_blank":
                        rr(d, (W-139, cy-13, W-93, cy+13), 13, fill=BLUE)
                        text(d, (W-116, cy), "上屏", 12.5, WHITE, "mm")
            # 语言框在调整/四宫格左侧并排,无底色;输入行语言蓝+下划线
            text(d, (W-63, 20), "中", 13, MUTED if bottom_input else DEEP, "mm")
            if not bottom_input: sel_line(d, W-63, 31, 16)
            text(d, (W-63, 40.5), "⇄", 14, DEEP, "mm")
            text(d, (W-63, 61), "英", 13, DEEP if bottom_input else MUTED, "mm")
            if bottom_input: sel_line(d, W-63, 72, 16)
    # 调整键+四宫格常驻:翻译态也在最右(点击回默认/拖动/快甩)
    handle(d, raised is True)
    if mode == "voice":
        icon(d, "menu_voice", W-22, 62, 0.85)  # 语音态:四宫格右下星星
    else:
        # 组词=向下箭头展开;表情/符号=半圆弧回退;其余普通
        mk = menu or ("menu_expand" if mode.startswith("cand")
                      or mode == "translate_typing" else "menu")
        icon(d, mk, W-22, 62, 0.85)
    # 顶部一套格子线:左右竖线贯通两行(y8-73),两行之间
    # 横线从左区贯通中间到最右列(翻译时语言框处断开),
    # 顶栏底线两端与横线对齐;全部同色同粗
    right_vx = W-83 if mode.startswith("translate") else W-43
    for vx in (66, right_vx):
        if comp_end is not None and vx < comp_end:
            # 拼音条盖住竖线中段(真机覆盖层在最上)
            d.line([vx*S,8*S,vx*S,33*S], fill=TOP_LINE, width=TOP_LINE_W)
            d.line([vx*S,51*S,vx*S,73*S], fill=TOP_LINE, width=TOP_LINE_W)
        else:
            d.line([vx*S,8*S,vx*S,73*S], fill=TOP_LINE, width=TOP_LINE_W)
    if comp_end is None:
        d.line([67*S,42*S,(right_vx-1)*S,42*S], fill=TOP_LINE, width=TOP_LINE_W)
    elif comp_end < right_vx - 1:  # 拼音条没占到的分隔线照常露
        d.line([comp_end*S,42*S,(right_vx-1)*S,42*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([(W-42)*S,42*S,(W-2)*S,42*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([2*S,TOP_H*S,(W-2)*S,TOP_H*S], fill=TOP_LINE, width=TOP_LINE_W)

def level_bar(d, cx, cy, width, level, alert=False):
    segs, gap = 8, 3
    seg_w = (width - gap*(segs-1)) / segs
    filled = round(level * segs)
    x = cx - width/2
    for i in range(segs):
        fill = (201,59,59) if (alert and i < filled) else (BLUE if i < filled else FUNC)
        rr(d, (x, cy-2.5, x+seg_w, cy+2.5), 2.5, fill=fill)
        x += seg_w + gap

def key(d, x, y, w, h, label="", sub="", kind="normal", label_dy=0, label_size=0, fill=None):
    fill = fill or {"normal":KEYFACE,"func":FUNC,"accent":BLUE,"space":KEYFACE,"shift":FUNC,"back":FUNC,"emoji":FUNC}[kind]
    r = h/2 if kind.startswith("space") else 8
    rr(d, (x, y+1.2, x+w, y+h+1.2), r, fill=KEYSHADOW)
    rr(d, (x, y, x+w, y+h), r, fill=fill)
    if kind == "emoji": icon(d, "emoji", x+w/2, y+h/2, 1.05, INK); return
    if kind == "shift": icon(d, "shift", x+w/2, y+h/2, 1.0, INK); return
    if kind == "back": icon(d, "back", x+w/2, y+h/2, 1.0, INK); return
    if sub and label:
        text(d, (x+6, y+4), sub, 8.5, KEY_SUB, "la")
    if label:
        size = label_size or (18 if len(label)==1 and label.isalpha() else (13 if kind in("func","accent") else 16))
        text(d, (x+w/2, y+h/2+(2.5 if sub else 0)+label_dy), label, size,
             WHITE if kind=="accent" else INK, "mm")
    elif sub:
        # 空格气泡警示态字变红,与真机 recordAlert 一致
        text(d, (x+w/2, y+h/2), sub, 10.5,
             (201,59,59) if fill == (251,234,234) else MUTED, "mm")

# 符号翻页:最上面一排固定 1-0,符号在下面两排加空格左右
# 两键里翻,每页 18 槽(A 行9+Z 行7+逗号/句号键上滑2)。
# 符号池按类目原顺序连续排,《》插在常用之后,共 9 页。
_CATS = [
    [["-","/",":",";","(",")","~","'",'"'],
     ["@","_","#","&","?","!","…"]],
    ["”’·\\￥%^ *=+".replace(" ",""), "【】「」『』〈〉〖", "〗〔〕△▲□■"],
    ["×÷≠≈≤≥∞√∝±", "∓∑∏∫∂∇∈∉⊂", "⊃∩∪∀∃∴∵"],
    ["€£¢₩₽₹₺฿₫₴", "₿¤°℃℉‰№℡§", ["㎡","㎏","㎞","㎝","㎜","㎖","ℓ"]],
    ["←→↑↓↔↕↖↗↘↙", "★☆♥♠♣♦♪♫✓", "✗©®™•※¶"],
    ["αβγδεζηθικ", "λμνξοπρστ", "υφχψωΔΩ"],
]
_POOL = []
for _i, _cat in enumerate(_CATS):
    for _row in _cat:
        _POOL.extend(list(_row))
    if _i == 0:
        _POOL.extend(["《", "》"])
_PAGE_NAMES = ["常用", "标点", "标点·数学", "数学·货币", "货币单位",
               "货币·箭头", "箭头·希腊", "希腊", "希腊"]
PAGES = [(_PAGE_NAMES[i],
          (_POOL[i*18:(i+1)*18] + [""]*18)[:18]) for i in range(9)]

def draw_keys(d, y0, page=0, space_text="中文 · 长按说话", record_level=-1, pitch=53, record=False, space_fill=None):
    unit = (W-8)/10
    name, slots = PAGES[0]  # 上滑固定常用层,完整符号走符号页
    rows = [("qwertyuiop", list("1234567890"), 0),
            ("asdfghjkl", slots[0:9], 0.5),
            ("zxcvbnm", slots[9:16], 1.5)]
    kh = pitch - 5
    for r,(letters,ups,pad) in enumerate(rows):
        y = y0 + r*pitch
        if r == 2:
            key(d, 4+2, y+2.5, 1.5*unit-4, kh, kind="shift")
            key(d, 4+8.5*unit+2, y+2.5, 1.5*unit-4, kh, kind="back")
        for i,c in enumerate(letters):
            key(d, 4+(pad+i)*unit+2, y+2.5, unit-4, kh, c, ups[i] if i<len(ups) else "")
    y = y0 + 3*pitch
    # 底行左下符号/表情;逗号句号键面露上滑《》
    bottom = [(0,1.22,"符号","","func"),(1.22,1.22,"表情","","func"),
              (2.44,0.98,"，","《","func"),(3.42,2.82,"","|||||","space"),
              (6.24,0.98,"。","》","func"),(7.22,1.22,"中","英","func"),
              (8.44,1.36,"换行","","func")]
    for xu,wu,label,sub,kind in bottom:
        # 气泡状态色衍生到空格:错误/取消浅红,正常白,收起恢复白
        if label == "中":  # 豆包截图:中左上蓝、英右下灰
            key(d, 4+xu*unit+2, y+2.5, wu*unit-4, kh, "", "", kind)
            cx = 4+(xu+wu/2)*unit
            text(d, (cx-7, y+2.5+kh/2-6), "中", 13, BLUE, "mm")
            text(d, (cx+7, y+2.5+kh/2+8), "英", 13, MUTED, "mm")
            continue
        key(d, 4+xu*unit+2, y+2.5, wu*unit-4, kh, label, sub, kind,
            label_size=15 if label in ("符号","表情","换行") else 0,
            fill=space_fill if kind == "space" else None)
    if record_level >= 0:
        level_bar(d, 4+4.95*unit, y+2.5+kh-10, 96, record_level)

def _cubic(p0, p1, p2, p3, n=24):
    pts = []
    for i in range(n+1):
        t = i/n; u = 1-t
        pts.append((u**3*p0[0] + 3*u*u*t*p1[0] + 3*u*t*t*p2[0] + t**3*p3[0],
                    u**3*p0[1] + 3*u*u*t*p1[1] + 3*u*t*t*p2[1] + t**3*p3[1]))
    return pts

def _quad(p0, p1, p2, n=16):
    pts = []
    for i in range(n+1):
        t = i/n; u = 1-t
        pts.append((u*u*p0[0] + 2*u*t*p1[0] + t*t*p2[0],
                    u*u*p0[1] + 2*u*t*p1[1] + t*t*p2[1]))
    return pts

def _hermite(t, x0, x1, m0, m1):
    return ((2*t**3-3*t**2+1)*x0 + (t**3-2*t**2+t)*m0
            + (-2*t**3+3*t**2)*x1 + (t**3-t**2)*m1)

def record_bubble(d, alert=False, title=None, hint=None, level=True):
    # 上气泡、下空格两个圆角矩形,中间像两个泡泡/液体互相粘连
    # (metaball):液桥上半 Hermite 收腰(半宽62→44),下半凹圆弧
    # 与空格胶囊圆相切,切线连续汇入胶囊肩部;填充沿胶囊轮廓
    # 走不探尖唇,描边端点落在切点。状态色衍生到空格同底色。
    unit = (W-8)/10
    space_cx = 4 + (3.42 + 2.82/2) * unit
    space_top = TOP_H + 4 + 3*53 + 2.5
    bw, bh = 252, 106
    x0 = space_cx - bw/2; y0 = space_top - bh + 12
    bot = y0 + bh; cx = space_cx; x1 = x0 + bw
    body_bot = bot - 38; waist_y = body_bot + 13
    r = 24; half_w = (3.54*unit - 4)/2; a = half_w - r
    dx0 = 44 - a; dy0 = (space_top + r) - waist_y
    fillet_r = (dx0*dx0 + dy0*dy0 - r*r) / (2*(r - dx0))
    fx = 44 + fillet_r; fy = waist_y; cy = space_top + r
    t_off = a + r*(fx - a)/(fillet_r + r)
    t_y = cy + r*(fy - cy)/(fillet_r + r)
    bridge = []
    for i in range(1, 15):
        u = i/14
        bridge.append((_hermite(u, 62, 44, -3*(waist_y-body_bot), 0),
                       body_bot + (waist_y-body_bot)*u))
    ang0 = math.pi; ang1 = math.atan2(t_y-fy, t_off-fx)
    for i in range(1, 15):
        ang = ang0 + (ang1-ang0)*i/14
        bridge.append((fx + fillet_r*math.cos(ang),
                       fy + fillet_r*math.sin(ang)))
    capsule = []
    ang0 = math.atan2(t_y-cy, t_off-a)
    ang1 = math.asin(max(-1, min(1, (bot-cy)/r)))
    for i in range(1, 13):
        ang = ang0 + (ang1-ang0)*i/12
        capsule.append((a + r*math.cos(ang), cy + r*math.sin(ang)))
    def mir(pts):
        return [(cx-off, y) for off, y in pts]
    def fwd(pts):
        return [(cx+off, y) for off, y in pts]
    # 右链:顶右圆角→右侧边→底右圆角→底边→液桥→胶囊轮廓
    right = (_quad((x1-17, y0+1), (x1-1, y0+1), (x1-1, y0+17))
             + [(x1-1, body_bot-16)]
             + _quad((x1-1, body_bot-16), (x1-1, body_bot),
                     (x1-17, body_bot))[1:]
             + [(cx+62, body_bot)] + fwd(bridge) + fwd(capsule))
    left_top = (_quad((x0+17, body_bot), (x0+1, body_bot),
                      (x0+1, body_bot-16))
                + [(x0+1, y0+17)]
                + _quad((x0+1, y0+17), (x0+1, y0+1), (x0+17, y0+1))[1:])
    blob = (right + mir(capsule[::-1]) + mir(bridge[::-1])
            + [(x0+17, body_bot)] + left_top
            + [(x1-17, y0+1)])
    shadow = (205,216,232)
    sh = [p for p in blob if p[1] <= bot-14]  # 影子止于空格顶面
    d.polygon([(x*S, (y+2)*S) for x, y in sh], fill=shadow)
    body_fill = (251,234,234) if alert else WHITE
    outline_c = (227,166,166) if alert else (183,203,228)
    d.polygon([(x*S, y*S) for x, y in blob], fill=body_fill)
    # 描边:左切点→左液桥→泡身→右液桥→右切点
    stroke = (mir(bridge[::-1]) + [(x0+17, body_bot)] + left_top
              + [(x1-17, y0+1)] + right[:len(right)-len(bridge)-len(capsule)]
              + [(cx+62, body_bot)] + fwd(bridge))
    d.line([(x*S, y*S) for x, y in stroke], fill=outline_c,
           width=int(0.75*S), joint="curve")
    red = (201,59,59)
    text(d, (space_cx, y0+(21 if level else 30)),
         title or ("松手取消录音" if alert else "正在听 3.2s"),
         15, red if alert else DEEP, "mm")
    if level:
        level_bar(d, space_cx, y0+38, 120, 0.62, alert)
    text(d, (space_cx, y0+55),
         hint or ("滑回空格继续录" if alert else "上滑取消"),
         11.5, red if alert else MUTED, "mm")

def keyboard(page=0, fname="preview-keyboard.png", mode="cand",
             space_text="中文 · 长按说话", record_level=-1):
    H = TOP_H + 219 + 16  # 默认总高统一:顶栏81+键盘区219+手势条16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, mode)
    draw_keys(d, TOP_H + 4, page, space_text, record_level,
              record=(mode=="record"),
              space_fill=(251,234,234) if mode == "voice_error" else None)
    if mode == "record":
        record_bubble(d)
    elif mode == "voice_error":
        # 真错误只在空格气泡,顶栏保持空闲短语/表情不描述语音状态
        record_bubble(d, alert=True, title="麦克风被占用或没声音",
                      hint="检查别的 App 是否在录音", level=False)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/{fname}"); print(fname, img.size)

def panel_base(title=None, H=254):
    # 0.0.18:面板标题行整行删除,内容直接从顶部开始
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    return img, d

def btn(d, x, y, w, h, label, primary=False, on=False):
    if primary: rr(d,(x,y,x+w,y+h),10,fill=BLUE); c=WHITE
    elif on: rr(d,(x,y,x+w,y+h),10,fill=WHITE,outline=LINE,width=0.75); c=DEEP
    else:
        rr(d,(x,y,x+w,y+h),10,fill=WHITE,outline=LINE,width=0.75); c=INK
    text(d,(x+w/2,y+h/2),label,13.5,c,"mm")
    if on: sel_line(d, x+w/2, y+h/2+11, len(label)*13)

def btn_row(d, y, labels, primary_idx=-1, on_idx=-1):
    n=len(labels); bw=(W-14-6*n)/n
    for i,l in enumerate(labels):
        btn(d, 7+3+i*(bw+6), y, bw, 42, l, i==primary_idx, i==on_idx)

def edit():
    # 0.0.61 视觉分层:预览条上下文/选中高亮;十字区、动作组、
    # 底行三组用发丝线分隔,不堆卡片框;总高仍 219(不含顶栏/边距)
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "idle")
    body_top = TOP_H
    body_bot = TOP_H + 219
    pad = 6
    # 预览条
    py = body_top + pad + 2
    ph = 30
    rr(d, (pad+2, py, W-pad-2, py+ph), 10, fill=KEYFACE,
       outline=LINE, width=0.75)
    label = "已选中 4 字  "
    text(d, (pad+16, py+ph/2), label, 13, MUTED, "lm")
    lw = d.textlength(label, font=font(13)) / S
    selx = pad + 16 + lw
    selw = d.textlength("你好世界", font=font(13)) / S
    rr(d, (selx-4, py+4, selx+selw+4, py+ph-4), 5, fill=TINT)
    text(d, (selx, py+ph/2), "你好世界", 13, DEEP, "lm")
    # 中间:左十字(3/7) + 右动作组(4/7)
    my = py + ph + 4
    avail = (body_bot - pad) - my
    mh = avail * 2.4 / 3.4
    cw = (W - pad*2) * 3 / 7
    aw = (W - pad*2) - cw
    bx = pad
    cw3 = cw / 3
    ch3 = mh / 3
    def dkey(x, y, w, h, lab, fill=KEYFACE, fg=INK, size=15.5):
        rr(d, (x+2, y+2, x+w-2, y+h-2), 10, fill=fill,
           outline=LINE if fill == KEYFACE else None, width=0.75)
        text(d, (x+w/2, y+h/2), lab, size, fg, "mm")
    for col, row, lab in [(1, 0, "↑"), (0, 1, "←"), (2, 1, "→"), (1, 2, "↓")]:
        dkey(bx + col*cw3, my + row*ch3, cw3, ch3, lab)
    dkey(bx + cw3, my + ch3, cw3, ch3, "选择", TINT, DEEP, 12.5)
    ax = bx + cw
    rr(d, (ax+2, my+2, ax+aw-2, my+mh-2), 12, fill=KEYFACE,
       outline=LINE, width=0.75)
    half_h = mh / 2
    half_w = aw / 2
    for i, lab in enumerate(["全选", "复制"]):
        text(d, (ax + half_w/2 + i*half_w, my + half_h/2), lab, 14, INK, "mm")
    for i, lab in enumerate(["剪切", "粘贴"]):
        text(d, (ax + half_w/2 + i*half_w, my + half_h + half_h/2), lab,
             14, INK, "mm")
    d.line([(ax + half_w)*S, (my+8)*S, (ax + half_w)*S,
            (my+mh-8)*S], fill=LINE, width=int(1*S))
    d.line([(ax+8)*S, (my+half_h)*S, (ax+aw-8)*S, (my+half_h)*S],
           fill=LINE, width=int(1*S))
    # 底行:一组容器,发丝线分隔;转繁简与移动键之间留组间距
    by = my + mh + 4
    bh = body_bot - pad - by
    rr(d, (pad+2, by+2, W-pad-2, by+bh-2), 12, fill=FUNC,
       outline=LINE, width=0.75)
    labels = ["行首", "行尾", "删除", "清空", "转繁", "转简"]
    inner_w = (W - pad*2) - 4 - 5
    unit = inner_w / 6
    x = pad + 4
    for i, lab in enumerate(labels):
        if i == 4:
            x += 5
        text(d, (x + unit/2, by + bh/2), lab, 12.5,
             DEEP if i >= 4 else INK, "mm")
        x += unit
        if i < 5 and i != 3:
            d.line([x*S, (by+9)*S, x*S, (by+bh-9)*S], fill=LINE,
                   width=int(0.6*S))
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-edit.png"); print("edit", img.size)

def clipboard(cloud=False, search=False):
    # Gboard 式:页签/同步/关闭搬进顶栏两行,面板区只剩卡片;
    # 双列白卡已固定置顶,卡片动态高度(双列各自往下排,短条目
    # 矮卡、长条目高卡);占位示例短中长混排
    H = TOP_H + (349 if search else 219) + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "clipboard_search" if search else ("clipboard_cloud" if cloud else "clipboard"), menu="menu_back")
    y = TOP_H + 2
    if cloud:
        sections = [("最近", [
            ("IMG","图片 · 示例电脑 · 12-15 15:40",False),
            ("示例条目:手动上传云端的文字","示例电脑 · 12-15 15:40",False),
            ("示例条目:电脑上复制的一段稍长文字,卡片跟着长高,最多四行","示例电脑 · 12-15 14:02",False),
            ("示例条目:另一台设备同步来的文字,两行左右","另一台手机 · 12-15 11:26",False),
            ("示例条目四","示例电脑 · 12-14 22:18",False),
            ("示例条目五:中等长度的占位文字,往下滑还有","另一台手机 · 12-14 20:51",False),
            ("示例条目六","示例电脑 · 12-14 19:03",False),
            ("示例条目七:页签搬进顶栏后,面板整高都给卡片","示例电脑 · 12-14 18:27",False),
            ("示例条目八","另一台手机 · 12-14 17:40",False)])]
    else:
        sections = [("", [  # 默认最新:纯时间降序,不分固定/最近段
            ("示例条目:固定住的常用地址,长按取消固定","12-15 15:52",True),
            ("IMG","图片 · 12-15 15:31",False),
            ("示例条目一:刚复制的文字,长按可上传云端","12-15 15:31",False),
            ("示例条目二:这一条比较长,卡片会跟着长高,最多显示四行,超出的截断,点按粘贴全文","12-15 14:47",False),
            ("示例条目三:中等长度,两行左右的占位文字","12-15 13:20",False),
            ("示例条目四","12-15 12:05",False),
            ("示例条目五:再来一条中等的,往下滑还有","12-15 11:38",False),
            ("示例条目六","12-15 10:12",False),
            ("示例条目七:页签搬进顶栏后,面板整高都给卡片","12-15 09:47",False),
            ("示例条目八","12-15 09:03",False)])]
    def wrap(s2, max_w, size=13):
        lines=[]
        while s2 and len(lines)<4:
            line=s2
            while line and d.textlength(line, font=font(size))/S > max_w:
                line=line[:-1]
            if line==s2:
                lines.append(line); s2=""; break
            if len(lines)==3:
                line=line[:-1]+"…"; lines.append(line); s2=""; break
            lines.append(line); s2=s2[len(line):]
        return lines
    y += 2
    cw = (W-16-8)/2
    for title, items in sections:
        if not search: text(d,(14,y+14),title,11.5,MUTED,"lm")
        y += 4 if search else 24
        col_y = [y, y]  # 双列各自往下排,每张卡进较矮的那列
        for t,meta,pinned in items:
            is_img = t == "IMG"
            lines = [] if is_img else wrap(t,cw-22)
            ch = 128 if is_img else 30 + 15*len(lines)
            j = 0 if col_y[0] <= col_y[1] else 1
            x, cy = 8+j*(cw+8), col_y[j]
            rr(d,(x,cy,x+cw,cy+ch),12,fill=WHITE)
            if is_img:
                # 图片卡:缩略图占满卡宽,蓝白山水占位示意
                rr(d,(x+8,cy+8,x+cw-8,cy+ch-24),8,fill=(186,214,242))
                d.ellipse([(x+cw-52)*S,(cy+20)*S,(x+cw-32)*S,(cy+40)*S],
                          fill=(255,236,170))
                d.polygon([((x+8)*S,(cy+ch-24)*S),((x+62)*S,(cy+52)*S),
                           ((x+104)*S,(cy+ch-24)*S)], fill=(96,150,205))
                d.polygon([((x+66)*S,(cy+ch-24)*S),((x+118)*S,(cy+66)*S),
                           ((x+cw-8)*S,(cy+ch-24)*S)], fill=(62,118,184))
            for k,line in enumerate(lines):
                text(d,(x+11,cy+15+k*15),line,13,INK,"lm")
            text(d,(x+11,cy+ch-11),meta,10,SUB,"lm")
            if pinned:
                text(d,(x+cw-11,cy+ch-11),"已固定",10,DEEP,"rm")
            col_y[j] = cy + ch + 8
        y = max(col_y)
    # 默认最新预览不叠长按浮层,看清排序与时间序
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    if search:
        # 搜索态:卡片只占上半,键盘露出打字过滤
        d.rectangle([0,(TOP_H+178)*S,W*S,H*S],fill=BG)
        draw_keys(d, TOP_H+182, 0, pitch=41)
    name = ("preview-clipboard-search.png" if search else
            "preview-clipboard-cloud.png" if cloud else "preview-clipboard.png")
    img.save(f"{OUT}/{name}"); print(name, img.size)

def emoji():
    # 上排排序下排分类;分类不硬拆,全部分类连续段滚动,
    # 点分类下滑定位、滚动高亮跟随;段标题露头,下一段探头。
    # 长按固定小蓝点在格右上,退格贴底悬浮
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "emoji", menu="menu_back")
    ep = EMOJI_FONT if os.path.exists(EMOJI_FONT) else EMOJI_LINUX
    efont = ImageFont.truetype(ep, 109)
    def paste_emoji(e, cx, cy, size=25):
        tile = Image.new("RGBA", (140,140), (0,0,0,0))
        ImageDraw.Draw(tile).text((70,70), e, font=efont, anchor="mm", embedded_color=True)
        tile = tile.resize((int(size*S), int(size*S)), Image.LANCZOS)
        img.paste(tile, (int(cx*S-size*S/2), int(cy*S-size*S/2)), tile)
    faces = "🥰 😊 😄 😁 🤣 😍 😘 😎 🤔 🫡 😴 😭 😱 😏 🙄 🥺 😳 😀 😃 😆 🙂 🙃 😉 😌 😇 🤩 🥳 😋 😛 😜 🤪 😝 🤗 🤭 🤫 🤨 😐 😑 😶 😌 😔 😪 🤤".split()
    text(d, (12, TOP_H+10), "笑脸", 11, MUTED, "lm")
    for r in range(5):
        for i, e in enumerate(faces[r*8:(r+1)*8]):
            cx = 4 + i*(W-8)/8 + (W-8)/16
            cy = TOP_H + 19 + r*33 + 16.5
            paste_emoji(e, cx, cy, 25)
            if r == 1 and i == 6:  # 已固定示例:格右上小蓝点
                d.ellipse([(cx+13)*S, (cy-13)*S, (cx+18)*S, (cy-8)*S], fill=BLUE)
    text(d, (12, TOP_H+19+5*33+8), "人物", 11, MUTED, "lm")
    rr(d, (W-68, H-16-54, W-10, H-16-10), 20, fill=WHITE, outline=LINE, width=0.75)
    icon(d, "back", W-39, H-16-32, 0.95, INK)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-emoji.png"); print("emoji", img.size)

def emoji_kaomoji():
    # 颜文字段:整串一格 2 列宽,长串缩字号不挤碎;顶栏下排亮颜文字
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "emoji", menu="menu_back")
    # 盖掉下排重画:下滑到颜文字段,它自动滑入中间选择框
    d.rectangle([64*S, 42*S, 370*S, TOP_H*S], fill=TOP)
    cat_picker(d, ["笑脸","人物","动物","食物","活动","旅行","物体","符号","旗帜","颜文字"], 9)
    text(d, (12, TOP_H+10), "颜文字", 11, MUTED, "lm")
    # 预览字体缺部分颜文字字形,挑云端能渲染的示意整串排版(真机字体全)
    kao = ["(^_^)","(¬_¬)","(눈_눈)","(￣▽￣)~*","(≖_≖ )",
           "m(_ _)m","(づ￣ 3￣)づ","ʕ•ᴥ•ʔ","(=^･ω･^=)","(～￣▽￣)～"]
    for r in range(5):
        for c in range(2):
            cx = 4 + c*(W-8)/2 + (W-8)/4
            cy = TOP_H + 19 + r*34 + 17
            text(d, (cx, cy), kao[r*2+c], 13.5, INK, "mm")
    rr(d, (W-68, H-16-54, W-10, H-16-10), 20, fill=WHITE, outline=LINE, width=0.75)
    icon(d, "back", W-39, H-16-32, 0.95, INK)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-emoji-kaomoji.png"); print("emoji-kaomoji", img.size)

def symbols(raised=False):
    # 上排排序下排分类;分类不硬拆,全部分类连续段滚动,
    # 点分类下滑定位、滚动高亮跟随,段标题露头;
    # 长按固定小蓝点,悬浮退格;拉高多露几行
    body = 300 if raised else 219
    H = TOP_H + body + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "symbols", raised=raised, menu="menu_back")
    # 标点段打头:数字、逗号句号、书名号,下滑连续不硬拆
    items = "1 2 3 4 5 6 7 8 9 0 ， 。 《 》 — 、 ： ； （ ） ～ ‘ “ @ —— # & ？ ！ …".split()
    text(d, (12, TOP_H+10), "标点", 11, MUTED, "lm")
    y = TOP_H + 19
    bar_y = H - 16
    for start in range(0, len(items), 8):
        if y > bar_y: break
        for col, sym in enumerate(items[start:start+8]):
            cx = 4 + col*(W-8)/8 + (W-8)/16
            text(d, (cx, y+20), sym, 14 if len(sym)>1 else 19, INK, "mm")
            if sym == "？":  # 已固定示例
                d.ellipse([(cx+13)*S, (y+7)*S, (cx+18)*S, (y+12)*S], fill=BLUE)
        y += 40
    rr(d, (W-68, H-16-54, W-10, H-16-10), 20, fill=WHITE, outline=LINE, width=0.75)
    icon(d, "back", W-39, H-16-32, 0.95, INK)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    name = "preview-symbols-raised.png" if raised else "preview-symbols.png"
    img.save(f"{OUT}/{name}"); print(name, img.size)

def translate():
    # 翻译双行可输入:上中下英,两张预览——上方输入态(上行选中
    # 打中文,下行英文译文)/下方输入态(下行选中打英文,上行中文
    # 译文);右侧框上语言/⇄/下语言,无翻译栏总高不变
    H = TOP_H + 219 + 16
    for mode, fname in (("translate", "preview-translate.png"),
                        ("translate_bottom", "preview-translate-bottom.png"),
                        ("translate_typing",
                         "preview-translate-typing.png")):
        img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
        topbar(d, mode)
        draw_keys(d, TOP_H + 4, 0)
        gy = H-9
        rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
        img.save(f"{OUT}/{fname}"); print(fname, img.size)

def translate_popup():
    # 语言弹窗:点右侧框上/下语言弹出浮层,给该行选一种语言;
    # 遮罩点外关闭,该行当前语言蓝字+下划线(S2)
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "translate")
    draw_keys(d, TOP_H + 4, 0)
    # 遮罩盖键盘区
    scrim = Image.new("RGBA", (W*S, (219+16)*S), (27, 42, 61, 85))
    img.paste(Image.alpha_composite(
        img.crop((0, TOP_H*S, W*S, H*S)).convert("RGBA"), scrim
    ).convert("RGB"), (0, TOP_H*S))
    d = ImageDraw.Draw(img)
    # 卡片靠右上:2列×2行四种语言,宽316,每格48高,
    # 上行当前中文高亮
    names = ["中文", "English", "日本語", "한국어"]
    cx1, cy1 = W-8-316, TOP_H+8
    ch = 6 + 2*48 + 5 + 6
    rr(d, (cx1, cy1, W-8, cy1+ch), 16, fill=(248,251,254), outline=LINE, width=0.75)
    y = cy1 + 6
    for r in range(2):
        if r > 0:
            d.line([(cx1+16)*S, (y+2)*S, (W-24)*S, (y+2)*S], fill=LINE, width=2)
            y += 5
        for c in range(2):
            i = r*2 + c
            x1 = cx1 + 6 + c*154
            text(d, (x1+75, y+24), names[i], 14, DEEP if i == 0 else INK, "mm")
            if i == 0: sel_line(d, x1+75, y+36, len(names[i])*14)
        y += 48
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-translate-popup.png")
    print("translate-popup", img.size)

def cand_expand():
    # 候选展开页:两行顶栏常驻,键盘区变全部候选网格
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "cand_lai")  # 展开态右下仍四宫格常驻
    y = TOP_H  # 0.0.18 删标题行,网格直接开始
    # 0.0.30 展开分区:lai 一级->二级单字->词区->三级->表外,
    # 词不抢单字首位,繁体(來)已滤,生僻垫后滚动到底
    rows = [["来","赖","莱","睐","涞","崃","癞"],
            ["籁","赉","铼","濑","徕","黧","来了"],
            ["来说","来到","来自","来看","来源"],
            ["来不及","来回","来往","来访","来信"],
            ["梾","俫","釐","瀬","唻","鵣","婡"]]
    cy = y + 9
    for r, row in enumerate(rows):
        x = 9
        for i, w in enumerate(row):
            wd = 22 + len(w)*16 + 6
            # 细格子:每格细描边分隔,首选蓝字+下划线无底(S2)
            rr(d, (x, cy, x+wd, cy+42), 8, fill=PANEL_BTN,
               outline=LINE, width=0.75)
            text(d, (x+wd/2, cy+21), w, 15.5,
                 DEEP if (r == 0 and i == 0) else INK, "mm")
            if r == 0 and i == 0: sel_line(d, x+wd/2, cy+32, len(w)*16)
            x += wd + 4
        cy += 48
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-candidates.png"); print("candidates", img.size)

def function(clipboard=False):
    # 四宫格方块瓷砖:通用六项3x2,剪贴板同步三项3x1单排近方形;
    # 0.0.61 图标/标题/状态按横屏压缩后的高度重排,状态不再裁半截
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "idle")
    if clipboard:
        tiles = [("clip", "同步剪贴板", "立即同步", True, DEEP),
                 ("gear", "自动同步", "● 开", True, DEEP),
                 ("gear", "同步设置", "坚果云账号", False, MUTED)]
        cols, rows_n = 3, 1
    else:
        tiles = [("edit", "编辑", None, False, None),
                 ("lift", "应用内容", "● 抬高", True, DEEP),
                 ("translate", "翻译模式", None, False, None),
                 ("clip", "剪贴板", None, False, None),
                 ("float", "悬浮键盘", "○ 关", False, MUTED),
                 ("gear", "设置", None, False, None)]
        cols, rows_n = 3, 2
    pad, gap = 10, 8
    tw = (W - pad*2 - gap*(cols-1)) / cols
    if clipboard:
        th = 132
        y0 = TOP_H + (219 - th) / 2
    else:
        th = (219 - pad*2 - gap*(rows_n-1)) / rows_n
        y0 = TOP_H + pad
    for i, (kind, title, status, on, status_fg) in enumerate(tiles):
        x = pad + (i % cols) * (tw + gap)
        y = y0 + (i // cols) * (th + gap)
        tinted = (kind == "float" and on) or (kind == "lift" and "遮盖" in (status or ""))
        rr(d, (x, y, x+tw, y+th), 16, fill=TINT if tinted else KEYFACE)
        cx = x + tw/2
        iy = y + th/2 - (16 if status else 8)
        if kind == "translate":
            text(d, (cx-5, iy-5), "文", 13, ICON, "mm")
            text(d, (cx+7, iy+7), "A", 12, ICON, "mm")
        elif kind == "trad":
            text(d, (cx, iy), "#", 22, ICON, "mm")
        else:
            icon(d, kind, cx, iy, 1.0)
        text(d, (cx, iy+22), title, 12.5, INK, "mm")
        if status:
            text(d, (cx, iy+40), status, 10, status_fg, "mm")
            if on:
                wd = d.textlength(status, font=font(10)) / S
                sel_line(d, cx, iy+46, wd)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    name = ("preview-clipboard-function.png" if clipboard
            else "preview-function.png")
    img.save(f"{OUT}/{name}"); print(name, img.size)

def settings():
    # 设置页克制悬浮版:真机比例 412x892,状态栏(38)+挖孔+手势条。
    # 诊断旧版:每行大药丸+阴影叠阴影、左栏拉满整屏、值胶囊+箭头
    # 重复、页眉巨型气泡、无分组层级。新版:页眉纯文字,左栏一个
    # 小浮岛紧凑堆分类,右侧每组一个白色悬浮容器、行内发丝线,
    # 值纯文字,阴影只一层轻的。
    H=892; STATUS=38; NAV=24; RAIL=76; X=RAIL+24; RX=W-14
    HEAD=STATUS+14; CONTENT=HEAD+58
    cats=["启用","键盘","输入","词典","语音","纠错","同步","数据","关于"]
    def bubble(img,box,r,fill=WHITE,shadow=22):
        sh=Image.new("RGBA",img.size,(0,0,0,0)); sd=ImageDraw.Draw(sh)
        sd.rounded_rectangle([(box[0])*S,(box[1]+2)*S,(box[2])*S,(box[3]+2)*S],
                             radius=r*S,fill=(74,116,166,shadow))
        img.paste(Image.alpha_composite(img.convert("RGBA"),
                  sh.filter(ImageFilter.GaussianBlur(4*S))).convert("RGB"),(0,0))
        d=ImageDraw.Draw(img)
        rr(d,box,r,fill=fill,outline=(220,233,247),width=0.75)
        return d
    def page(sel):
        img=Image.new("RGB",(W*S,H*S),(240,244,250)); d=ImageDraw.Draw(img)
        text(d,(20,STATUS/2),"16:33",12,INK,"lm")
        d.ellipse([(W/2-11)*S,7*S,(W/2+11)*S,29*S],fill=(20,24,30))
        d.ellipse([(W/2-4)*S,14*S,(W/2+4)*S,22*S],fill=(52,72,96))
        for i in range(4):
            bx=RX-58+i*7
            d.rectangle([bx*S,(STATUS/2+5-(i+1)*2.4)*S,(bx+4)*S,(STATUS/2+5)*S],fill=INK)
        rr(d,(RX-26,STATUS/2-6,RX-2,STATUS/2+6),3,outline=INK,width=1.2)
        d.rectangle([(RX-24)*S,(STATUS/2-4)*S,(RX-9)*S,(STATUS/2+4)*S],fill=INK)
        # 页眉纯文字
        text(d,(20,HEAD),"雪Touch",20,INK,"la")
        text(d,(RX,HEAD+6),"v0.0.58",12.5,MUTED,"ra")
        text(d,(20,HEAD+30),"语音模型已就绪 · 同步已配置 · 云端纠错关",12.5,MUTED,"la")
        # 左栏浮岛:一个容器,分类44高紧凑堆顶部
        rail_h=12+len(cats)*44+(len(cats)-1)*2
        d=bubble(img,(14,CONTENT,14+RAIL,CONTENT+rail_h),20,WHITE,22)
        for i,c in enumerate(cats):
            by=CONTENT+6+i*46
            text(d,(14+RAIL/2,by+22),c,13.5,DEEP if i==sel else MUTED,"mm")
            if i==sel: sel_line(d, 14+RAIL/2, by+34, len(c)*13)
        rr(d,(W*0.38,H-13,W*0.62,H-9),2,fill=(140,155,175))
        return img,[CONTENT+2]
    def group(img,y,rows):
        # rows: (title,sub,kind,val)
        hs=[60 if r[1] else 52 for r in rows]
        gh=12+sum(hs)
        d=bubble(img,(X,y[0],RX,y[0]+gh),20,WHITE,22)
        cy=y[0]+6
        for i,(title,sub,kind,val) in enumerate(rows):
            h=hs[i]; mid=cy+h/2
            if sub:
                text(d,(X+20,cy+12),title,14.5,INK,"la")
                text(d,(X+20,cy+35),sub,11.5,MUTED,"la")
            else:
                text(d,(X+20,mid),title,14.5,INK,"lm")
            if kind=="switch":
                rr(d,(RX-62,mid-11,RX-16,mid+11),11,fill=BLUE if val else (201,216,236))
                cx=RX-27 if val else RX-51
                d.ellipse([(cx-9)*S,(mid-9)*S,(cx+9)*S,(mid+9)*S],fill=WHITE)
            elif kind in ("cycle","action"):
                if val: text(d,(RX-30,mid),val,13.5,DEEP,"rm")
                text(d,(RX-16,mid),"›",15,(169,188,212),"mm")
            if i<len(rows)-1:
                d.line([(X+20)*S,(cy+h)*S,(RX-14)*S,(cy+h)*S],fill=(227,236,246),width=2)
            cy+=h
        y[0]+=gh+12
    def fold_group(img,y,title,rows,expanded=True):
        # 二级折叠组:标题行+箭头,展开才画小项
        hs=[60 if r[1] else 52 for r in rows] if expanded else []
        gh=12+48+sum(hs)
        d=bubble(img,(X,y[0],RX,y[0]+gh),20,WHITE,22)
        text(d,(X+20,y[0]+30),title,13.5,INK,"lm")
        text(d,(RX-20,y[0]+30),"收起" if expanded else "展开",15,MUTED,"mm")
        if expanded:
            # 复用 group 的行绘制:临时把 y 移到标题下再画无框行
            cy=y[0]+54
            for i,(t,sub,kind,val) in enumerate(rows):
                h=hs[i]; mid=cy+h/2
                if sub:
                    text(d,(X+20,cy+12),t,14.5,INK,"la")
                    text(d,(X+20,cy+35),sub,11.5,MUTED,"la")
                else:
                    text(d,(X+20,mid),t,14.5,INK,"lm")
                if kind=="switch":
                    rr(d,(RX-62,mid-11,RX-16,mid+11),11,fill=BLUE if val else (201,216,236))
                    cx=RX-27 if val else RX-51
                    d.ellipse([(cx-9)*S,(mid-9)*S,(cx+9)*S,(mid+9)*S],fill=WHITE)
                elif kind in ("cycle","action"):
                    if val: text(d,(RX-30,mid),val,13.5,DEEP,"rm")
                    text(d,(RX-16,mid),"›",15,(169,188,212),"mm")
                if i<len(rows)-1:
                    d.line([(X+20)*S,(cy+h)*S,(RX-14)*S,(cy+h)*S],fill=(227,236,246),width=2)
                cy+=h
        y[0]+=gh+12
    def field(img,y,label,value=""):
        d=bubble(img,(X,y[0],RX,y[0]+84),20,WHITE,20)
        text(d,(X+16,y[0]+11),label,11.5,MUTED,"la")
        rr(d,(X+14,y[0]+32,RX-14,y[0]+72),12,fill=(242,247,253))
        if value: text(d,(X+26,y[0]+43),value,13.5,INK,"la")
        y[0]+=96
    def buttons(img,y,specs):
        n=len(specs); bw=(RX-X-8*(n-1))/n
        for i,(label,primary) in enumerate(specs):
            x=X+i*(bw+8)
            d=bubble(img,(x,y[0],x+bw,y[0]+42),16,BLUE if primary else WHITE,24 if primary else 16)
            text(d,(x+bw/2,y[0]+21),label,13.5,WHITE if primary else INK,"mm")
        y[0]+=54
    def note(img,y,lines):
        d=ImageDraw.Draw(img)
        for i,ln in enumerate(lines):
            text(d,(X+8,y[0]+4+i*19),ln,12,MUTED,"la")
        y[0]+=12+len(lines)*19
    img,y=page(0)
    group(img,y,[("在系统设置里启用","","action","已启用"),
                 ("切换到雪Touch","","action","当前"),
                 ("麦克风权限","","action","已授权")])
    img.save(f"{OUT}/preview-settings-enable.png"); print("preview-settings-enable.png",img.size)
    img,y=page(1)
    fold_group(img,y,"按键反馈",[("按键震动","","switch",True),
                 ("震动强度","","cycle","中"),
                 ("按键音","","switch",False)],True)
    fold_group(img,y,"键盘外观",[("键盘高度","","cycle","标准"),
                 ("候选字号","","cycle","标准"),
                 ("候选个数","","cycle","30")],False)
    img.save(f"{OUT}/preview-settings.png"); print("preview-settings.png",img.size)
    img,y=page(6)
    group(img,y,[("自动同步","复制后推送,打开键盘拉取","switch",True),
                 ("历史条数上限","","cycle","50"),
                 ("历史保留时长","","cycle","30 天")])
    field(img,y,"WebDAV 地址","https://dav.jianguoyun.com/dav/")
    field(img,y,"坚果云账号")
    field(img,y,"应用密码 · 不是登录密码,只存本机")
    buttons(img,y,[("保存",True),("测试连接",False),("立即同步",False)])
    note(img,y,["应用密码在坚果云网页版 → 账户信息 →","安全选项 → 第三方应用管理里生成。"])
    d=ImageDraw.Draw(img)
    text(d,(X+8,y[0]+2),"剪贴板历史",12.5,MUTED,"la"); y[0]+=28
    text(d,(X+8,y[0]+4),"还没有记录。",13,MUTED,"la")
    img.save(f"{OUT}/preview-settings-2.png"); print("preview-settings-2.png",img.size)
    # 语音页:模型没下完+残文件单独一行(断点续传)
    img,y=page(4)
    note(img,y,["模型没下完 · 残留 128MB,点继续下载接着下"])
    buttons(img,y,[("继续下载",True)])
    note(img,y,["下载残文件 · 128MB · 2 个(半成品/旧残留)"])
    buttons(img,y,[("删除残文件",False)])
    note(img,y,["Paraformer 大版 int8,本地识别,录音不上传。",
                "下载失败会保留已下部分,下次接着下,不用从头来。"])
    img.save(f"{OUT}/preview-settings-voice-part.png"); print("preview-settings-voice-part.png",img.size)
    # 语音组合:识别->切段->标点,每槽一个折叠容器,切换先确认
    img,y=page(4)
    fold_group(img,y,"当前组合",[("识别:增强 Fun-ASR-Nano","","cycle",""),
                 ("切段:Silero VAD","","cycle",""),
                 ("标点:自带标点","","cycle","")],True)
    fold_group(img,y,"识别模型 · 基础 Paraformer",[("使用基础模型","","cycle","切换")],False)
    fold_group(img,y,"识别模型 · 增强 Fun-ASR-Nano",[("使用增强模型","","cycle","使用中"),
                 ("已就绪 · 963MB","","cycle",""),
                 ("重新下载 / 删除增强模型","","cycle","")],True)
    fold_group(img,y,"VAD 切段 · Silero",[],False)
    fold_group(img,y,"本地标点 · 基础档用",[],False)
    img.save(f"{OUT}/preview-voice-tiers.png"); print("preview-voice-tiers.png",img.size)

def raised_emoji():
    # ∧○∨ 拖动跟手中间态(0.0.20):拖到哪停哪,这里 body=263
    # (默认 219 与上限之间的任意高度,不是固定台阶),箭头蓝底白线
    H = TOP_H + 263 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "emoji", raised=True, menu="menu_back")
    faces = "😀 😃 😄 😁 😆 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨".split()
    for r in range(7):
        for i, e in enumerate(faces[r*8:(r+1)*8]):
            paste_emoji_top(d, e, 4 + i*(W-8)/8 + (W-8)/16,
                            TOP_H+2+r*33+16, 25)
    rr(d, (W-68, H-16-54, W-10, H-16-10), 20, fill=WHITE, outline=LINE, width=0.75)
    icon(d, "back", W-39, H-16-32, 0.95, INK)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-raised.png"); print("raised", img.size)


def emoji_search():
    # 表情搜索顶栏两栏:上栏恒搜索框(组词不消失),下栏打字
    # 候选栏(拼音候选,首选蓝字下划线;没组词空着不放常用词);
    # 结果贴键盘区上方一体排版,无单独搜索行/提示行,总高不变
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "idle", menu="menu_back")
    d.rectangle([67*S,0,369*S,TOP_H*S], fill=TOP)
    rr(d, (74, 5, 364, 37), 16, fill=WHITE, outline=LINE, width=0.75)
    d.ellipse([82*S,15*S,94*S,27*S], outline=MUTED, width=int(1.6*S))
    d.line([93*S,26*S,98*S,31*S], fill=MUTED, width=int(1.6*S))
    text(d, (104, 21), "搜索表情", 14, MUTED, "lm")
    text(d, (348, 21), "×", 16, MUTED, "mm")
    # 下栏候选:打 kaixin 时的智能序,空格选首选进查询串
    x = 70
    for i, kw in enumerate(["开心","开新","开信","开行","开欣","开性"]):
        w = 50
        text(d, (x+w/2, 62), kw, 15, DEEP if i == 0 else INK, "mm")
        if i == 0: sel_line(d, x+w/2, 74, len(kw)*15)
        x += w
        if x > 360: break
    for vx in (66, W-43):
        d.line([vx*S,8*S,vx*S,73*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([67*S,42*S,(W-44)*S,42*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([(W-42)*S,42*S,(W-2)*S,42*S], fill=TOP_LINE, width=TOP_LINE_W)
    d.line([2*S,TOP_H*S,(W-2)*S,TOP_H*S], fill=TOP_LINE, width=TOP_LINE_W)
    # 组词拼音条横在两栏中间替代分隔线(淡蓝+黄光标)
    d.rectangle([2*S,33*S,60*S,51*S], fill=TOP)
    text(d, (6, 42), "kaixin", 12.5, COMP, "lm")
    d.line([46*S,36*S,46*S,48*S], fill=COMP_CURSOR, width=int(2*S))
    results_h = round(219*0.35)
    hot = "😊 😄 😁 🥰 😍 😘 😎 🤔 😴 😭 😱 🙏 👏 💪 ❤️ 🔥".split()
    for r in range(2):
        for i, e in enumerate(hot[r*8:(r+1)*8]):
            paste_emoji_top(d, e, 4 + i*(W-8)/8 + (W-8)/16,
                            TOP_H+6+r*40+16, 25)
    keys_y = TOP_H + results_h
    draw_keys(d, keys_y+4, 0, pitch=(219-results_h-7)/4)
    gy = H-9
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-emoji-search.png")
    print("emoji-search", img.size)

def handle_preview():
    # 调整键 ∧○∨:左放大看对称,右实际尺寸(顶栏右上 40x42 内 24dp)
    img = Image.new("RGB", (412*S, 300*S), BG); d = ImageDraw.Draw(img)
    rr(d, (36, 36, 196, 196), 16, fill=WHITE, outline=VLINE, width=1)
    # 中心十字参考线
    d.line([116*S,44*S,116*S,188*S], fill=(195,212,234), width=2)
    d.line([44*S,116*S,188*S,116*S], fill=(195,212,234), width=2)
    icon(d, "handle", 116, 116, 4.0, ICON)
    text(d, (116, 222), "放大", 14, INK, "mm")
    # 实际尺寸:模拟顶栏右上格
    rr(d, (296, 95, 336, 137), 8, fill=TOP, outline=VLINE, width=1)
    d.line([316*S,95*S,316*S,137*S], fill=(195,212,234), width=2)
    icon(d, "handle", 316, 116, 1.0, ICON)
    text(d, (316, 222), "实际尺寸", 14, INK, "mm")
    img.save(f"{OUT}/preview-handle.png"); print("handle", img.size)

def menu_states():
    # 四宫格四态放大并排+实际尺寸(顶栏17dp):普通/返回/展开/语音
    img = Image.new("RGB", (667*S, 300*S), BG); d = ImageDraw.Draw(img)
    for i, (kind, title, sub) in enumerate([
            ("menu", "普通", "空闲 / 其他状态"),
            ("menu_back", "返回", "表情页 · 符号页"),
            ("menu_expand", "展开", "打字组词"),
            ("menu_voice", "语音", "优化星星")]):
        cx = 83 + i*167
        rr(d, (cx-57, 23, cx+57, 143), 14, fill=WHITE, outline=VLINE, width=1)
        icon(d, kind, cx, 83, 4.4)
        text(d, (cx, 160), title, 15, INK, "mm")
        text(d, (cx, 182), sub, 10, MUTED, "mm")
        # 实际尺寸:17dp 图标(u=17/24)带中心参考线
        rr(d, (cx-21, 205, cx+21, 247), 8, fill=TOP, outline=VLINE, width=1)
        d.line([cx*S,205*S,cx*S,247*S], fill=(195,212,234), width=1)
        d.line([(cx-21)*S,226*S,(cx+21)*S,226*S], fill=(195,212,234), width=1)
        icon(d, kind, cx, 226, 17/24)
        text(d, (cx, 264), "实际尺寸", 10, MUTED, "mm")
    img.save(f"{OUT}/preview-menu-states.png"); print("menu-states", img.size)

def grid_icons():
    # 四态图标 2x2 排:左上normal/右上back/左下expand/右下voice
    img = Image.new("RGB", (412*S, 412*S), BG); d = ImageDraw.Draw(img)
    for (kind, title), (cx, cy) in zip(
            [("menu", "normal"), ("menu_back", "back"),
             ("menu_expand", "expand"), ("menu_voice", "voice")],
            [(103, 96), (309, 96), (103, 302), (309, 302)]):
        rr(d, (cx-72, cy-72, cx+72, cy+72), 18, fill=WHITE, outline=VLINE, width=1)
        icon(d, kind, cx, cy, 5.2)
        text(d, (cx, cy+92), title, 15, INK, "mm")
    img.save(f"{OUT}/preview-grid-icons.png"); print("grid-icons", img.size)

def cursor_swipe():
    """键盘区左右滑移光标示意:横滑箭头+组词 da|zi 蓝光标;
    退格长按上下滑清光标前/后箭头。只示意手势,不进真机界面。"""
    H = TOP_H + 219 + 16
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    topbar(d, "cand")
    draw_keys(d, TOP_H + 4, 0, "中文 · 长按说话", -1)
    y = TOP_H + 4 + 52 + 26  # 第二排键中心附近
    for x0, x1 in [(70, 150), (262, 342)]:
        d.line([x0*S, y*S, x1*S, y*S], fill=BLUE, width=int(2.2*S))
        for xx, sgn in [(x0, -1), (x1, 1)]:
            d.polygon([(xx*S, y*S), ((xx-sgn*9)*S, (y-5)*S),
                       ((xx-sgn*9)*S, (y+5)*S)], fill=BLUE)
    text(d, (W/2, y-16), "键盘区左右滑移光标", 11.5, DEEP, "mm")
    # 退格键(第一排右端)上下箭头:上清光标前,下清光标后
    bx, by = W-39, TOP_H + 4 + 52*2 + 26
    for dy, sgn in [(-34, -1), (34, 1)]:
        d.line([bx*S, (by+sgn*8)*S, bx*S, (by+dy)*S], fill=DEEP,
               width=int(2.2*S))
        d.polygon([(bx*S, (by+dy+sgn*6)*S), ((bx-5)*S, (by+dy)*S),
                   ((bx+5)*S, (by+dy)*S)], fill=DEEP)
    text(d, (bx-46, by-40), "退格长按上滑清前", 10, DEEP, "rm")
    text(d, (bx-46, by+40), "退格长按下滑清后", 10, DEEP, "rm")
    img.save(f"{OUT}/preview-cursor-swipe.png")
    print("preview-cursor-swipe.png", img.size)


def selected_s2():
    # 选中态 S2 总览:左四键繁简开/候选首选、剪贴板页签排序、
    # 表情排序分类框、翻译行语言、设置左栏/语言弹窗当前项
    rows = [("左四键(繁简开)+候选首选", "cand", True),
            ("剪贴板页签/排序", "clipboard", False),
            ("表情排序/分类选择框", "emoji", False),
            ("翻译输入行/语言", "translate", False)]
    H = 40 + len(rows)*(TOP_H+24) + 132
    img = Image.new("RGB", (W*S, H*S), BG); d = ImageDraw.Draw(img)
    text(d, (14, 20), "选中态 S2 · 蓝字+下划线,无底色", 16, INK, "lm")
    y = 40
    for title, mode, trad in rows:
        text(d, (14, y+10), title, 12, MUTED, "lm")
        sub = Image.new("RGB", (W*S, TOP_H*S), TOP)
        sd = ImageDraw.Draw(sub)
        topbar(sd, mode, trad_on=trad,
               menu="menu_back" if mode in ("clipboard", "emoji") else None)
        img.paste(sub, (0, (y+22)*S))
        y += TOP_H + 24
        d = ImageDraw.Draw(img)
    # 设置左栏 + 语言弹窗当前项
    text(d, (14, y+10), "设置左栏 / 语言弹窗当前项", 12, MUTED, "lm")
    rr(d, (14, y+24, 90, y+24+92), 16, fill=WHITE, outline=LINE, width=0.75)
    for i, c in enumerate(["启用", "键盘", "输入"]):
        cy = y+24+16+i*30
        text(d, (52, cy), c, 13.5, DEEP if i == 1 else MUTED, "mm")
        if i == 1: sel_line(d, 52, cy+11, len(c)*13)
    rr(d, (120, y+24, 398, y+24+92), 16, fill=WHITE, outline=LINE, width=0.75)
    for i, nm in enumerate(["中文", "English", "日本語", "한국어"]):
        cx = 120 + 70 + (i % 2)*139
        cy = y+24+24+(i//2)*46
        text(d, (cx, cy), nm, 14, DEEP if i == 0 else INK, "mm")
        if i == 0: sel_line(d, cx, cy+12, len(nm)*14)
    img.save(f"{OUT}/preview-selected-s2.png")
    print("preview-selected-s2.png", img.size)

def landscape():
    # 横屏:不用全屏 extract,应用在键盘上方让位可见;默认总高
    # 封顶屏高 68%(800x366 屏:键盘 249dp,应用露 117dp),
    # 顶栏两行不变,键行从 48dp 压到约 36dp
    global W
    SW, SH = 800, 366
    kb_h = round(SH * 0.68)          # 249
    body = kb_h - TOP_H - 1 - 16     # 151
    img = Image.new("RGB", (SW*S, SH*S), (248, 250, 253))
    d = ImageDraw.Draw(img)
    # 应用区:输入框+内容,证明应用拿到输入法高度让位、没被盖
    rr(d, (24, 18, SW-24, 58), 12, fill=WHITE, outline=LINE, width=1)
    text(d, (50, 38), "在这里输入…", 15, MUTED, "lm")
    d.line([40*S, 28*S, 40*S, 48*S], fill=BLUE, width=int(2*S))
    text(d, (24, 82), "应用内容(横屏可见,不再被全屏 extract 盖住)",
         13, MUTED, "lm")
    old_w = W; W = SW
    kb = Image.new("RGB", (SW*S, kb_h*S), BG); kd = ImageDraw.Draw(kb)
    topbar(kd, "idle")
    draw_keys(kd, TOP_H + 4, 0, pitch=(body-7)/4)
    gy = kb_h-9
    rr(kd, (SW*0.38, gy, SW*0.62, gy+4), 2, fill=(140,155,175))
    W = old_w
    img.paste(kb, (0, (SH-kb_h)*S))
    img.save(f"{OUT}/preview-landscape.png")
    print("landscape", img.size)


def _mix(a, b, t):
    return tuple(int(round(a[i]*(1-t) + b[i]*t)) for i in range(3))

def mini_keyboard(d, x, y, w, h, primary, bg, key, ink, radius=13):
    line = _mix(bg, ink, 0.14)
    top = _mix(bg, key, 0.60)
    rr(d, (x, y, x+w, y+h), 12, fill=bg, outline=line, width=0.75)
    rr(d, (x, y, x+w, y+18), 12, fill=top)
    rr(d, (x, y+9, x+w, y+18), 0, fill=top)
    text(d, (x+8, y+12), "你好", 7.5, primary, "lm")
    text(d, (x+30, y+12), "世界", 7.5, _mix(ink, bg, 0.25), "lm")
    pad, gap = 5, 1.6
    kt = y + 18 + pad
    rows_h = h - (kt - y) - pad - 2
    row_h = (rows_h - gap*3) / 4
    kw = (w - pad*2 - gap*9) / 10
    def k(x0, y0, w0, h0, fill, lab="", fg=None):
        rad = min(radius, h0/2)
        rr(d, (x0, y0, x0+w0, y0+h0), rad, fill=fill,
           outline=line if fill != primary else None, width=0.6)
        if lab:
            text(d, (x0+w0/2, y0+h0/2), lab, 7,
                 fg or (WHITE if fill == primary else ink), "mm")
    for r, letters in enumerate(["qwertyuiop", "asdfghjkl"]):
        yy = kt + r*(row_h+gap)
        for i in range(len(letters)):
            xx = x + pad + i*(kw+gap) + (row_h*0 if r == 0 else (kw+gap)*0.5)
            k(xx, yy, kw, row_h, key if i >= 3 else _mix(key, bg, 0.22),
              letters[i])
    yy = kt + 2*(row_h+gap)
    unit = (w - pad*2) / 9
    k(x+pad, yy, unit*1.3-gap, row_h, _mix(key, bg, 0.22), "Aa")
    for i in range(7):
        k(x+pad+unit*1.3+i*(unit-gap), yy, unit-gap*2, row_h, key,
          "zxcvbnm"[i])
    k(x+w-pad-unit*1.3, yy, unit*1.3-gap, row_h, _mix(key, bg, 0.22), "删")
    yy = kt + 3*(row_h+gap)
    k(x+pad, yy, unit, row_h, _mix(key, bg, 0.22), "123")
    k(x+pad+unit, yy, w-pad*2-unit*2.4, row_h, key, "")
    k(x+w-pad-unit*1.4, yy, unit*1.4, row_h, primary, "换行")

def theme_settings():
    # 设置「键盘外观」主题区:滑动选预设 + 小键盘预览 + 自定义色板
    H = 840; STATUS = 38; RAIL = 76
    X = RAIL + 24; RX = W - 14
    HEAD = STATUS + 14; CONTENT = HEAD + 58
    img = Image.new("RGB", (W*S, H*S), (240,244,250)); d = ImageDraw.Draw(img)
    text(d, (20, STATUS/2), "16:33", 12, INK, "lm")
    d.ellipse([(W/2-11)*S, 7*S, (W/2+11)*S, 29*S], fill=(20,24,30))
    d.ellipse([(W/2-4)*S, 14*S, (W/2+4)*S, 22*S], fill=(52,72,96))
    text(d, (20, HEAD), "雪Touch", 20, INK, "la")
    text(d, (RX, HEAD+6), "v0.0.61", 12.5, MUTED, "ra")
    text(d, (20, HEAD+30), "主题可切;蓝白为默认", 12.5, MUTED, "la")
    # 左栏
    rr(d, (14, CONTENT, 14+RAIL, CONTENT+len(["启用","键盘","输入","词典","语音","纠错","同步","数据","关于"])*46+12),
       20, fill=(255,255,255), outline=(220,233,247), width=0.75)
    for i, c in enumerate(["启用","键盘","输入","词典","语音","纠错","同步","数据","关于"]):
        by = CONTENT + 6 + i*46
        text(d, (14+RAIL/2, by+22), c, 13.5, DEEP if i == 1 else MUTED, "mm")
        if i == 1: sel_line(d, 14+RAIL/2, by+34, len(c)*13)
    # 右侧键盘外观组
    gy = CONTENT
    gh = 760
    rr(d, (X, gy, RX, gy+gh), 20, fill=(255,255,255),
       outline=(220,233,247), width=0.75)
    text(d, (X+20, gy+26), "键盘外观", 13.5, INK, "lm")
    text(d, (RX-22, gy+26), "收起", 13, MUTED, "rm")
    text(d, (X+20, gy+58), "主题", 13, INK, "lm")
    # 自定义紫调预览
    cp = dict(primary=(123,97,201), bg=(243,238,255), key=(255,255,255),
              ink=(34,26,51))
    mini_keyboard(d, X+16, gy+72, RX-X-32, 86,
                  cp["primary"], cp["bg"], cp["key"], cp["ink"], 13)
    # 滑动选择主题:自定义居中
    swipe_pick(d, ["蓝白","深色","纯白极简","秋日暖色","自定义"], 4,
               X+12, RX-12, gy+184, 66, 70)
    text(d, (X+20, gy+208), "改完预览立即变;点「保存主题」后回键盘生效。",
         11, MUTED, "lm")
    text(d, (X+20, gy+238), "自定义颜色", 12, MUTED, "lm")
    rows = [("主色", "#7B61C9", (123,97,201),
             [(43,125,224),(60,154,95),(15,163,163),(194,112,61),
              (123,97,201),(210,82,127),(24,42,64),(102,112,124)]),
            ("背景", "#F3EEFF", (243,238,255),
             [(226,235,246),(255,255,255),(247,236,221),(18,24,32),
              (240,244,250),(238,243,248),(253,242,248),(234,243,236)]),
            ("键面", "#FFFFFF", (255,255,255),
             [(255,255,255),(247,249,252),(255,249,240),(35,47,61),
              (240,243,248),(239,247,255),(245,240,255),(240,250,244)]),
            ("文字", "#221A33", (34,26,51),
             [(24,42,64),(61,43,31),(20,24,29),(230,237,245),
              (47,58,70),(74,58,90),(90,46,46),(31,58,52)])]
    ry = gy + 252
    for name, hexv, cur, sw in rows:
        text(d, (X+24, ry+17), name, 12.5, INK, "lm")
        rr(d, (X+66, ry+3, X+150, ry+31), 10, fill=(242,247,253))
        text(d, (X+74, ry+17), hexv, 11.5, INK, "lm")
        for j, c in enumerate(sw[:6]):
            sx = X+150 + j*24
            rr(d, (sx, ry+5, sx+22, ry+27), 7, fill=c,
               outline=DEEP if c == cur else (210,220,232), width=1.2 if c == cur else 0.6)
        ry += 42
    # 圆角滑杆
    text(d, (X+24, ry+18), "键圆角", 12.5, INK, "lm")
    text(d, (X+84, ry+18), "13dp", 11.5, DEEP, "lm")
    d.line([(X+150)*S, (ry+19)*S, (RX-30)*S, (ry+19)*S],
           fill=(210,220,232), width=int(3*S))
    kx = X+150 + (RX-30-(X+150))*13/20
    d.line([(X+150)*S, (ry+19)*S, kx*S, (ry+19)*S], fill=BLUE,
           width=int(3*S))
    d.ellipse([(kx-7)*S, (ry+12)*S, (kx+7)*S, (ry+26)*S], fill=WHITE,
              outline=BLUE, width=int(1.5*S))
    ry += 44
    def swrow(y, label, on):
        text(d, (X+24, y+16), label, 13, INK, "lm")
        rr(d, (RX-62, y+5, RX-16, y+27), 11,
           fill=BLUE if on else (201,216,236))
        cx = RX-27 if on else RX-51
        d.ellipse([(cx-9)*S, (y+7)*S, (cx+9)*S, (y+25)*S], fill=WHITE)
    swrow(ry, "键面描边", True)
    swrow(ry+36, "键面底影", True)
    ry += 78
    bw = (RX-X-24-8)/2
    rr(d, (X+20, ry, X+20+bw, ry+40), 16, fill=BLUE)
    text(d, (X+20+bw/2, ry+20), "保存主题", 13.5, WHITE, "mm")
    rr(d, (X+28+bw, ry, X+28+bw*2, ry+40), 16, fill=WHITE,
       outline=(220,233,247), width=0.75)
    text(d, (X+28+bw+bw/2, ry+20), "恢复默认", 13.5, INK, "mm")
    gy = H-13
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-theme-settings.png")
    print("preview-theme-settings.png", img.size)

def theme_presets():
    # 主题选择:预设滑动选择 + 小键盘预览(纯白极简选中)
    H = 500; STATUS = 38; RAIL = 76
    X = RAIL + 24; RX = W - 14
    HEAD = STATUS + 14; CONTENT = HEAD + 58
    img = Image.new("RGB", (W*S, H*S), (240,244,250)); d = ImageDraw.Draw(img)
    text(d, (20, STATUS/2), "16:33", 12, INK, "lm")
    d.ellipse([(W/2-11)*S, 7*S, (W/2+11)*S, 29*S], fill=(20,24,30))
    d.ellipse([(W/2-4)*S, 14*S, (W/2+4)*S, 22*S], fill=(52,72,96))
    text(d, (20, HEAD), "雪Touch", 20, INK, "la")
    text(d, (RX, HEAD+6), "v0.0.61", 12.5, MUTED, "ra")
    text(d, (20, HEAD+30), "预设四套 + 自定义槽,滑动选择", 12.5, MUTED, "la")
    rr(d, (14, CONTENT, 14+RAIL, CONTENT+9*46+12), 20, fill=WHITE,
       outline=(220,233,247), width=0.75)
    for i, c in enumerate(["启用","键盘","输入","词典","语音","纠错","同步","数据","关于"]):
        by = CONTENT + 6 + i*46
        text(d, (14+RAIL/2, by+22), c, 13.5, DEEP if i == 1 else MUTED, "mm")
        if i == 1: sel_line(d, 14+RAIL/2, by+34, len(c)*13)
    gy = CONTENT; gh = 330
    rr(d, (X, gy, RX, gy+gh), 20, fill=WHITE, outline=(220,233,247), width=0.75)
    text(d, (X+20, gy+26), "键盘外观", 13.5, INK, "lm")
    text(d, (RX-22, gy+26), "收起", 13, MUTED, "rm")
    text(d, (X+20, gy+58), "主题", 13, INK, "lm")
    mini_keyboard(d, X+16, gy+72, RX-X-32, 86,
                  (43,125,224), (255,255,255), (255,255,255), (20,24,29), 10)
    swipe_pick(d, ["蓝白","深色","纯白极简","秋日暖色","自定义"], 2,
               X+8, RX-8, gy+184, 66, 70)
    text(d, (X+20, gy+210), "小键盘预览随选中即时变;保存后回键盘立即生效。",
         11, MUTED, "lm")
    text(d, (X+20, gy+244), "蓝白(默认)  深色  纯白极简  秋日暖色  自定义",
         12, INK, "lm")
    text(d, (X+20, gy+268), "自定义可调主色/背景/键面/文字色、键圆角、描边和底影。",
         11.5, MUTED, "lm")
    gy = H-13
    rr(d, (W*0.38, gy, W*0.62, gy+4), 2, fill=(140,155,175))
    img.save(f"{OUT}/preview-theme-presets.png")
    print("preview-theme-presets.png", img.size)


def dark_keyboard():
    apply_palette(DARK_PALETTE)
    try:
        keyboard(0, "preview-keyboard-dark.png", mode="cand")
    finally:
        apply_palette(LIGHT_PALETTE)


if __name__ == "__main__":
    menu_states(); grid_icons()
    keyboard(0)
    keyboard(0, "preview-keyboard-idle.png", mode="idle")
    cand_expand()
    symbols(); symbols(raised=True)
    keyboard(0, "preview-recording.png", mode="record")
    keyboard(0, "preview-voice-result.png", mode="voice")
    keyboard(0, "preview-voice-short.png", mode="voice_short")
    keyboard(0, "preview-voice-error.png", mode="voice_error")
    edit(); clipboard(); clipboard(cloud=True); clipboard(search=True); emoji(); translate(); translate_popup()
    function(); function(clipboard=True); settings()
    emoji_search(); emoji_kaomoji()
    raised_emoji()
    handle_preview(); cursor_swipe(); selected_s2(); landscape()
    theme_settings(); theme_presets(); dark_keyboard()
