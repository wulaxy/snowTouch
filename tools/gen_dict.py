#!/usr/bin/env python3
"""生成拼音候选资产 assets/pinyin.txt + 单字全表 assets/chars.txt
来源: mozillazg/pinyin-data (MIT) 字->拼音; CC-CEDICT
(CC BY-SA 4.0) 词级读音校验; rime/rime-essay-simp
简化字八股文词频 (LGPL-3.0) 主排序 + fxsjy/jieba dict.txt (MIT)
词频校准兜底 + thunlp/THUOCL IT 领域词 (MIT) 只补词表缺口;
单字分级用国家《通用规范汉字表》(2013,教育部/国家语委,一级3500常用/
二级3000/三级1605,共8105字),顺序表 .cache/tongyong8105.txt。
格式: 每行 key<TAB>候选:分数 候选:分数 ... 分数=log10(词频)量级, 越大越靠前。
chars.txt(0.0.28 重做,0.0.30 分段): 每行
音节<TAB>一级字<TAB>二级字<TAB>三级字<TAB>表外GBK字,同级按字频
(多音字次读音加重扣分),含多音字每个读音;展开页按
一级->二级->词->三级->表外 分区排,词不抢单字首位。
扩展区(>U+FFFF)且不在8105表内、以及GBK编码不了的表外字直接过滤
(手机字体大概率豆腐块)。0.0.30 简体过滤繁体:OpenCC T2S 单字映射
里表外(不在8105)的繁体字(樂來類等)整批滤掉——繁体模式是
简体上屏时转繁,字表里留繁体字只会让简体模式选出繁体;
8105表内的乾釐等规范字保留。参照雾凇拼音(rime-ice,GPL-3.0,
只学方法不抄数据):8105字表默认启用、Unihan大字表默认不启用;
朙月拼音(LGPL-3.0)与libpinyin(GPL-3.0+)同理只参照分层,不抄数据。
展开页懒加载,顶栏排序不走它,生僻字不抢首选。
排序修正:
- 分数随资产一起存, 引擎能按分数做前缀补全/分词, 不再按字母序乱排。
- 单字按字频参与排序(不再一律压到所有词后面)。
- 多音字变体读音重罚, 避免 不足(buju) 这类变体读音挤占 布局 的首选。
- 词级读音校验:单字读音笛卡尔积会造出没有(meiwei, 有读 wei)、
  即使(jizhi, 使读 zhi)这类假读音,高频词靠罚分压不住,整句里
  抢极致美味的首选。CC-CEDICT 收了的词只生成它标的读音组合
  (专名读音首字母大写 Yi1/San1,须 lower 后再校验,否则一万多
  专名整批漏检退回笛卡尔积);没收的词先按已校验子词组合推导
  (真的假的=真的+假的,全覆盖时只生成推导读音),推导不全时
  笛卡尔积变体只作重罚兜底(-3.2/处,真读音仍可达但不抢首选)。
  留出验证(CEDICT 已收词假装没收):组合推导读音命中 97.2%、
  假读音 0.03/词,笛卡尔积命中 98.9% 但假读音 0.97/词。
  睡觉/银行/音乐这类真多音词读音在 CEDICT 里有,照常生成。
- ü 规范化:pinyin-data 的 ǚ/ǜ 去调后变 u,女/绿单字成 nu/lu,
  与 CEDICT 词级 nv/lv 不一致。带调 ü 先映射 v 再去调,canonical
  用 v,另生成 u 别名(-0.5)兼容 nu/lu 打法。
- 词频换开源数据(essay-simp 主 + jieba 兜底),删手调热词表:
  jieba 书面语料把打字/输入法/弹窗这类日常词压得太低,
  essay 是输入法场景词频,口语/科技词量级对得多。
"""
import math, os, re, unicodedata
from collections import defaultdict

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.join(BASE, ".cache")
OUT = os.path.join(BASE, "assets", "pinyin.txt")
CHARS_OUT = os.path.join(BASE, "assets", "chars.txt")

