#!/usr/bin/env python3
"""LCCC-base 对话语料 -> 二元搭配表 assets/bigram.txt。

语料:thu-coai/lccc(MIT)LCCC-base train,已 jieba 分词(空格分隔)。
只统计相邻词对,两词都必须在拼音词表(assets/pinyin.txt 候选)里,
运行时 prev/next 都是候选词,表外词查不到也不占体积。

加成 = scale * PMI(prev,next),PMI=log P(next|prev)/P(next),
即在词频分(约 log 一元概率)之上补条件概率的增量;
量化成 0..40 的整数(实际加成 = 值/10),每 prev 只留 topK。
用法:python3 tools/gen_bigram.py [scale] [topK] [minCount]
"""
import gzip
import json
import math
import os
import sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCALE = float(sys.argv[1]) if len(sys.argv) > 1 else 0.8
TOPK = int(sys.argv[2]) if len(sys.argv) > 2 else 40
MIN_COUNT = int(sys.argv[3]) if len(sys.argv) > 3 else 20
MAX_Q = 40  # 加成上限 4.0

vocab = set()
with open(os.path.join(ROOT, "assets/pinyin.txt"), encoding="utf-8") as f:
    for line in f:
        tab = line.find("\t")
        if tab <= 0:
            continue
        for part in line[tab + 1:].split():
            vocab.add(part.rsplit(":", 1)[0])
print(f"vocab {len(vocab)}")

# 计数缓存:调 scale/topK 不用重扫 353MB 语料(约 4 分钟)
cache = os.path.join(ROOT, ".cache/lccc/pairs.tsv.gz")
if os.path.exists(cache):
    uni = Counter()
    bi = defaultdict(Counter)
    total = 0
    with gzip.open(cache, "rt", encoding="utf-8") as f:
        total = int(f.readline())
        for line in f:
            prev, nxt, c, up, un = line.rstrip("\n").split("\t")
            bi[prev][nxt] = int(c)
            uni[prev] = int(up)
            uni[nxt] = int(un)
    print(f"cache tokens {total} prev {len(bi)}")
else:
    # 整数 id 计数:130M token,字符串 Counter 太慢
    wid = {w: i for i, w in enumerate(sorted(vocab))}
    words = sorted(vocab)
    uni_arr = [0] * len(words)
    bi_arr = {}
    total = 0
    src = os.path.join(ROOT, ".cache/lccc/lccc_base_train.jsonl.gz")
    with gzip.open(src, "rt", encoding="utf-8") as f:
        for line in f:
            try:
                dialog = json.loads(line)
            except json.JSONDecodeError:
                continue
            for utt in dialog:
                prev = -1
                for tok in utt.split():
                    i = wid.get(tok, -1)
                    if i >= 0:
                        uni_arr[i] += 1
                        total += 1
                        if prev >= 0:
                            k = (prev << 20) | i
                            bi_arr[k] = bi_arr.get(k, 0) + 1
                        prev = i
                    else:
                        prev = -1  # 标点/表外词断开,不跨它搭
    uni = Counter({words[i]: c for i, c in enumerate(uni_arr) if c})
    bi = defaultdict(Counter)
    for k, c in bi_arr.items():
        if c >= 5:
            bi[words[k >> 20]][words[k & 0xFFFFF]] = c
    print(f"tokens {total} uni {len(uni)} prev {len(bi)}")
    with gzip.open(cache, "wt", encoding="utf-8") as f:
        f.write(f"{total}\n")
        for prev, nxts in bi.items():
            for nxt, c in nxts.items():
                if c >= 5:
                    f.write(f"{prev}\t{nxt}\t{c}\t{uni[prev]}\t{uni[nxt]}\n")

lines = []
kept = 0
for prev, nxts in bi.items():
    scored = []
    for nxt, c in nxts.items():
        if c < MIN_COUNT:
            continue
        pmi = math.log((c / uni[prev]) / (uni[nxt] / total))
        q = int(round(SCALE * pmi * 10))
        if q >= 2:  # 加成 <0.2 不值得占体积
            # 按共现次数选留:PMI 排序会留一堆稀有搭配,
            # 常用转移(我->想/去)反而被挤出表
            scored.append((c, min(q, MAX_Q), nxt))
    if not scored:
        continue
    scored.sort(reverse=True)
    scored = scored[:TOPK]
    kept += len(scored)
    lines.append(prev + "\t" + " ".join(f"{n}:{q}" for _, q, n in scored))
lines.sort()
out = os.path.join(ROOT, "assets/bigram.txt")
with open(out, "w", encoding="utf-8") as f:
    f.write("\n".join(lines) + "\n")
print(f"prev kept {len(lines)} pairs {kept} size {os.path.getsize(out)}")
