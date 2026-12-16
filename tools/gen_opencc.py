#!/usr/bin/env python3
"""从 OpenCC 官方词典生成 assets/opencc.txt(简繁转换资产)。

数据来源: https://github.com/BYVoid/OpenCC (Apache-2.0)
STCharacters/STPhrases 简->繁, TSCharacters/TSPhrases 繁->简。
格式: #S2T / #T2S 分节, 每行 key<TAB>value(多值取第一个)。
词组级条目含恒等映射(如「干杯->干杯」)也要保留, 防止单字误转。
"""
import os

ROOT = os.path.join(os.path.dirname(__file__), "..")
SRC = os.path.join(ROOT, ".cache", "opencc")
OUT = os.path.join(ROOT, "assets", "opencc.txt")


def load(name):
    d = {}
    with open(os.path.join(SRC, name), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            parts = line.split("\t")
            if len(parts) < 2:
                continue
            key, val = parts[0], parts[1].split(" ")[0]
            if key and val:
                d[key] = val
    return d


def section(chars, phrases):
    # 单字打底, 词组覆盖; 恒等单字丢弃, 恒等词组保留(防误转)
    d = {k: v for k, v in chars.items() if k != v}
    d.update(phrases)
    return d


def main():
    s2t = section(load("STCharacters.txt"), load("STPhrases.txt"))
    t2s = section(load("TSCharacters.txt"), load("TSPhrases.txt"))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("# OpenCC (Apache-2.0) https://github.com/BYVoid/OpenCC\n")
        f.write("#S2T\n")
        for k in sorted(s2t):
            f.write(f"{k}\t{s2t[k]}\n")
        f.write("#T2S\n")
        for k in sorted(t2s):
            f.write(f"{k}\t{t2s[k]}\n")
    print(f"S2T {len(s2t)} 条, T2S {len(t2s)} 条 -> {OUT} "
          f"({os.path.getsize(OUT) / 1024:.0f}KB)")


if __name__ == "__main__":
    main()
