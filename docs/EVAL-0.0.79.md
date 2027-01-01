# 0.0.79 拼音评测 / 词典 / 联想 / 双拼记录

本轮不改版本号(仍 0.0.79 / versionCode 79),只做拼音质量补强与回归门槛。
所有数字均为本机桌面 JVM 实测;真机延迟与手感尚未验证。

## 评测集与口径

- 主评测:`tools/eval/pinyin_eval.tsv`(245 条,`initials` 60 / `mixed` 60 /
  `long` 60 / `tricky` 65),口径同 `docs/EVAL-0.0.73.md`。
- 扩展日常集:`tools/eval/pinyin_eval_daily.tsv`(515 行数据),由
  `tools/PinyinCorpusTest.java` 既有语料**原样导出**,未编造:
  `daily_full` 261、`abbrev` 34、`abbrev_sent` 126(原 `ABBREV_SENT` 34 +
  `ABBREV_SENT2` 92,保留原两套与少量重复)、`fuzzy` 60、`context` 30
  (4 列,含前文)。
- 扩展联想集:`tools/eval/pinyin_eval_assoc.tsv`(20 条),由
  `tools/PinyinSelfTest.java` 的 `predictCases` 原样导出。
- 口径:干净引擎(无学习/无上下文),`candidates(py, 40)` 量首选 / Top3 /
  前 40 整句召回;长句整句正确率取主评测期望≥8 字子集(130 条);
  `assoc` 用 `predictNext(context, 10)` 量首选 / 前三 / 前 10 召回。
  载入 `bigram.txt`、`trigram.txt`、`dict-cats.txt`,与真机加载一致。
- 与简报目标的差距如实说明:目前仍没有三套各 ≥200 条的完整固定集
  (联想只有 20 条,首字母整句 126 条,日常全拼 261 条),也没有真机延迟
  采样;本轮先把已有语料固化为可回归门槛,不编造 3×200。

## 主评测前后对比

基线为「原 `tools/gen_dict.py` + 当前开源源重新生成词典、旧引擎参数」,
最终为当前脚本 + 当前词典 + 当前引擎。每次改动都跑主评测、扩展集与全部自测。

| 类别 | 首选(前→后) | Top3(前→后) | 整句召回(前→后) |
| --- | --- | --- | --- |
| 首字母简拼连打长句 n=60 | 17 (28.3%) → **18 (30.0%)** | 22 (36.7%) → **24 (40.0%)** | 28 (46.7%) → **30 (50.0%)** |
| 混打 n=60 | 22 (36.7%) → **22 (36.7%)** | 25 (41.7%) → **25 (41.7%)** | 32 (53.3%) → **32 (53.3%)** |
| 常用长句全拼 n=60 | 33 (55.0%) → **35 (58.3%)** | 42 (70.0%) → **46 (76.7%)** | 54 (90.0%) → **54 (90.0%)** |
| 易错搭配 n=65 | 60 (92.3%) → **63 (96.9%)** | 64 (98.5%) → **64 (98.5%)** | 65 (100%) → **65 (100%)** |
| 合计 n=245 | 132 (53.9%) → **138 (56.3%)** | 153 (62.4%) → **159 (64.9%)** | 179 (73.1%) → **181 (73.9%)** |
| 长句整句正确率(期望≥8 字)n=130 | 54 (41.5%) → **57 (43.8%)** | 70 (53.8%) → **76 (58.5%)** | 90 (69.2%) → **92 (70.8%)** |

说明:基线为本机 `eval_base.txt`(原 `tools/gen_dict.py` 重新生成词典、旧引擎参数);
`docs/EVAL-0.0.73.md` 里的 0.0.73 历史数字使用当时旧资产,两者不混用。

## 扩展集结果(当前)

