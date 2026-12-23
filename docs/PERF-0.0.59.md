# 0.0.59 性能与体验优化记录

日期: 2026-12-23
范围: 只做性能与体验优化。不改功能、不删字、不改布局顺序、不改候选结果与排序。
版本: 仍是 0.0.59(未升版本、未打包发版)。

改动文件:

- `src/com/wulaxy/xueqingime/PinyinEngine.java`
- `src/com/wulaxy/xueqingime/ImeService.java`
- `src/com/wulaxy/xueqingime/EmojiData.java`
- `src/com/wulaxy/xueqingime/SyncManager.java`

---

## 1. 先量再改:瓶颈在哪

在桌面上用临时压测程序(加载 `assets/pinyin.txt` / `bigram.txt` / `trigram.txt` /
`dict-cats.txt`,带入一份学习表:26 个词的正向/负反馈/搭配记录,模糊音开)测改前基线:

| 场景 | 改前 |
| --- | --- |
| `candidates("jintiantianqihenhao")` 长串 | 6.45 ms/次 |
| `candidates("xianzai")` | 1.68 ms/次 |
| `candidates("h")` 单字母全前缀扫 | 1.01 ms/次 |
| `candidatesRow2("nh")` | 0.20 ms/次 |
| `predictNext(...)` | 0.24 ms/次 |
| `segmentList(长串)` 单次整句 DP | 0.88 ms/次 |
| 长串关模糊 / 开模糊 | 0.85 / 6.34 ms/次 |

结论: 19 字母长串里 **模糊音变体要跑最多 8 次整句 DP**(0.88 ms × 8),占 5.5 ms;
第二块是每键上千次的字符串拼接查表(学习表、搭配表、主题组);界面侧是每键
`removeAllViews` + 新建二三十个 `TextView`。改的就是这几处,全部保持输出不变。

---

## 2. 引擎侧(PinyinEngine.java)

### 2.1 搭配表从「拼串 contains / 整表遍历」改索引查表

- 原来: `BIGRAM` 是 `"前词|后词"` 字符串集合。`bigramBoost()` 对每个候选、
  每个后缀长度(4→1)都要 `BIGRAM.contains(p + "|" + next)`;`predictNext()`
  直接**遍历整份 BIGRAM** 再用 `indexOf('|')` + `substring` 比对。
- 现在: 静态块里顺带建 `BIGRAM_NEXT`(前词 → 后继集合),两处都只查一次表。
- 等价性: 集合内容与判定规则不变,`scored.merge(..., Math::max)` 与遍历顺序无关。

### 2.2 会话主题加成改位掩码

- 原来: `topicBoost(prev, next)` 每候选对 5 个主题组 × 每组十来个词做
  `contains`,每键上万次字符串比较。
- 现在: `topicMask(词)` 算出「出现在哪些组」的位掩码并记忆化(上限 8192 条,
  超量清空),两个掩码求与非零即同组命中。保留 `prev.endsWith(next)` 早退。
- 等价性: 「同组内 prev 命中且 next 命中」与原逐组判断一一对应。

### 2.3 学习表分层索引

- 原来: `learned` 的键是 `"py\t词"` / `"!py\t词"` / `"@前词\t词"`,每个候选
  每次拼 2~6 个字符串;联想预测还要遍历整表做 `startsWith`。
- 现在: 新增 `learnedExact`(py→词→次数)、`learnedNeg`(py→词→负反馈)、
  `learnedCtx`(前词→词→搭配次数)。`rebuildLearnedIndex()` 一次遍历重建;
  `learn()` 用 `indexLearned()` 增量同步(含跨打法 `ik` 分支、计数归零删除);
  `learnNegative()` / `decayLearnedIfNeeded()` 走整表重建。
- `learnBoost()` 与 `predictNext()` 改为两级查表;键本身以 `@`/`!` 开头时
  回退原字符串查表,保证与旧口径完全一致。

### 2.4 词典分类预算位

- 原来: `dictBoost()` / `dictAllowed()` 每个候选都遍历分类配置并反复
  `DictCats.indexOf(e.id)`。
- 现在: `setDictConfig()`(以及字段初始化块,保证不调设置时默认配置也生效)
  预先算好 `dictRankBits` / `dictRankBoost` / `dictEnabledMask`,
  运行时只做位与。`dictAllowed` 直接 `(mask & dictEnabledMask) != 0`。

### 2.5 DP 内重复计算外提 + 记忆化

- `segmentList()`: `indexOf(piece)` 原来写在「每条路径 × 每个候选」的表达式里
  (每片段几十次二分查找),提到片段级一次 `pieceInDict`。
- `minSyllables()`: 加静态记忆化 `MIN_SYL`(上限 8192 条),模糊变体间大量
  重叠子串只算一次。
- `.*[aeiou].*` / `[a-z]+` 两处正则换成 `containsVowel()` / `isAsciiLower()` 字符扫描。

### 2.6 比较器不再每次 new

