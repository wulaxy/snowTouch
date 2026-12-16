#!/usr/bin/env python3
"""LCCC-base 对话语料 -> 字级三元 LM assets/trigram.txt。

豆包式重排的本地可行版:多路召回出的整句候选,用字级三元
语言模型再打一遍分。只统计汉字串(标点/英文断开),抽样扫
语料(默认每 8 行取 1 行,约 85 万段对话/2600 万字,够稳)。
每行:前两字<TAB>第三字:q ...,q = round(10 * 增益),
增益 = log P(c|ab) - log P(c|b),即知道前两字比只知道
前一字多给多少信息;量化 -20..40;增益接近 0 的常用三元也存(q=0),
不然运行时会把我喜欢这类正常串误判成表外拼凑。
每组前两字按共现次数留 top16,三元共现 <15 不存。
用法:python3 tools/gen_trigram.py [stride] [minCount] [topK]
"""
import gzip
import math
import os
import re
import sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STRIDE = int(sys.argv[1]) if len(sys.argv) > 1 else 8
MIN_COUNT = int(sys.argv[2]) if len(sys.argv) > 2 else 15
TOPK = int(sys.argv[3]) if len(sys.argv) > 3 else 16

pat = re.compile(r"[一-鿿]+")
uni = Counter()
bi = Counter()
tri = Counter()
lines = 0
chars = 0
src = os.path.join(ROOT, ".cache/lccc/lccc_base_train.jsonl.gz")
with gzip.open(src, "rt", encoding="utf-8", errors="ignore") as f:
    for i, line in enumerate(f):
        if i % STRIDE:
            continue
        lines += 1
        # 语料已 jieba 分词带空格,先去空格再取汉字串,
        # 不然三元只剩词内三字,跨词的我喜欢/喜欢这样全丢;
        # 标点保留作断句,不跨标点搭三元
        for run in pat.findall(line.replace(' ', '')):
            chars += len(run)
            uni.update(run)
            bi.update(zip(run, run[1:]))
            tri.update(zip(run, run[1:], run[2:]))
print(f"lines {lines} chars {chars} uni {len(uni)} bi {len(bi)} tri {len(tri)}")

by_ab = defaultdict(list)
for (a, b, c), n in tri.items():
    if n < MIN_COUNT:
        continue
    # P(c|ab) 与 P(c|b) 都带小量平滑,稀有三元不爆分
    p_c_ab = (n + 0.1) / (bi[(a, b)] + 0.1 * 200)
    p_c_b = (bi[(b, c)] + 0.1) / (uni[b] + 0.1 * 200)
    gain = math.log(p_c_ab / p_c_b)
    q = max(-20, min(40, int(round(gain * 10))))
    by_ab[a + b].append((n, c, q))

out_lines = []
kept = 0
for ab in sorted(by_ab):
    items = sorted(by_ab[ab], reverse=True)[:TOPK]
    kept += len(items)
    out_lines.append(ab + "\t" + " ".join(f"{c}:{q}" for _, c, q in items))
out = os.path.join(ROOT, "assets/trigram.txt")
with open(out, "w", encoding="utf-8") as f:
    f.write("\n".join(out_lines) + "\n")
print(f"ab kept {len(out_lines)} tri kept {kept} size {os.path.getsize(out)}")