| 类别 | n | 首选 | Top3 | 前 40 召回 |
| --- | --- | --- | --- | --- |
| daily_full 日常全拼连打 | 261 | 257 (98.5%) | 260 (99.6%) | 261 (100%) |
| abbrev 简拼词 | 34 | 32 (94.1%) | 34 (100%) | 34 (100%) |
| abbrev_sent 首字母整句 | 126 | 100 (79.4%) | 113 (89.7%) | 117 (92.9%) |
| fuzzy 音近错字 | 60 | 53 (88.3%) | 58 (96.7%) | 60 (100%) |
| context 上下文搭配 | 30 | 30 (100%) | 30 (100%) | 30 (100%) |
| 全部打字合计 | 756 | 610 (80.7%) | 654 (86.5%) | 683 (90.3%) |
| assoc 光标联想(前 10 召回) | 20 | 6 (30.0%) | 19 (95.0%) | 20 (100%) |

## 回归底线(PinyinEvalTest 默认,可用 `-Deval.floor...` 覆盖)

- 主评测合计:首选 ≥55.0%、Top3 ≥63.5%、前 40 召回 ≥72.5%;
- 长句(期望≥8 字)首选 ≥42.0%;
- 分类首选:initials ≥28%、mixed ≥35%、long ≥55%、tricky ≥93%、
  daily_full ≥95%、abbrev ≥88%、abbrev_sent ≥72%、fuzzy ≥82%、
  context ≥90%;
- 光标联想 Top3 ≥95.0%。
- `PinyinEvalTest` 默认自动读三份评测集;`tools/run_selftests.sh` 已传入
  三份文件;`PinyinSelfTest` 仍要求联想前三 ≥19/20。

## 本轮改动

1. **词典生成(`tools/gen_dict.py`,重生成 `assets/pinyin.txt`)**:
   - CEDICT 多读音词按 pinyin-data 主读音降次要读法(每处 -1.0):
     `chongdian` 充电 3.32 > 重点 3.08;`pianyi` 便宜仍首选。
   - jieba 与 essay/字幕分歧过大(`js > s + 0.35`)只留 +0.12 校准,
     否则保留 jieba 兜底:`zhaoji` 着急 3.51 > 召集 3.42。
   - 只对 `THUOCL_chengyu` 成语应用保底分:`tanxiaofengsheng`
     谈笑风生 2.84 首选;不做全局 THUOCL floor(会伤 initials)。
   - 四字复合词两半 `score_of >= 3.8` 时 +0.8:`xingzhengquanli`
     行政权力 2.99 首选(配合 bigram/trigram 后稳定;裸词典曾让
     行政区案例分段领先)。
   - 试过把词表截断放宽到 195k/210k/230k,initials/mixed 明显掉点,
     未保留,仍为 185000。
   - 当前 `assets/pinyin.txt`(gitignored,工作树重新生成):keys=188554、
     entries=253499、约 5.95MB;原始备份 keys=152674、约 4.66MB。
     `CHENGYU_FLOOR` 让一批此前被分数门槛挡掉的成语进入词表,资产约
     +1.3MB;主评测与日常集无回归,`DictQualitySelfTest`/`DictCatsSelfTest`
     全过。
2. **引擎(`PinyinEngine.java`)**:
   - `DP_LM_SCALE` 1.5→1.2、`DP_BEAM` 24→32;
   - 主题组 5→12 组(输入法/模型/设备/餐饮/娱乐/工作/周末/天气/
     学习/居家/健康/钱);
   - `tailContext` 最多 8→12 字;
   - 内置搭配补充通用日常搭配(有点/好像/外面/周末/到底/真/挺/
     特别/非常/比较/一起/一下/一点 等),去掉重复长表;
   - 负反馈新增 `~拼音\t词`(退格改掉,封顶 10)与
     `^前文\t联想词`(联想展示未采纳,封顶 8);`predictNext` 减
     `0.35+0.25*log1p` 并在连续未采纳 ≥6 次时隐藏;`learn` /
     `learnContext` 抵消对应负反馈;索引/短语续写不把 `~`/`^` 当词;
   - 短语续写:设置短语以当前尾巴开头且剩余 1-3 字时给
     `3.4+0.25*min(2,rem)` 高置信续写。