# 排序词频(开源数据,不再手调热词权重):
# - 主:rime-essay-simp 简化字八股文词频(LGPL-3.0,239959 条,
#   .cache/essay-simp/essay-zh-hans.txt,git clone rime/rime-essay-simp)
# - 兜底:jieba 词频(MIT,.cache/jieba-dict.txt),按两表共同词
#   中位差 +0.34 校准到 essay 量级,只给 essay 没收的词
# - 补词:THUOCL IT 领域词(MIT,.cache/thuocl)只补词表缺口,
#   DF 是领域文档频不可比,不参与排序,只给低保底分
# - 极小补充词表:两表都没收的现代界面/个人词,只保证能打出来,
#   保底分一档,不再逐词调权重(旧 HOT 手调表已删)
SUPPLEMENT = {}
# 日常口语/界面短语补充词表:essay/字幕/jieba 三表对这类短语
# (试一下/卡手/弹窗)词频系统性低估或没收,只给统一保底档,
# 不逐词调权重;排序仍由开源词频决定
for _w in ("弹窗 浮层 卡手 卡顿 扫码 闪退 坚果云 马上到 辛苦了 "
           "雪青 小宝 搜索框 工具栏 二维码 验证码 剪贴板 输入法 "
           "顶栏 底栏 状态栏 手势条 挖孔屏 全面屏 刷新率 难以置信 "
           "试一下 看一下 听一下 说一下 等一下 一下 一点 快一点 慢一点 "
           "爱你 想你 想吃 想睡 不客气 没关系 没问题 没电 没事 没空 "
           "不会 不能 不要 不行 不信 不着急 不知道 不清楚 干嘛 在哪 "
           "放假 睡觉 起床 吃饭 喝水 洗澡 上班 下班 回家 到家 到了 "
           "来了 去了 看了 说了 吃了 睡了 完了 好了 错了 忘记 记错 搞错 "
           "代码 音乐 游戏 视频 小说 电影 火锅 奶茶 快递 网络 电量 "
           "真好 好玩 好吃 好看 爽 累死 卡死 连不上 打不开 找不到 "
           "看不懂 听不清 想不起来 真的 假的 真的假的 不会吧 怎么可能 "
           "靠谱 有道理 说得对 就是这样 原来如此 难怪 果然 其实 反正 "
           "能不能 可不可以 是不是 有没有 要不要 会不会 行不行 好不好 "
           "怎么办 怎么弄 怎么回事 为什么呢 怎么样 什么事 什么时候 几点 "
           "便宜一点 太贵了 太好了 太累了 好好休息 别熬夜 早点睡 "
           "有空聊天 路上小心 慢慢来 别走 快回来 等等我 差不多了 "
           "马上就好 还没完 还没吃 滑动 顺手 流畅 跟手 掉帧 卡住 "
           "长按 双击 截图 录屏 刷新 加载 崩溃 发热 耗电 候选 热词 "
           "简拼 全拼 输入框 面板 展开 收起 图标 按钮 界面 布局 "
           "字体 字号 间距 高度 宽度 居中 对齐 预览 设置页 功能页 "
           "表情包 颜文字 翻译模式 语音输入 打字 语音 键盘 拼音 "
           "压缩 解压 文件夹 上传 下载 安装 更新 同步 识别 录音 "
           "宝贝 老婆 爱妻 真好 牛逼 厉害 漂亮 可爱 温柔 成熟 "
           "早上好 晚安 午安 早安 你好 谢谢 好的 是的 没有 应该 "
           "现在 今天 明天 昨天 怎么 什么 为什么 可以 知道 觉得 喜欢 "
           "手机 电脑 时间 时候 东西 事情 朋友 自己 大家 一起 "
           "真的 非常 已经 还是 或者 但是 因为 所以 如果 而且 只是 "
           "就是 这样 那样 问题 点击 停止 然后 发送 消息 聊天 照片 "
           "文件 打开 关闭 开始 结束 继续 取消 确认 保存 删除 复制 粘贴 "
           "好用 不好用 累了 饿了 困了 知道了 明白了 可以了 是不是 可不可以").split():
    SUPPLEMENT[_w] = 4.8