- `Comparator.comparingDouble((Cand c) -> c.score).reversed()` 在多处每次调用都
  新建 lambda 链,统一换成静态 `CAND_DESC`;DP 剪枝改用静态 `PATH_DESC`。
  `sort` 稳定性不变,同分并列顺序不变。

### 2.7 打开键盘不再白重建索引

- `setLearned(map)`: 内容和当前学习表一样、且本进程没学过词 → 直接返回,
  不再清表重建(每次聚焦输入框都会走到这里)。学过词则按旧口径整表重建。
- `setPhrases(list)`: 短语没改就跳过首字母索引重建。
- `learned()`: 返回只读视图,选词存盘不再整表复制(每次选词都调)。

### 实测(桌面 JVM,同 harness,多次运行代表值;单次波动约 ±15%)

| 场景 | 改前 | 改后 |
| --- | --- | --- |
| `candidates("jintiantianqihenhao")` | 6.45 ms | 3.33 ms |
| `candidates("xianzai")` | 1.68 ms | 0.95 ms |
| `candidates("wom")` | 0.37 ms | 0.17 ms |
| `candidates("h")` | 1.01 ms | 0.58 ms |
| `candidates("zuixhzy")` | 0.75 ms | 0.34 ms |
| `candidatesRow2("nh")` | 0.20 ms | 0.12 ms |
| `candidatesPrecise("xianzai")` | 0.11 ms | 0.08 ms |
| `predictNext(...)` | 0.24 ms | 0.05 ms |
| 展开页 `nh` | 0.34 ms | 0.22 ms |

---

## 3. 界面侧(ImeService.java)

1. **候选 TextView 回收池**: 候选行每键 `removeAllViews` + `new TextView`
   (二三十个,各带 LayoutParams、监听、Typeface、背景)。现在 `candidateView()`
   从 `candViewPool` 取,打 `CAND_VIEW_TAG` 标记;`clearCandidateRows()` 把标记过的
   收回池(上限 64),其它内容(短语/表情/翻译行)照旧丢弃。取用时每一项
   (文本/字号/颜色/字重/下划线标志/背景/对齐/padding/单行/监听)都重设。
2. **`dp()` 缓存密度**: 每帧每键被调几百次,不再每次 `getResources().getDisplayMetrics()`;
   `onCreate` 与键盘视图重建时刷新。
3. **选中字重复用**: `Typeface.create("sans-serif-medium", ...)` 改为静态
   `TF_MEDIUM` / `TF_NORMAL`。
4. **自绘不再每帧分配**: `KeyView` 的 `RectF`×2 / `Path` / `FontMetrics`、
   候选展开网格 `CandGridView` 的 `RectF` / `FontMetrics` 提为字段复用;
   展开网格的文字简繁转换由「每帧每格」改为 `setCandidates` 时算一次存 `labels`。
5. **上屏断句**: `text.matches(".*[，。！？；：、,.!?;:\n].*")` 每次上屏现编正则,
   改静态 `PUNCT_BREAK` + `matcher(text).find()`(与原 `.*[…].*` 语义相同)。
6. **震动/按键音**: `vibrate()` 每次 `getSystemService` 改缓存字段。
7. **剪贴板卡片时间**: 每次刷新 new 一个 `SimpleDateFormat`,提为字段 `clipTimeFmt`。
8. **图标重绘**: `IconView.setType/setColor` 值没变不再 `invalidate()`(每键都刷)。
9. **常用表情**: `EmojiData.COMMON.split(" ")` 每次空闲行刷新都切一遍,
   改为预切好的 `COMMON_LIST`。

## 4. 剪贴板(SyncManager.java)

- `captureCurrent()` 的文本分支原来把整份 `clip_json` 解析两次(一次判最新、
  一次给 merge)。现在复用第一次的结果合并,少解析一遍。仍留在主线程执行,
  不动读写时序(避免与删除/固定的读改写打架)。

---

## 5. 回退的一处尝试

曾把 `pressBg()`(带按下态的圆角底)做成按「填充色/按下色/圆角」共享缓存。
独立复核指出 `Drawable` 的 state 与 bounds 是实例属性:共享一份会出现
「按一个候选,别的候选也高亮」「高亮画成别的控件尺寸」。已整段回退为每
View 一份,只保留其余安全项。

---

## 6. 验证

- **候选结果不变**: 用改前(0.0.59 未改动)的编译产物与改后源码跑同一快照程序,
  39 个输入 × 4 类候选(智能 / 第二排 / 精准音 / 展开页) + 6 组上下文联想,
  带学习表(正向、负反馈、搭配),共 196 行输出**逐行完全一致**。
- **自测**: `tools/*Test` 26 个全部通过(含 PinyinSelfTest 的首选/学习置顶/
  衰减/负反馈/联想断言、PinyinCorpusTest 语料集、DictCatsSelfTest 的分类开关与首选、
  V12SelfTest 简繁、语音相关自测)。
- **构建**: `gradlew assembleDebug` 成功,产物 `build/outputs/apk/debug/snowTouch-debug.apk`。

### 跑自测的环境备注

