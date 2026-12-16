#!/usr/bin/env python3
"""从 Unicode emoji-test.txt + CLDR 中文标注生成 EmojiCldrData.java。

借数据不借 UI:分类按 Unicode 官方分组映射到面板分类,
搜索关键词用 CLDR zh annotations(default+tts)。
排除:肤色变体(只留基础形,面板不刷屏)、😂😅(用户不喜欢,不收)。
数据源:
- https://unicode.org/Public/emoji/latest/emoji-test.txt (Unicode 许可)
- https://raw.githubusercontent.com/unicode-org/cldr-json/main/
  cldr-json/cldr-annotations-full/annotations/zh/annotations.json (CLDR 许可)
缓存到 .cache/,已存在不重下。产物 checked in,构建不依赖网络。
"""
import json
import os
import re
import urllib.request

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
CACHE = os.path.join(ROOT, ".cache")
OUT = os.path.join(ROOT, "src/com/wulaxy/xueqingime/EmojiCldrData.java")

# Unicode 分组 -> 面板分类下标(笑脸/手势/动物/食物/活动/物品/符号/旗帜)
GROUP_TO_CAT = {
    "Smileys & Emotion": 0,
    "People & Body": 1,
    "Animals & Nature": 2,
    "Food & Drink": 3,
    "Activities": 4,
    "Travel & Places": 5,
    "Objects": 5,
    "Symbols": 6,
    "Flags": 7,
}
EXCLUDE = {"😂", "😅"}
SKIN = set(range(0x1F3FB, 0x1F400))


def fetch(name, url):
    path = os.path.join(CACHE, name)
    if not os.path.exists(path):
        os.makedirs(CACHE, exist_ok=True)
        urllib.request.urlretrieve(url, path)
    return path


def java_str(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def chunked(name, items, per=40):
    """生成 String[] 常量,每行 per 个,避免单字面量过长。"""
    lines = [f"    public static final String[] {name} = {{"]
    for i in range(0, len(items), per):
        lines.append("            " + " ".join(
            java_str(x) + "," for x in items[i:i + per]))
    lines.append("    };")
    return lines


def main():
    test_path = fetch("emoji-test.txt",
                      "https://unicode.org/Public/emoji/latest/emoji-test.txt")
    ann_path = fetch(
        "cldr-annotations-zh.json",
        "https://raw.githubusercontent.com/unicode-org/cldr-json/main/"
        "cldr-json/cldr-annotations-full/annotations/zh/annotations.json")
    ann = json.load(open(ann_path, encoding="utf-8"))[
        "annotations"]["annotations"]

    cats = [[] for _ in range(8)]
    seen = set()
    group = None
    version = ""
    for line in open(test_path, encoding="utf-8"):
        if line.startswith("# Version:"):
            version = line.split(":", 1)[1].strip()
        if line.startswith("# group:"):
            group = line.split(":", 1)[1].strip()
            continue
        m = re.match(r"^([0-9A-F ]+); fully-qualified\s+# (\S+)", line)
        if not m or group not in GROUP_TO_CAT:
            continue
        cps = [int(x, 16) for x in m.group(1).split()]
        if any(c in SKIN for c in cps):
            continue
        emoji = "".join(chr(c) for c in cps)
        if emoji in EXCLUDE or emoji in seen:
            continue
        seen.add(emoji)
        cats[GROUP_TO_CAT[group]].append(emoji)

    # 搜索行:关键词…=emoji,CLDR 中文标注;无标注的跳过(类目词兜底)
    rows = []
    for cat in cats:
        for emoji in cat:
            entry = ann.get(emoji) or ann.get(emoji.replace("️", ""))
            if not entry:
                continue
            keys = []
            for k in entry.get("tts", []) + entry.get("default", []):
                k = k.strip()
                if k and k not in keys and "=" not in k and " " not in k:
                    keys.append(k)
            if keys:
                rows.append(" ".join(keys) + "=" + emoji)

    total = sum(len(c) for c in cats)
    out = [
        "package com.wulaxy.xueqingime;",
        "",
        "/**",
        f" * 生成文件,勿手改:tools/gen_emoji_cldr.py 从 Unicode emoji-test"
        f"(v{version})",
        " * + CLDR 中文标注生成。分类=Unicode 官方分组,关键词=CLDR zh。",
        " * 排除肤色变体与 😂😅。数据许可:Unicode/CLDR 许可,见 README。",
        " */",
        "public final class EmojiCldrData {",
        "    private EmojiCldrData() {}",
        "",
    ]
    names = ["FACES", "PEOPLE", "ANIMALS", "FOOD",
             "ACTIVITY", "OBJECTS", "SYMBOLS", "FLAGS"]
    for name, cat in zip(names, cats):
        out += chunked(name, cat)
        out.append("")
    out += [
        "    /** 面板分类(笑脸..旗帜)全部 emoji,原始顺序。 */",
        "    public static final String[][] CATEGORIES = {",
        "            FACES, PEOPLE, ANIMALS, FOOD,",
        "            ACTIVITY, OBJECTS, SYMBOLS, FLAGS};",
        "",
    ]
    out += chunked("SEARCH_ROWS", rows, per=6)
    out += ["}", ""]
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    print(f"emoji {total} 个,分类 {[len(c) for c in cats]},"
          f"搜索行 {len(rows)},Unicode v{version}")


if __name__ == "__main__":
    main()