ESSAY = {}
_essay_path = os.path.join(CACHE, "essay-simp", "essay-zh-hans.txt")
if os.path.exists(_essay_path):
    with open(_essay_path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 2 and parts[1].isdigit():
                ESSAY[parts[0]] = int(parts[1])
else:
    print("警告: essay-simp 词频不存在,退回 jieba 词频"
          "(git clone https://github.com/rime/rime-essay-simp .cache/essay-simp)")

# 字幕口语词频:hermitdave/FrequencyWords zh_50k(OpenSubtitles,
# 内容 CC BY-SA 4.0,.cache/freqwords/content/2016/zh/zh_50k.txt),
# 只作口语校准与 essay 混合,不单独决定排序
SUBTITLE = {}
_sub_path = os.path.join(CACHE, "freqwords", "content", "2016", "zh",
                         "zh_50k.txt")
if os.path.exists(_sub_path):
    with open(_sub_path, encoding="utf-8") as f:
        for line in f:
            parts = line.split()
            if len(parts) == 2 and parts[1].isdigit():
                SUBTITLE[parts[0]] = int(parts[1])

THUOCL_IT = set()
_thuocl_path = os.path.join(CACHE, "thuocl", "data", "THUOCL_IT.txt")
if os.path.exists(_thuocl_path):
    with open(_thuocl_path, encoding="utf-8") as f:
        for line in f:
            w = line.split()[0] if line.split() else ""
            if 2 <= len(w) <= 5 and all("\u4e00" <= c <= "\u9fff" for c in w):
                THUOCL_IT.add(w)

def plain(py):
    # 带调 ü(ǖǘǚǜ)去调会丢掉 ü 变 u,与 CEDICT 的 v 不一致,先映射
    for _u in "ǖǘǚǜü":
        py = py.replace(_u, "v")
    for _u in "ǕǗǙǛÜ":
        py = py.replace(_u, "v")
    s = unicodedata.normalize("NFD", py)
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    return s.lower()

char_py = {}
with open(os.path.join(CACHE, "pinyin.txt"), encoding="utf-8") as f:
    for line in f:
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        m = re.match(r"U\+([0-9A-Fa-f]+):\s*([^#]+)#\s*(.)", line)
        if not m:
            continue
        ch = m.group(3)
        pys = []
        for p in m.group(2).split(","):
            p = plain(p.strip())
            if p and p not in pys and re.fullmatch(r"[a-z]+", p):
                pys.append(p)
        if pys:
            char_py[ch] = pys

# 通用规范汉字表分级:1=一级3500常用 2=二级3000 3=三级1605 4=表外
LEVEL = {}
with open(os.path.join(CACHE, "tongyong8105.txt"), encoding="utf-8") as f:
    table8105 = [ln.strip() for ln in f if ln.strip()]
assert len(table8105) == 8105, len(table8105)
for i, ch in enumerate(table8105):
    LEVEL[ch] = 1 if i < 3500 else (2 if i < 6500 else 3)

# 繁体过滤(0.0.30):OpenCC T2S 单字映射(繁->简)里的表外字是纯繁体字
# (樂來類這國等),简体字表/词典里滤掉;8105表内的乾釐麽等是规范字,
# 简体也在用,保留。楽是日式新字体异体,OpenCC 没收,单列。
TRAD_ONLY = {"楽"}
_opencc = os.path.join(BASE, "assets", "opencc.txt")
if os.path.exists(_opencc):
    _sec = None
    with open(_opencc, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if line == "#S2T":
                _sec = "s2t"
                continue
            if line == "#T2S":
                _sec = "t2s"
                continue
            if _sec != "t2s" or "\t" not in line:
                continue
            a, b = line.split("\t")[:2]
            if len(a) == 1 and len(b) == 1 and a != b \
                    and LEVEL.get(a, 4) == 4:
                TRAD_ONLY.add(a)
else:
    print("警告: assets/opencc.txt 不存在,繁体过滤跳过"
          "(build.sh 已把 OpenCC 生成排在词典前面)")

def keep_char(ch):
    """豆腐块+繁体过滤:8105表内全留;表外只留GBK能编码的BMP字
    (异体/人名常用字手机字体基本都有),扩展区表外字与纯繁体字滤掉。"""
    if ch in TRAD_ONLY:
        return False
    if ch in LEVEL:
        return True
    if ord(ch) > 0xFFFF:
        return False
    try:
        ch.encode("gbk")
        return True
    except UnicodeEncodeError:
        return False

jieba_freq = {}
char_freq = defaultdict(int)
with open(os.path.join(CACHE, "jieba-dict.txt"), encoding="utf-8") as f:
    for line in f:
        parts = line.split()
        if len(parts) < 2:
            continue
        w, freq = parts[0], int(parts[1])
        if len(w) == 1 and w in char_py:
            char_freq[w] = max(char_freq[w], freq)
        elif 2 <= len(w) <= 5:
            jieba_freq[w] = max(jieba_freq.get(w, 0), freq)
for ch, freq in ESSAY.items():
    if len(ch) == 1 and ch in char_py:
        char_freq[ch] = max(char_freq[ch], freq)

def score_of(word, freq=0):
    """开源词频分:essay(输入法场景)0.45 与字幕口语词频 0.55
    加权混合(聊天打字更接近字幕对话,原 0.62/0.38 时手机/睡觉
    这类口语词被时间/建立等书面词压住,扩充首字母语料验证后调),
    jieba 校准兜底(+0.34 中位差),补充词保底 4.8,封顶 5.9 防
    的/我 这类超高频单字在 DP 里压垮多字词。
    freq 是 jieba 词频(单字传字频)。"""
    parts = []
    if word in ESSAY:
        parts.append((0.45, math.log10(ESSAY[word] + 10)))
    if word in SUBTITLE:
        parts.append((0.55, math.log10(SUBTITLE[word] + 10)))
    if parts:
        s = sum(w * v for w, v in parts) / sum(w for w, _ in parts)
        # 两表都收说明是真常用词,给小额共识加成
        if len(parts) == 2:
            s += 0.25
    else:
        s = -1.0
    jf = freq or jieba_freq.get(word, 0)
    if jf > 0:
        s = max(s, math.log10(jf + 10) + (0.34 if ESSAY else 0) - 0.15)
    if word in SUPPLEMENT:
        s = max(s, SUPPLEMENT[word])
    return min(s, 5.9)

# 词表并集:essay + jieba + THUOCL IT 补缺 + 补充词,按开源词频分截断
vocab = set(jieba_freq) | set(SUPPLEMENT)
vocab |= {w for w in ESSAY if 2 <= len(w) <= 5}
thuocl_added = 0
for w in THUOCL_IT:
    if w not in vocab:
        vocab.add(w)
        thuocl_added += 1
words = []
for w in vocab:
    if not all(c in char_py and keep_char(c) for c in w):
        continue
    s = score_of(w)
    if s < 0:
        s = 3.0  # THUOCL 补缺词低保底,不参与排序竞争
    words.append((w, s))
words.sort(key=lambda x: (-x[1], x[0]))  # 同分按词序,截断结果可复现
words = words[:150000]
print(f"vocab={len(vocab)} thuocl_it_added={thuocl_added} kept={len(words)}")

cand = defaultdict(dict)
def add(key, score, text):
    old = cand[key].get(text)
    if old is None or score > old:
        cand[key][text] = score
    # ü 别名:canonical v(lvxing/nvren),u 打法(luxing/nuren)也出,
    # 扣 0.5 不抢 lu/nu 本音词
    if "v" in key:
        alias = re.sub(r"(?<=[nl])v", "u", key)
        if alias != key:
            old = cand[alias].get(text)
            if old is None or score - 0.5 > old:
                cand[alias][text] = score - 0.5

# CC-CEDICT 词级读音:.cache/cedict.txt,格式 繁 简 [pin1 yin1] /释义/
# 只取简体词的去调读音组合;音节数与字数对不上的(儿化/缩略)不校验
CEDICT = defaultdict(set)
_cedict_path = os.path.join(CACHE, "cedict.txt")
if os.path.exists(_cedict_path):
    with open(_cedict_path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            m = re.match(r"\S+ (\S+) \[([^\]]+)\]", line)
            if not m:
                continue
            w, py = m.group(1), m.group(2)
            # 专名读音首字母大写(Yi1 qian1/San1 xia2),不 lower
            # 会被 [a-z]+ 校验整批漏掉,退回笛卡尔积造假读音
            syls = [re.sub(r"[0-9']", "", s).replace("u:", "v").lower()
                    for s in py.split()]
            if len(syls) == len(w) and all(
                    re.fullmatch(r"[a-z]+", s) for s in syls):
                CEDICT[w].add(tuple(syls))
else:
    print("警告: CC-CEDICT 不存在,词级读音校验跳过"
          "(build.sh 会下载 .cache/cedict.txt)")
print(f"cedict words={len(CEDICT)}")

def derive(w):
    """CEDICT 没收的词按已校验子词组合推导读音:DP 切分,子词
    (len>=2)用 CEDICT 标的读音,单字用主读音;目标依次最大化
    已校验覆盖字数、最小化多音单字数、最小化段数。返回
    (读音 key 集合, 已校验覆盖字数)。真的假的=真的+假的 全覆盖;
    搜索框=搜索+框 部分覆盖。"""
    n = len(w)
    dp = [dict() for _ in range(n + 1)]
    dp[0][(0, 0, 0)] = {()}
    for i in range(n):
        for (ac, negamb, negpieces), tuples in list(dp[i].items()):
            pys = char_py.get(w[i], [])
            if pys:
                amb = 1 if len(pys) > 1 else 0
                ns = (ac, negamb - amb, negpieces - 1)
                s = dp[i + 1].setdefault(ns, set())
                for t in tuples:
                    s.add(t + (pys[0],))
            for j in range(i + 2, n + 1):
                piece = w[i:j]
                if piece in CEDICT:
                    ns = (ac + (j - i), negamb, negpieces - 1)
                    s = dp[j].setdefault(ns, set())
                    for t in tuples:
                        for syls in CEDICT[piece]:
                            s.add(t + syls)
        for k in range(i + 1, n + 1):
            if len(dp[k]) > 1:
                best = max(dp[k])
                dp[k] = {best: set(list(dp[k][best])[:16])}
    if not dp[n]:
        return set(), 0
    best = max(dp[n])
    return {"".join(t) for t in dp[n][best]}, best[0]

cedict_checked = 0
derived_full = derived_partial = 0
for w, base in words:
    attested = CEDICT.get(w)
    if attested:
        cedict_checked += 1
        for syls in attested:
            # 读音已校验为真,不扣变体罚分:词频就是词频。旧版
            # 睡觉(shuijiao)被扣 1.6 只剩 3.2,简拼索引里靠假
            # 读音 shuijue 的满分混着,校验后反而掉出 sj 列表
            add("".join(syls), base, w)
        continue
    keys, covered_chars = derive(w)
    for key in keys:
        add(key, base, w)
    if covered_chars >= len(w):
        derived_full += 1
        continue  # 全覆盖推导可信,不再生成笛卡尔积假读音
    derived_partial += 1
    # 推导不全:笛卡尔积变体只作兜底,重罚 -3.2/处(原 -1.6 时
    # 我的(wodi 3.72)压卧底、的是(deti)压得体)。真次读音词
    # 仍可达/进展开,但不抢同音真词首选
    combos = [("", 0)]
    for c in w:
        pys = char_py[c][:2]
        combos = [(pre + p, v + (0 if i == 0 else 1))
                  for pre, v in combos for i, p in enumerate(pys)][:8]
    for key, variants in combos:
        if variants and key not in keys:
            add(key, base - 3.2 * variants, w)
print(f"cedict checked={cedict_checked}/{len(words)} "
      f"derived_full={derived_full} derived_partial={derived_partial}")

for ch, pys in char_py.items():
    freq = char_freq.get(ch, 0)
    if freq <= 0 and ch not in SUPPLEMENT:
        continue
    if not keep_char(ch):
        continue
    base = score_of(ch, freq)
    for i, p in enumerate(pys[:3]):
        # 次读音扣分 2.0/位(0.0.30,原1.2):是(ti)/不(fou)这类
        # 高频字次读音不混进 t/f 首字母常用字,地(de)不抢得(de)
        add(p, base - 2.0 * i, ch)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
n = 0
with open(OUT, "w", encoding="utf-8") as f:
    for key in sorted(cand):
        items = sorted(cand[key].items(), key=lambda x: -x[1])[:40]
        f.write(key + "\t" + " ".join(f"{t}:{s:.2f}" for t, s in items) + "\n")
        n += 1
print(f"keys={n} size={os.path.getsize(OUT)/1048576:.2f}MB")

# 单字全表(0.0.28 分级,0.0.30 分段写出):通用规范汉字表
# 一级->二级->三级->表外GBK,同级内按字频(多音字次读音扣分
# 1.6/位,台/叹/它这类次读音常用字不混 yi 前排;热词抬分),
# 同级扩展区字垫后;豆腐块与纯繁体字已在 keep_char 过滤。
# 每行 音节<TAB>一级<TAB>二级<TAB>三级<TAB>表外,展开页按
# 一级->二级->词->三级->表外 分区。只给展开页,不进顶栏排序。
def char_sort_key(item):
    ch, s = item
    return (LEVEL.get(ch, 4), 1 if ord(ch) > 0xFFFF else 0, -s)

char_cand = defaultdict(dict)
dropped = 0
for ch, pys in char_py.items():
    if not keep_char(ch):
        dropped += 1
        continue
    base = score_of(ch, char_freq.get(ch, 0))
    for i, p in enumerate(pys):
        s = base - 1.6 * i
        old = char_cand[p].get(ch)
        if old is None or s > old:
            char_cand[p][ch] = s
        # ü 字展开页 lu/nu 下也露(绿/女),canonical 仍是 lv/nv
        if re.match(r"[nl]v", p):
            alias = p[0] + "u" + p[2:]
            old = char_cand[alias].get(ch)
            if old is None or s - 0.5 > old:
                char_cand[alias][ch] = s - 0.5
total_chars = 0
level_entries = defaultdict(int)
with open(CHARS_OUT, "w", encoding="utf-8") as f:
    for key in sorted(char_cand):
        items = sorted(char_cand[key].items(), key=char_sort_key)
        total_chars += len(items)
        sections = ["", "", "", ""]
        for t, _ in items:
            lv = LEVEL.get(t, 4)
            level_entries[lv] += 1
            sections[lv - 1] += t
        f.write(key + "\t" + "\t".join(sections) + "\n")
print(f"chars keys={len(char_cand)} entries={total_chars} "
      f"size={os.path.getsize(CHARS_OUT)/1024:.0f}KB dropped_chars={dropped} "
      f"trad_only={len(TRAD_ONLY)}")
print("level entries:", dict(sorted(level_entries.items())))
for k in ("le", "lai", "yi", "li", "wang", "da", "ben", "miao", "yan", "yao"):
    items = sorted(char_cand.get(k, {}).items(), key=char_sort_key)
    print(k, len(items), "".join(t for t, _ in items[:16]),
          "...", "".join(t for t, _ in items[-6:]))
for k in ("dazi", "yuyin", "dianji", "buju", "wo", "de", "ta", "shi",
          "xianzai", "shurufa", "wenti", "tingzhi", "ranhou", "jianpan",
          "meiyou", "yinggai", "nanyizhixin", "nihao", "xiexie"):
    items = sorted(cand.get(k, {}).items(), key=lambda x: -x[1])[:6]
    print(k, [t for t, _ in items])