仓库自带 `tools/run_selftests.sh` 需要 `../toolchain`(本机没有)。本机等价跑法:
JDK 17 + `platforms/android-36/android.jar` + OkHttp/Okio/Kotlin stdout
(`.cache/deps` 下),`javac -encoding UTF-8` 编译 `src` + `tools` 全部源码后逐个运行;
`PinyinSelfTest` 等带 assets 参数的自测照脚本里的映射传参。

---

## 7. 没做的、已知剩余瓶颈

本轮不碰(会改候选排序或改动面过大):

- **模糊音变体数量**: 长串仍是最多 8 个变体各跑一次整句 DP,是长串延迟大头;
  砍变体数会少出模糊整句候选。
- **每次选词后的空闲行重建**: 仍会重建约 30 个 TextView(短语 12 + 表情 20)。
- **`learnNegative()` 改选一次全量重建学习索引**(最多 8000 条,主线程)。
- **`Prefs.userWords()` 每次开键盘仍解析整张学习表字符串**(已省掉重建索引那一步)。
- **`refreshCompositionStatus()`** 每次组词变化新建 Spannable + 多次测量。
- **`Prefs.userWords()` 的解析结果没做内存缓存**(怕调用方原地修改,收益不值得冒这个险)。

## 8. 真机需要确认的点

仓库没有 androidTest,UI 侧只有编译与代码复核,没有真机截图/手势实测。
建议重点看:

- 组词时候选栏快速连打:候选文字/首选蓝字下划线是否正常,有没有残留上一个
  候选的样式(复用池路径)。
- 候选展开页滚动、符号页、长按连退格:自绘缓存是否正常。
- 打开键盘 / 打开剪贴板面板:刚复制的新条目是否正常出现在列表。
- 切换系统显示大小/字体缩放后回到键盘:间距是否正常(`dp()` 缓存刷新)。

---

## 9. 符号面板打开卡顿(ImeService.java)

### 根因

表情面板 0.0.22 起就是自绘网格,只画可见行;符号面板一直沿用
`ScrollView + LinearLayout` 全量重建:`showPanel` 每次打开都
`refreshSymbolPanel(false)`,先 `removeAllViews()`,再给每个符号建
一个 `FrameLayout` 包 `TextView`(带 `pressBg` 背景、点击/长按监听、
固定蓝点),8 列排成上百行全部挂进 ScrollView;同时每段还做一次
`Prefs.symbolStats` 解析、`SortOrder.sort`、`Punct.panelCategorySymbols`
全局去重拼表。打开一次就是两千多个 View 的创建+测量+布局,主线程卡一会儿。

### 改法

- 新增自绘 `SymbolGridView`(照 `EmojiGridView` 路子):固定 8 列、
  格高 40dp、段头 17dp、底部留白 58dp;只画滚动窗口内的行,按坐标
  命中触摸;自带拖动/惯性/长按,长按 450ms 固定,按下画整格圆角浅蓝,
  固定符号右上角画 5dp 蓝点。
- `refreshSymbolPanel` 改成只换数据列表(段名 + 六段 `List<String>`),
  不再建 View;`keepScroll` 时保留网格内部滚动位置(切排序/长按固定),
  否则回顶部(打开路径)。
- 六段基础符号按中/英各缓存一份(`symbolBaseCache`),避免每次打开
  重复做全局去重拼表;排序仍每次按当前档位在段内做,行为不变。
- 点分类定位改 `SymbolGridView.smoothToCat` 平滑滚动;滚动高亮跟随
  沿用「超过段头 10dp 即切换 + 分类选择框用户操作时不抢」的规则。

### 量化

- 改前每次打开新建 View(六个分类、中英两种模式符号数相同):
  1058 个符号 / 135 行 / 6 段头,
  `6 + 135×(1 行容器 + 8 格容器) + 1058 = 2279` 个 View(未计固定蓝点)。
- 改后每次打开新建 View:0(网格在键盘构建时只建 1 个 `View`,
  之后打开/切排序只换数据列表)。
- 符号数据快照:默认档 6 段×中英共 12 行,常用/时间/自定义档
  (带固定与次数/时间样本)6 段×中英×3 档共 36 行,改前改后逐行一致。
- 未在真机测打开耗时,只数了 View;帧时间待真机确认。

### 没做的

- 没有把每个符号的 contentDescription 搬进自绘网格(逐格无障碍朗读
  会退化,表情自绘网格原本也是如此);不改候选/字词句逻辑、不改排序
  规则、不改版本号。
- 没做真实设备上的打开耗时/帧率测量。

### 真机待确认

- 符号面板打开速度、上下滚动是否顺滑。
- 点分类是否平滑定位到对应段、滚动时分类高亮是否跟随且不与选择框打架。
- 长按固定/取消固定:震动、Toast、蓝点、切排序后仍保持位置。
- 点符号上屏是否留在面板可连发、不立即重排。
- 右下悬浮退格长按连删是否正常。
- 中英切换后符号列表是否按当前模式显示。