3. **界面接线(`ImeService.java` / `Prefs.java` / `SettingsActivity.java`)**:
   - 新增纯逻辑 `PinyinFeedback` 状态机:选词/联想采纳后 8 秒内退格且
     光标前仍以该词结尾记退格改掉;展示联想记前 3 条,随后未采纳记
     `^`;繁体按实际已上屏文本校验、学习用简体原文;密码框/翻译/
     表情搜索/剪贴板搜索/录音/语音优化态全部清空且不记。
   - 设置「输入 → 打字」新增「双拼方案」循环项(全拼/小鹤双拼/
     自然码/微软双拼),默认全拼;随完全体备份导出/恢复。
   - 双拼:新增纯逻辑 `Shuangpin`(两键一音节、小鹤/自然码/微软
     标准键位、零声母规则、不完整末键保留、`rawConsumed` 边界);
     组词串存原始键,送引擎前转全拼,选词/剩余上屏按边界换算;
     微软 `ing` 在 `;`,选中微软时 A 行右侧半格显示 `;` 键。
     纯本地解析,不联网。
4. **评测与自测**:
   - `PinyinEvalTest` 支持多 TSV、4 列上下文、`assoc` 联想指标、
     分类/合计/长句/联想底线与 `--verbose`;
   - 新增 `PinyinFeedbackSelfTest`、`PinyinNegativeSelfTest`、
     `ShuangpinSelfTest`、`DictQualitySelfTest`;
   - 导出 `pinyin_eval_daily.tsv`、`pinyin_eval_assoc.tsv`;
     `run_selftests.sh` 参数同步。

## 自测与构建证据

- 桌面全部自测:`tools/*Test.java` 共 46 个,`pass=46 fail=0`
  (含 PinyinEvalTest、PinyinSelfTest、PinyinCorpusTest、
  PinyinFeedbackSelfTest、PinyinNegativeSelfTest、ShuangpinSelfTest、
  DictQualitySelfTest 及既有全部自测)。
- 构建:`./gradlew --offline assembleDebug` → `BUILD SUCCESSFUL`
  (43 tasks,JDK 24 + 本机 Gradle 缓存 + `local.properties` 的 SDK 路径)。
- 签名:`apksigner verify --verbose --print-certs` 通过:v2=true、v3=true、
  v1=false(与 minSdk 26 口径一致),证书 DN `CN=Android Debug, O=Android,
  C=US`,证书 SHA-256
  `8bb86e6e87c5d248571d21c4125ed33cf1ef6336b8f8e6ee786f5147bbddbb39`。
- 构建前为复现工程把原目录 `D:/A/snowTouch` 的 gitignored `assets/`、
  `libs/`、`debug.keystore`、`local.properties` 复制到工作树,均未进
  commit,原目录未改动。
- 未验证:真机安装/候选手感/双拼按键手感/真机延迟与耗电;桌面 JVM
  指标不能替代真机采样。

## P1-3 / 端侧小模型判断

- 本轮纯词典校准 + 引擎参数/负反馈带来主评测首选 +2.4 个百分点、
  Top3 +2.5 个百分点、长句首选 +2.3 个百分点,成本低、可解释;
  扩展集仍有 abbrev_sent 79.4% 与 assoc Top1 30.0% 的明显空间。
- 评测数据表明剩余主要缺口在长句/首字母整句的排序与语义搭配,
  不是简单再加词或再调一个权重能解决;但当前固定集规模(尤其联想
  20 条)、没有真机延迟采样、也没有可离线分发的轻量模型基线,
  **暂不值得引入 5–30MB 端侧小模型**。建议先把三套集补到各 ≥200 条
  (尤其联想与日常简拼)、加真机延迟采样,再决定是否做 P5 神经重排;
  本轮不引入任何模型/联网/云输入。
