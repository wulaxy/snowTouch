# snowTouch（雪Touch）

我自己用的安卓输入法。按键手势像 QQ、语音不用联网、剪贴板能跟自己的坚果云同步。平时打字只打首字母,所以简拼连打整句是核心。蓝白、安静,不花哨。

![键盘](docs/keyboard.png)

## 下载

去 [Releases](https://github.com/wulaxy/snowTouch/releases) 下最新版 APK 安装,打开「雪Touch」按页面顺序启用、切换、给麦克风权限。之后在设置「关于」里检查更新,断点续传下载,点安装才装,不自动弹窗、不静默装。

## 能做什么

- **手势**:点击小写、上滑符号、下滑大写,数字键单独一排。标点跟着中英走,长按中英键临时反转符号语言,松手恢复。
- **拼音**:全拼、简拼、首字母连打整句、混打,另可选小鹤/自然码/微软双拼(两键一音节,纯本地解析)。两排候选分工:上排智能整句,下排精准音或次优填充。选过的词会学,本地搭配表加上下文,改选/退格改掉/联想未采纳会轻量降权,不联网。
- **语音**:长按空格说话、松手出字、上滑取消。本地识别,录音不上传。默认离线两档(基础 Paraformer 快档 / 增强 Fun-ASR-Nano),长句录音中顶栏显示预览,松手以整段识别为准一次上屏;另可选「流式 Paraformer」档,边说边在顶栏显示实时文本,松手用同一流定稿一次上屏(模型设置页单独下载,约 226MB)。密码框/表情搜索/翻译不流式,沿用离线档。
- **剪贴板**:本地和云端分开,复制只记本地,云端同步全部手动,只有手动同步或单条手动上传才访问坚果云。带 Android 13 敏感标记(`EXTRA_IS_SENSITIVE`)的剪贴板内容不记历史;密码框不捕获、不展示历史列表并明确提示,仍保留粘贴系统剪贴板的能力(不记历史)。
- **表情/符号/编辑/翻译/主题**:分类连续滚动、横滑选择,表情/符号可见格带无障碍朗读文案;翻译键盘内双行不换屏,免费翻译兜底首次使用前明确提示「文本将发往第三方」,确认后记住,可在设置关闭;主题蓝白默认,可自定义。

![剪贴板](docs/clipboard.png)

![表情](docs/emoji.png)

## 结构

单模块纯 Java 工程,工程根就是 app:`src/` 源码、`res/` 资源、`assets/` 词典资产、`libs/arm64-v8a/` 原生库,清单在根目录。版本只写在 `build.gradle`。

分层原则:**纯逻辑与界面编排分开**。`ImeService` 只做键盘界面和手势编排,不放纯逻辑;能桌面自测的逻辑都拆成独立类,改逻辑先改 `docs/LOGIC.md`(现行做法的唯一事实来源),再改代码,自测钉死。

| 层 | 职责 |
|---|---|
| 界面编排 | `ImeService`(键盘、顶栏、面板、手势)、`SettingsActivity`(只写设置)、`SwipePickView`(通用横滑选择) |
| 拼音 | `PinyinEngine`(召回、切分、整句重排)、`TopBarLogic`、`CandidateLayout`、`DictCats`、`PinyinFeedback`(负反馈状态机)、`Shuangpin`(双拼解析) |
| 语音 | `VoiceEngine`(离线/流式识别器生命周期)、`VoiceTier`、`VoiceStreamPolicy`(流式门控/有效档位)、`VoiceStreamFeed`(PCM 帧切块)、`VoiceStreamSession`(流式会话)、`VoiceStreamCommitGate`(单次上屏)、`VoiceVad`、预览三件套 `VoicePreviewPlan/Text/Session`、`VoiceSessionGate`、`VoiceShortAudio`、`VoiceDegrade` |
| 剪贴板与同步 | `ClipboardData`、`ClipSelection`、`ClipSyncStatus`、`SyncPolicy`、`SyncManager`、`WebDavClient` |
| 通用 | `Prefs`(设置、模型文件、完全体备份)、`Theme`(唯一颜色来源)、`PanelLogic`、`CategoryPicker`、`SortOrder`、`LangKeyLogic`、`TranslateCache` |

语音运行时是 sherpa-onnx,`com.k2fsa.sherpa.onnx` 下的 Java 类字段名必须和原生层对齐,由自测钉住,混淆规则整包保留。

## 设计

### 拼音:召回和排序分开

候选来自多路召回:精确、全拼、简拼首字母、混打、模糊错键、学过的整句、个人短语。召回只管别漏,排序统一五段打分:拼音匹配、词频、上下文搭配、个人习惯、长度与生僻惩罚。整句切分用动态规划加三元语言模型重排,简拼连打是主要优化对象。上下文读光标前 30 字、取最多 12 字尾巴,配 12 组会话主题和短语续写,置信不够不推;密码框、翻译、搜索、录音时不读也不记反馈。

词典分三层:字音、打字词库(基础加分类加个人学习)、语音热词。学习带衰减和上限,改选、退格改掉、联想展示未采纳三类负反馈轻量降权并可撤销,避免越学越偏。双拼在设置「输入」页切换,只做本地按键到全拼的转换。词典资产 `assets/pinyin.txt` 实测 154,650 个 key、207,927 条候选(约 20.8 万条),由 `tools/gen_dict.py` 从开源语料生成,不随仓库提交。固定评测与底线见 `docs/EVAL-0.0.79.md`。

### 语音:预览和上屏分离

默认离线两档保留 0.0.79 行为:录音的连续 PCM 缓冲是唯一事实来源,带采样时间轴。短句整段识别,不分段拼接;长句录音中后台按窗口预识别只做预览显示,稳定前缀和不稳定尾部双色区分,预览绝不上屏。松手以完整音频整段识别为准,纠错加标点后只上屏一次;整段失败才用分片结果兜底。预览和最终识别共用推理锁串行,不抢 CPU;每次录音独立会话,取消或新录音作废旧结果,上屏前校验输入环境没变。

流式档是真流式解码,不是分片拼接离线模型:sherpa-onnx 原生库(v2.0.4)导出 OnlineRecognizer/OnlineStream,长按录音时 PCM 按 50ms(800 采样)帧持续喂给同一 online stream,后台单线程 `isReady` 即 decode,当前文本实时显示在顶栏(稳定前缀正常墨色、尾部浅色,只显示不上屏);松手照旧多录 450ms 收字尾,送入剩余采样后 `inputFinished` + `is_final` 用同一流定稿,再走幻听守卫、同音纠错(领域/学过词/短语热词)、本地标点和繁简转换,校验会话/输入环境/单次上屏门后只上屏一次。上滑取消、新录音、收键盘或切框立即作废会话并丢弃在途结果;静音/无语音/拒识/识别失败都明说,不静默。密码框、表情搜索、翻译模式不流式,沿用离线可用档与现有门控;流式模型没下好但离线档就绪时回退离线并明说,都没下好阻断并打开设置页。流式模型不带标点、不支持模型热词,标点复用本地标点组件。

三档模型按槽位分开下载:基础 Paraformer 加本地标点,增强 Fun-ASR-Nano 自带标点,流式 Paraformer(官方转换仓 `csukuangfj/sherpa-onnx-streaming-paraformer-bilingual-zh-en`,Apache-2.0,encoder/decoder/tokens 三件共 237,202,501 字节)加本地标点,共用 Silero VAD。每件 HTTPS-only、断点续传、大小与 SHA-256 校验,设置页单独下载/删除/切换确认;流式档默认不启用,原有两档离线为默认。VAD 只做拒识和切段守卫,不裁短句头尾;短音频送识别前补静音。识别器默认闲置 30 分钟释放,设置里可改一直保留或闲置 5 分钟,系统内存告急或进后台时主动释放(流式会话进行中延后到会话释放);录音中不释放。热词逐句动态选,来自最近输出和光标前文,上限封顶;快档与流式档不支持模型热词,靠识别后同音纠错。云端纠错默认关,只在手动点时发文字,不发录音,密码框和翻译模式不发。

降级不静默:选了增强但增强模型没下、回退基础模型时,结果下排会明说「增强模型未下载,本次用基础模型识别」;基础档本地标点模型没下或加载失败时,下排明说本次未加标点;识别模型完全没下时按所选档说明缺哪档并打开设置页。结果下排提示时点右下角图标可去设置,不悄悄少标点或少能力。

### 剪贴板:本地云端双标志,同步全手动

每条条目有独立的本地、云端标志。复制只进本地;云端同步没有任何自动触发,只有手动同步或单条手动上传才访问坚果云 WebDAV。手动上传先算内容哈希,未变跳过,不耗额度;失败退避,不自动重试。移出云端写墓碑等手动同步,删本地不写墓碑。图片同理,只手动上传才上云。剪贴板监听与补读统一过敏感门控:带 `ClipDescription.EXTRA_IS_SENSITIVE` 的内容跳过,密码框不捕获;密码框下打开剪贴板面板只给明确提示和「粘贴系统剪贴板内容」入口,不展示历史、不显示计数/搜索排序。

完全体备份和剪贴板同步是两件事:备份是明文 JSON,含设置、学习、短语、全部剪贴板条目和服务配置,图片文件只带已在云端的。个人工具,方便优先,备份文件不要发给别人。

### 界面:恒高顶栏,统一选择态

顶栏常驻两行,高度恒定,切页不跳。单选类控件统一横滑选择,滑动只预览、松手吸附才生效,避免重建闪烁。符号和表情自绘网格只渲染可见行,分类连续滚动,同一符号全页只出现一次。颜色只从 `Theme` 出,选中态全局统一。应用内容抬高、遮盖、自动三模式,悬浮键盘分档,横竖屏位置分开存。

### 取舍

- 本地优先:拼音和语音都不联网,只有手动触发的云端纠错、翻译、同步、更新检查才联网。翻译未配自有服务或自有服务全挂时用免费 SimplyTranslate / MyMemory 兜底,首次使用前明确提示「文本将发往第三方」,点按确认后记住;设置「服务配置」可关闭免费兜底,关闭后不静默发送。
- 不静默:失败要说出来,太短、没声音、被拒识都在气泡里提示,不悄悄丢字;模型/标点没下导致降级也会明说;下载校验失败、非 HTTPS 重定向、免费兜底未确认都明说原因。
- 凭据不进仓库:签名密码只在本地配置,模型和账号自己在设置里配,日志与异常消息经 `LogSanitizer` 脱敏,不记原文、Key、密码和服务端原文。
- 下载边界:模型与更新包只允许 HTTPS,手动跟随重定向禁止 https→http 降级;能拿到可信官方 SHA-256 的组件做哈希校验(拿不到不编造,仍做大小校验);镜像/代理只在设置里由用户显式填写,默认官方源,不会静默改源。
- 个人工具尺度:方便和手感优先,不为通用上架场景做重型防护。

## 已知短板

- 拼音是自研词典加三元重排,长句准头不如有大语料和云端重排的输入法。
- 默认离线档松手才出字,预览只是显示;流式档边说边出字,但仍需在设置页下载约 226MB 流式模型,且不带标点/模型热词(靠本地标点与文字层纠错),真机流式延迟与识别质量尚未实测;本地标点模型没下时不自动断句,但会在结果下排提示未加标点。
- 翻译免费服务额度与可用性不保证,敏感文本别用;首次使用免费兜底前会明确提示文本将发往第三方,确认后记住,可在设置关闭。
- 只有 arm64 包,debug 签名,自己装没问题,别上架。

## 构建

```bash
./build.sh                    # 出包到 dist/snowTouch-<版本>.apk
bash tools/run_selftests.sh   # Linux/macOS 桌面自测,不用手机
```

纯 Java,Gradle 构建。覆盖升级同签名,模型和设置不用重来。

### Windows 原生桌面自测(不依赖 Linux 符号链接)

Windows 上直接跑 PowerShell 脚本,和 `run_selftests.sh` 同一套编译/运行逻辑:

```powershell
powershell -ExecutionPolicy Bypass -File tools\run_selftests.ps1 `
    -AndroidJar "D:\A\toolchain\platform-35\android-35\android.jar" `
    -AssetsFrom "D:\A\snowTouch\assets"
```

新环境准备(哪些东西从哪来):

- **JDK**:装 JDK 17+ 并设 `JAVA_HOME`(或把 `javac`/`java` 加进 PATH)。
- **android.jar**:Android SDK `platforms\android-35\android.jar`,或已有工具链里的 `toolchain\platform-35\android-35\android.jar`;脚本也认 `-AndroidJar`、`ANDROID_JAR`、`ANDROID_HOME`。
- **assets/ 词典资产**(被 `.gitignore` 忽略,新克隆没有):在 Linux/WSL 跑一次 `./build.sh` 会下载开源语料并调用 `tools/gen_*.py` 生成 `assets/pinyin.txt`、`chars.txt`、`dict-cats.txt`、`bigram.txt`、`trigram.txt`、`opencc.txt`;也可以从已有 checkout 复制,脚本用 `-AssetsFrom <目录>` 接收。
- **libs/ 原生库**:只有出 APK 才需要,`build.sh` 会从 sherpa-onnx Android release 下载到 `libs/arm64-v8a/`;桌面自测不需要 `.so`。
- **OkHttp/Okio/Kotlin jar**:脚本首次运行自动下载到 `.cache\deps`(与 `build.gradle` 同版本),之后离线复用。

脚本会编译全部 `src` + `tools` 并逐个运行 `tools\*Test.java`,输出通过/失败汇总,失败时返回非零退出码。

## 用到的开源东西

语音运行时 [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)(Apache-2.0),模型设置页下载不随包分发;流式模型为官方转换仓 `csukuangfj/sherpa-onnx-streaming-paraformer-bilingual-zh-en`(Apache-2.0)。拼音词典由 pinyin-data、CC-CEDICT、jieba、rime-essay-simp、FrequencyWords、THUOCL 生成,脚本在 `tools/`。简繁数据 OpenCC,表情数据 Unicode/CLDR,网络 OkHttp,地基 AndroidX core。

MIT,随便用。
