#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""短语音错误分层对照实验(桌面,可选运行;不联网,不写日志正文)。

用途:拿同一批 16k 单声道 wav 短句,分别跑
  raw  = 当前短句整段路径(原始 wav 不补静音,对应 0.0.78 行为)
  pad  = 0.0.79 短音频补静音(头 300ms/尾至少 500ms/总长>=2s)
  hot  = 增强档热词开关对照
按语音时长分桶统计 CER/句错率,定位错误出在:
  - 录音起止/VAD/填充(比较 raw vs pad)
  - 模型/解码/热词(比较 pad_nohw vs pad_hw;以及两档)
  - 后处理层由 tools/VoiceShortSelfTest 用代码路径/纯逻辑自测单独钉死
注意:需要安装 sherpa_onnx 与对应模型文件;没有真机 wav 时不要伪造结果。

参考文件 TSV:  <wav文件名>\t<参考文本>  (UTF-8, 每行一句)
示例:
  python tools/voice_short_ab.py --wav-dir samples/short --ref ref.tsv \
      --tier paraformer --model assets/models/paraformer \
      --tokens assets/models/tokens.txt
  python tools/voice_short_ab.py --wav-dir samples/short --ref ref.tsv \
      --tier funasr --funasr-dir assets/models/funasr-nano \
      --hotwords "雪青,剪贴板"
