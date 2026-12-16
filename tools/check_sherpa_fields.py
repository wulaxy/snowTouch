#!/usr/bin/env python3
"""对照 sherpa-onnx v2.0.4 官方 Kotlin API(.cache/kt204/*.kt)与自生成 Java 类字段。
JNI 按字段名+类型取字段, 缺一个就 native 崩溃(v1 语音闪退根因: cohereTranscribe)。
用法: 先把官方 kotlin-api 源码放到 .cache/kt204/, 再跑本脚本, 全 OK 才算过。
"""
import glob, os, re, sys

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
kt = {}
for path in glob.glob(os.path.join(BASE, ".cache/kt204/*.kt")):
    txt = open(path, encoding="utf-8").read()
    txt = re.sub(r"(var \w+: [\w<>]+) =\n\s+", r"\1 = ", txt)
    cur = None
    for line in txt.splitlines():
        m = re.match(r"data class (\w+)\(", line)
        if m:
            cur = m.group(1); kt[cur] = []; continue
        if cur:
            if line.startswith(")"):
                cur = None; continue
            mm = re.match(r"\s*(?:var|val) (\w+): ([\w<>]+)", line)
            if mm:
                kt[cur].append((mm.group(1), mm.group(2)))

java = {}
for path in glob.glob(os.path.join(BASE, "src/com/k2fsa/sherpa/onnx/*.java")):
    cls = os.path.basename(path)[:-5]
    fields = []
    for line in open(path, encoding="utf-8"):
        mm = re.match(r"\s*public (?:final )?([\w\[\]]+) (\w+)(?: = .+)?;", line)
        if mm:
            fields.append((mm.group(2), mm.group(1)))
    java[cls] = fields

typemap = {"String": "String", "Int": "int", "Float": "float",
           "Boolean": "boolean", "Long": "long", "Array<String>": "String[]",
           "FloatArray": "float[]", "IntArray": "int[]"}
bad = 0
for cls, fields in sorted(kt.items()):
    exp = [(n, typemap.get(t, t)) for n, t in fields]
    got = java.get(cls, [])
    if exp == got:
        print(cls, "OK", len(exp), "字段")
    else:
        bad += 1
        print(cls, "MISMATCH kt-only=", [x for x in exp if x not in got],
              "java-only=", [x for x in got if x not in exp])
print("SHERPA_FIELDS_OK" if bad == 0 else f"SHERPA_FIELDS_BAD {bad}")
sys.exit(1 if bad else 0)