"""
import argparse
import os
import sys
import wave
from collections import defaultdict

SR = 16000
SHORT_MAX = 2 * SR
HEAD_PAD = int(0.3 * SR)
TAIL_PAD = int(0.5 * SR)
MIN_PADDED = 2 * SR


def pad_for_short(samples):
    """与 Android VoiceShortAudio.padForShort 完全一致。"""
    import numpy as np
    if samples is None or len(samples) == 0 or len(samples) >= SHORT_MAX:
        return samples
    tail = max(TAIL_PAD, MIN_PADDED - HEAD_PAD - len(samples))
    out = np.zeros(HEAD_PAD + len(samples) + tail, dtype=np.float32)
    out[HEAD_PAD:HEAD_PAD + len(samples)] = samples
    return out


def read_wav(path):
    import numpy as np
    with wave.open(path, "rb") as f:
        assert f.getnchannels() == 1, f"{path}: 需要单声道"
        assert f.getsampwidth() == 2, f"{path}: 需要16bit PCM"
        rate = f.getframerate()
        raw = f.readframes(f.getnframes())
    x = np.frombuffer(raw, dtype=np.int16).astype(np.float32) / 32768.0
    if rate != SR:
        # 简单线性重采样到 16k,只用于桌面实验;真机录音本来就是 16k
        n = int(round(len(x) * SR / rate))
        idx = np.linspace(0, len(x) - 1, n)
        x = np.interp(idx, np.arange(len(x)), x).astype(np.float32)
    return x


def cer(ref, hyp):
    ref = "".join(ch for ch in ref if not ch.isspace())
    hyp = "".join(ch for ch in hyp if not ch.isspace())
    if not ref:
        return 0.0 if not hyp else 1.0
    dp = list(range(len(hyp) + 1))
    for i, rc in enumerate(ref, 1):
        prev, dp[0] = dp[0], i
        for j, hc in enumerate(hyp, 1):
            cur = dp[j]
            dp[j] = min(dp[j] + 1, dp[j - 1] + 1,
                        prev + (0 if rc == hc else 1))
            prev = cur
    return dp[-1] / len(ref)


def make_recognizer(args, tier):
    import sherpa_onnx
    if tier == "paraformer":
        return sherpa_onnx.OfflineRecognizer.from_paraformer(
            paraformer=args.paraformer,
            tokens=args.tokens,
            num_threads=args.num_threads,
            sample_rate=16000,
            feature_dim=80,
            decoding_method="greedy_search",
            debug=False)
    # funasr nano:字段与 Android VoiceEngine 对齐;
    # 若当前 Python 包没有 from_funasr_nano,请升级 sherpa_onnx 后重跑
    fn = getattr(sherpa_onnx.OfflineRecognizer, "from_funasr_nano", None)
    if fn is None:
        raise RuntimeError("当前 sherpa_onnx 没有 from_funasr_nano,请升级后再跑增强档实验")
    d = args.funasr_dir
    return fn(
        encoder_adaptor=os.path.join(d, "encoder_adaptor.int8.onnx"),
        llm=os.path.join(d, "llm.int8.onnx"),
        embedding=os.path.join(d, "embedding.int8.onnx"),
        tokenizer=os.path.join(d, "tokenizer"),
        num_threads=args.num_threads,
        sample_rate=16000,
        feature_dim=80,
        debug=False)


def decode(recognizer, samples, tier, hotwords):
    s = recognizer.create_stream()
    if tier == "funasr":
        # 与 Android OfflineStream.setOption("hotwords", ...) 对齐
        if hotwords and hasattr(s, "set_option"):
            s.set_option("hotwords", hotwords)
    s.accept_waveform(SR, samples)
    recognizer.decode_stream(s)
    return (s.result.text or "").strip()


def bucket(sec):
    if sec < 1.0:
        return "<1s"
    if sec < 2.0:
        return "1-2s"
    if sec < 3.0:
        return "2-3s"
    if sec < 8.0:
        return "3-8s"
    return ">=8s"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--wav-dir", required=True)
    ap.add_argument("--ref", required=True, help="TSV: wav文件名<TAB>参考文本")
    ap.add_argument("--tier", choices=["paraformer", "funasr"], default="paraformer")
    ap.add_argument("--paraformer", default="")
    ap.add_argument("--tokens", default="")
    ap.add_argument("--funasr-dir", default="")
    ap.add_argument("--hotwords", default="", help="逗号分隔热词;空=关")
    ap.add_argument("--num-threads", type=int, default=4)
    args = ap.parse_args()

    try:
        import numpy  # noqa: F401
        import sherpa_onnx  # noqa: F401
    except Exception as e:
        print("缺依赖(不伪造结果):", e, file=sys.stderr)
        print("请先 pip install sherpa-onnx numpy 并准备模型/wav 样本", file=sys.stderr)
        sys.exit(2)

    refs = {}
    with open(args.ref, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line.strip() or "\t" not in line:
                continue
            name, ref = line.split("\t", 1)
            refs[name.strip()] = ref.strip()

    files = sorted(n for n in os.listdir(args.wav_dir) if n.lower().endswith(".wav"))
    if not files:
        print("wav-dir 里没有 .wav", file=sys.stderr)
        sys.exit(2)

    rec = make_recognizer(args, args.tier)
    variants = ["raw_nohw", "pad_nohw"]
    if args.tier == "funasr":
        variants += ["raw_hw", "pad_hw"]
    stats = defaultdict(lambda: {"n": 0, "cer": 0.0, "sent_err": 0})

    for name in files:
        path = os.path.join(args.wav_dir, name)
        raw = read_wav(path)
        sec = len(raw) / SR
        padded = pad_for_short(raw)
        ref = refs.get(name, "")
        for v in variants:
            x = raw if v.startswith("raw_") else padded
            hw = args.hotwords if v.endswith("_hw") else ""
            hyp = decode(rec, x, args.tier, hw)
            c = cer(ref, hyp) if ref else float("nan")
            se = 1 if (ref and hyp != ref) else 0
            for key in [v, f"{v}|{bucket(sec)}"]:
                st = stats[key]
                st["n"] += 1
                st["cer"] += 0 if c != c else c
                st["sent_err"] += se
            print(f"{name}\t{sec:.2f}s\t{v}\tref={ref}\thyp={hyp}")

    print("\n== 汇总(按语音时长分桶) ==")
    for key in sorted(stats):
        st = stats[key]
        if "|" not in key:
            continue
        print(f"{key:24s} n={st['n']:3d} "
              f"CER={st['cer']/max(1,st['n']):.3f} "
              f"句错率={st['sent_err']/max(1,st['n']):.3f}")


if __name__ == "__main__":
    main()
