package com.wulaxy.xueqingime;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 设置页:启用 / 键盘 / 输入 / 词典 / 语音 / 语音纠错 / 剪贴板与同步 / 数据 / 关于。
 * 悬浮感靠分组容器:左栏一个小浮岛、右侧每组一个白色圆角容器
 * 浮在浅底上,行在容器内用发丝线分隔(不再每行一个大药丸气泡、
 * 阴影叠阴影);页眉纯文字。每个开关/档位都真实生效,没有摆设项。
 */
public class SettingsActivity extends Activity {
    // 与键盘同一色板
    private static final int BLUE = 0xFF2E7CD6;
    private static final int BLUE_DEEP = 0xFF1F66B8;
    private static final int INK = 0xFF1B2A3D;
    private static final int SUB = 0xFF6E84A0;
    private static final int LINE = 0xFFD8E3F0;
    private static final int BG = 0xFFEAF2FB;
    private static final int BUBBLE_STROKE = 0xFFDCE9F7;
    private static final int TINT = 0xFFE1EDFA;
    private static final int WARN = 0xFFB7791F;
    private static final int DANGER = 0xFFC0453E;

    private static final int REQ_EXPORT = 10;
    private static final int REQ_IMPORT = 11;

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView headerStatus;
    private TextView enableStatus;
    private TextView currentStatus;
    private TextView micStatus;
    private TextView modelStatus;
    private Button modelButton;
    private Button modelDeleteButton;
    private TextView modelPartStatus;
    private Button modelPartDeleteButton;
    private TextView davStatus;
    private EditText phrasesField;
    private EditText polishBase;
    private EditText polishModel;
    private EditText polishKey;
    private EditText polishPrompt;
    private TextView polishStatus;
    private EditText davBase;
    private EditText davUser;
    private EditText davPass;
    private LinearLayout clipList;
    private TextView crashView;
    private boolean downloading;
    private TextView updateStatus;
    private Button updateButton;
    private UpdateCheck.Release pendingUpdate;
    private boolean updateBusy;
    // 分类点击切页:左栏分类 + 右侧单页,不再一长页下滑
    private LinearLayout settingRail;
    private FrameLayout settingPageBox;
    private final List<View> settingPages = new ArrayList<>();
    private final List<TextView> settingTabs = new ArrayList<>();
    private int settingPage;
    private LinearLayout currentGroup; // 当前页的行分组容器
    private LinearLayout dictList; // 词典分类行容器(排序后重建)
    // 词典条目浏览:搜拼音/汉字看条目排序(懒加载,进词典页才读资产)
    private int dictPageIdx = -1;
    private EditText dictSearch;
    private TextView dictBrowseStatus;
    private LinearLayout dictBrowseList;
    private final List<TextView> dictSortChips = new ArrayList<>();
    private int dictSortMode = DictBrowse.SORT_DICT;
    private List<DictBrowse.Row> dictRows; // 字典序全表,null=还没读
    private final List<List<DictBrowse.Row>> dictOrdered = new ArrayList<>();
    private boolean dictBrowseLoading;
    private final Runnable dictSearchRun = this::refreshDictBrowse;

    private String versionName() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "" : "v" + v;
        } catch (Exception e) {
            return "";
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CrashLog.install(this);
        // 注意:applySystemBarAppearance 必须在 setContentView 之后,
        // 之前 getInsetsController 会因 DecorView 未建(mDecor=null)
        // 直接 NPE 闪退(0.0.33/0.0.34 真机设置页打不开根因)。
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.setClipChildren(false);
        root.setClipToPadding(false);
        // targetSdk 35 全面屏:内容会画到状态栏/挖孔/手势条下面,
        // 必须按系统 inset 避让,不能只靠固定 16dp(真机标题与状态栏重叠)。
        root.setPadding(0, dp(16), 0, dp(12));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left, top, right, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.statusBars()
                                | WindowInsets.Type.navigationBars()
                                | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime =
                        insets.getInsets(WindowInsets.Type.ime());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, top + dp(14), right, bottom + dp(10));
            return WindowInsets.CONSUMED;
        });

        // 页眉纯文字:名称 + 版本 + 一行状态摘要,不做巨型气泡
        LinearLayout headerBubble = new LinearLayout(this);
        headerBubble.setOrientation(LinearLayout.VERTICAL);
        headerBubble.setPadding(dp(6), dp(4), dp(6), dp(2));
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.setMargins(dp(14), 0, dp(14), dp(12));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("雪Touch", 20, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(0, 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ver = text(versionName(), 12.5f, SUB);
        ver.setPadding(0, 0, 0, 0);
        head.addView(ver);
        headerBubble.addView(head);
        headerStatus = text("", 12.5f, SUB);
        headerStatus.setPadding(0, dp(5), 0, 0);
        headerBubble.addView(headerStatus);
        root.addView(headerBubble, headerLp);

        // 分类栏 + 页面区:点分类切页,每页自己滚动
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setClipChildren(false);
        box.setClipToPadding(false);
        settingRail = new LinearLayout(this);
        settingRail.setOrientation(LinearLayout.VERTICAL);
        settingRail.setClipChildren(false);
        settingRail.setClipToPadding(false);
        settingRail.setPadding(dp(6), dp(6), dp(6), dp(6));
        applyBubble(settingRail, Color.WHITE, 20, 2);
        LinearLayout.LayoutParams railLp = new LinearLayout.LayoutParams(
                dp(76), ViewGroup.LayoutParams.WRAP_CONTENT);
        railLp.setMargins(dp(14), dp(2), dp(2), 0);
        box.addView(settingRail, railLp);
        settingPageBox = new FrameLayout(this);
        settingPageBox.setClipChildren(false);
        settingPageBox.setClipToPadding(false);
        box.addView(settingPageBox, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---------- 启用 ----------
        LinearLayout enable = section(root, "启用");
        enableStatus = actionRow(enable, "在系统设置里启用", v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        divider(enable);
        currentStatus = actionRow(enable, "切换到雪Touch", v -> {
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        divider(enable);
        micStatus = actionRow(enable, "麦克风权限", v -> {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                toast("麦克风权限已经给了");
            } else {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            }
        });

        // ---------- 键盘 ----------
        LinearLayout kb = section(root, "键盘");
        switchRow(kb, "按键震动", null,
                () -> Prefs.vibrateOn(this), v -> Prefs.setVibrateOn(this, v));
        divider(kb);
        cycleRow(kb, "震动强度", null,
                () -> ImeSettings.VIBRATE_LABELS[Prefs.vibrateIdx(this)],
                () -> {
                    Prefs.setVibrateIdx(this, ImeSettings.nextIndex(
                            Prefs.vibrateIdx(this), ImeSettings.VIBRATE_MS.length));
                    return ImeSettings.VIBRATE_LABELS[Prefs.vibrateIdx(this)];
                });
        divider(kb);
        switchRow(kb, "按键音", null,
                () -> Prefs.keySoundOn(this), v -> Prefs.setKeySoundOn(this, v));
        divider(kb);
        cycleRow(kb, "键盘高度", null,
                () -> ImeSettings.HEIGHT_LABELS[Prefs.heightIdx(this)],
                () -> {
                    Prefs.setHeightIdx(this, ImeSettings.nextIndex(
                            Prefs.heightIdx(this), ImeSettings.HEIGHT_SCALE.length));
                    return ImeSettings.HEIGHT_LABELS[Prefs.heightIdx(this)];
                });
        divider(kb);
        cycleRow(kb, "候选字号", null,
                () -> ImeSettings.CAND_SIZE_LABELS[Prefs.candSizeIdx(this)],
                () -> {
                    Prefs.setCandSizeIdx(this, ImeSettings.nextIndex(
                            Prefs.candSizeIdx(this), ImeSettings.CAND_SIZE_SP.length));
                    return ImeSettings.CAND_SIZE_LABELS[Prefs.candSizeIdx(this)];
                });
        divider(kb);
        cycleRow(kb, "候选个数", null,
                () -> String.valueOf(ImeSettings.candCount(Prefs.candCountIdx(this))),
                () -> {
                    Prefs.setCandCountIdx(this, ImeSettings.nextIndex(
                            Prefs.candCountIdx(this), ImeSettings.CAND_COUNTS.length));
                    return String.valueOf(
                            ImeSettings.candCount(Prefs.candCountIdx(this)));
                });

        // ---------- 输入 ----------
        LinearLayout input = section(root, "输入");
        switchRow(input, "繁体模式", "候选与语音上屏转繁體",
                () -> Prefs.traditional(this), v -> Prefs.setTraditional(this, v));
        divider(input);
        switchRow(input, "英文自动大写", "句首字母大写",
                () -> Prefs.autoCap(this), v -> Prefs.setAutoCap(this, v));
        divider(input);
        switchRow(input, "双击空格出句号", null,
                () -> Prefs.doubleSpacePeriod(this),
                v -> Prefs.setDoubleSpacePeriod(this, v));
        divider(input);
        switchRow(input, "选词学习", "选过的词下次靠前,随同步带走",
                () -> Prefs.learnOn(this), v -> Prefs.setLearnOn(this, v));
        divider(input);
        switchRow(input, "模糊拼音", "zh/z、in/ing 等音近也能出候选",
                () -> Prefs.fuzzyOn(this), v -> Prefs.setFuzzyOn(this, v));
        divider(input);
        cycleRowDyn(input, "候选排序",
                () -> ImeSettings.CAND_SORT_SUBS[
                        ImeSettings.clampIndex(Prefs.candSortIdx(this),
                                ImeSettings.CAND_SORT_SUBS.length)],
                () -> ImeSettings.CAND_SORT_LABELS[Prefs.candSortIdx(this)],
                () -> {
                    Prefs.setCandSortIdx(this, ImeSettings.nextIndex(
                            Prefs.candSortIdx(this),
                            ImeSettings.CAND_SORT_LABELS.length));
                    return ImeSettings.CAND_SORT_LABELS[Prefs.candSortIdx(this)];
                });
        divider(input);
        cycleRow(input, "上滑/下滑灵敏度", null,
                () -> ImeSettings.SWIPE_LABELS[Prefs.swipeIdx(this)],
                () -> {
                    Prefs.setSwipeIdx(this, ImeSettings.nextIndex(
                            Prefs.swipeIdx(this), ImeSettings.SWIPE_DP.length));
                    return ImeSettings.SWIPE_LABELS[Prefs.swipeIdx(this)];
                });
        divider(input);
        cycleRow(input, "长按空格说话", "按住多久开始录音",
                () -> ImeSettings.LONG_PRESS_LABELS[Prefs.longPressIdx(this)]
                        + " · " + ImeSettings.longPressMs(Prefs.longPressIdx(this)) + "ms",
                () -> {
                    Prefs.setLongPressIdx(this, ImeSettings.nextIndex(
                            Prefs.longPressIdx(this), ImeSettings.LONG_PRESS_MS.length));
                    return ImeSettings.LONG_PRESS_LABELS[Prefs.longPressIdx(this)]
                            + " · " + ImeSettings.longPressMs(Prefs.longPressIdx(this))
                            + "ms";
                });
        divider(input);
        phrasesField = promptField(input, "常用短语 · 每行一句,空闲时顶栏显示",
                Prefs.phrasesRaw(this), "每行一句,如:好的", 3);
        buttonRow(input, button("保存短语", true, v -> {
            Prefs.setPhrases(this, phrasesField.getText().toString());
            phrasesField.setText(Prefs.phrasesRaw(this));
            toast("已保存");
        }));

        // ---------- 词典分类:开关 + 优先级排序 ----------
        LinearLayout dictSec = section(root, "词典");
        dictList = new LinearLayout(this);
        dictList.setOrientation(LinearLayout.VERTICAL);
        currentGroup.addView(dictList);
        buildDictRows();
        note(dictSec, "越靠前越优先;关掉只影响这类专有词。");
        dictPageIdx = settingPages.size() - 1;
        buildDictBrowse(dictSec);

        // ---------- 语音 ----------
        LinearLayout voiceSec = section(root, "语音");
        modelStatus = note(voiceSec, "");
        modelButton = button("", true, v -> downloadModel());
        modelDeleteButton = button("删除模型", false, v ->
                confirm("删除语音模型?",
                        "删掉后长按空格说话不可用,重新下载约 319MB"
                                + "(含 VAD 与本地标点)。",
                        () -> {
                            boolean a = Prefs.modelFile(this).delete();
                            boolean b = Prefs.tokensFile(this).delete();
                            boolean c = Prefs.vadFile(this).delete();
                            boolean d = Prefs.punctFile(this).delete();
                            refreshModelStatus();
                            toast(a || b || c || d
                                    ? "模型已删除" : "没有可删的模型文件");
                        }));
        modelDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, modelButton, modelDeleteButton);
        // 残文件(.part)单独一行:显示大小,一键删除,与删完整模型分开
        modelPartStatus = note(voiceSec, "");
        modelPartDeleteButton = button("删除残文件", false, v ->
                confirm("删除下载残文件?",
                        "删掉没下完的半成品和旧残留,已下好的完整模型不动。"
                                + "之后下载要从头开始。",
                        () -> {
                            long n = Prefs.deleteModelResiduals(this);
                            refreshModelStatus();
                            toast(n > 0 ? String.format(Locale.CHINA,
                                    "残文件已删除 · %.0fMB", n / 1048576.0)
                                    : "没有残文件");
                        }));
        modelPartDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, modelPartDeleteButton);
        note(voiceSec, "Paraformer 大版 int8 + Silero VAD 切段 + 本地标点,"
                + "全本地,录音不上传。长按空格说话,松手出字,上滑取消。");

        // ---------- 语音纠错(云端,默认关) ----------
        LinearLayout polishSec = section(root, "语音纠错");
        switchRow(polishSec, "云端纠错", "默认关 · 开启后语音文字发到所填服务",
                () -> Prefs.polishOn(this), v -> {
                    Prefs.setPolishOn(this, v);
                    refreshHeaderStatus();
                });
        polishBase = field(polishSec, "服务地址", Prefs.polishBase(this), false);
        polishModel = field(polishSec, "模型", Prefs.polishModel(this), false);
        polishKey = field(polishSec, "API Key · 只存本机,不进备份",
                Prefs.polishKey(this), true);
        polishPrompt = promptField(polishSec, "提示词 · 清空用默认",
                Prefs.polishPrompt(this), VoicePolish.DEFAULT_PROMPT, 3);
        buttonRow(polishSec,
                button("保存", true, v -> {
                    savePolish();
                    toast("已保存");
                }),
                button("测试连接", false, v -> {
                    savePolish();
                    polishStatus.setText("测试中…");
                    new Thread(() -> {
                        try {
                            String r = VoicePolish.testConnection(Prefs.polishBase(this),
                                    Prefs.polishModel(this), Prefs.polishKey(this),
                                    Prefs.polishPrompt(this));
                            main.post(() -> polishStatus.setText("连接成功,示例纠错:" + r));
                        } catch (Exception e) {
                            main.post(() ->
                                    polishStatus.setText("连接失败:" + e.getMessage()));
                        }
                    }).start();
                }),
                button("恢复提示词", false, v -> {
                    polishPrompt.setText(VoicePolish.DEFAULT_PROMPT);
                    savePolish();
                    toast("已恢复默认提示词");
                }));
        polishStatus = statusText(polishSec);
        note(polishSec, "预设智谱 GLM,OpenAI 兼容格式。录音不上传,密码框和翻译模式不发。");

        // ---------- 剪贴板与同步 ----------
        LinearLayout syncSec = section(root, "剪贴板与同步");
        switchRow(syncSec, "自动同步", "只同步手动上传的云端条目,本地不同步",
                () -> Prefs.autoSync(this), v -> Prefs.setAutoSync(this, v));
        divider(syncSec);
        cycleRow(syncSec, "历史条数上限", null,
                () -> String.valueOf(Prefs.clipMax(this)),
                () -> {
                    Prefs.setClipMaxIdx(this, ImeSettings.nextIndex(
                            Prefs.clipMaxIdx(this), ImeSettings.CLIP_MAXES.length));
                    Prefs.saveClipboard(this, Prefs.clipboard(this));
                    refreshClipList();
                    return String.valueOf(Prefs.clipMax(this));
                });
        divider(syncSec);
        cycleRow(syncSec, "历史保留时长", null,
                () -> ImeSettings.CLIP_KEEP_LABELS[Prefs.clipKeepIdx(this)],
                () -> {
                    Prefs.setClipKeepIdx(this, ImeSettings.nextIndex(
                            Prefs.clipKeepIdx(this), ImeSettings.CLIP_KEEP_DAYS.length));
                    Prefs.saveClipboard(this, Prefs.clipboard(this));
                    refreshClipList();
                    return ImeSettings.CLIP_KEEP_LABELS[Prefs.clipKeepIdx(this)];
                });
        davBase = field(syncSec, "WebDAV 地址", Prefs.webdavBase(this), false);
        davUser = field(syncSec, "坚果云账号", Prefs.webdavUser(this), false);
        davPass = field(syncSec, "应用密码 · 不是登录密码,只存本机",
                Prefs.webdavPassword(this), true);
        buttonRow(syncSec,
                button("保存", true, v -> {
                    saveDav();
                    refreshHeaderStatus();
                    toast("已保存");
                }),
                button("测试连接", false, v -> {
                    saveDav();
                    davStatus.setText("测试中…");
                    new Thread(() -> {
                        String r = Prefs.webdav(this).testConnection();
                        main.post(() -> davStatus.setText(r));
                    }).start();
                }),
                button("立即同步", false, v -> {
                    saveDav();
                    davStatus.setText("同步中…");
                    new SyncManager(this).pull(msg -> main.post(() -> {
                        davStatus.setText(msg);
                        refreshClipList();
                    }));
                }));
        davStatus = statusText(syncSec);
        note(syncSec, "复制只记本地,长按条目选「上传云端」才同步到其他设备;"
                + "删除/移出云端也会同步,其他设备本地副本保留。"
                + "图片超过 5MB 不能上传。应用密码在坚果云网页版 → "
                + "账户信息 → 安全选项 → 第三方应用管理里生成。");
        TextView clipHead = text("剪贴板历史", 12.5f, SUB);
        clipHead.setPadding(dp(6), dp(8), dp(6), dp(8));
        syncSec.addView(clipHead);
        clipList = new LinearLayout(this);
        clipList.setOrientation(LinearLayout.VERTICAL);
        syncSec.addView(clipList);

        // ---------- 数据 ----------
        LinearLayout data = section(root, "数据");
        actionRow(data, "清空学习数据", v ->
                confirm("清空学习数据?", "选过的词不再靠前,同步过的其它设备下次同步可能带回来。",
                        () -> {
                            Prefs.clearUserWords(this);
                            toast("学习数据已清空");
                        }));
        divider(data);
        actionRow(data, "清空最近表情", v -> {
            Prefs.clearRecentEmoji(this);
            toast("最近表情已清空");
        });
        divider(data);
        actionRow(data, "清空剪贴板历史", v ->
                confirm("清空剪贴板历史?", "只清这台手机的记录和图片文件,云端条目下次同步会拉回来。",
                        () -> {
                            Prefs.saveClipAll(this, ClipboardData.merge(null, null),
                                    new java.util.ArrayList<>(), Prefs.tombstones(this));
                            ClipImages.cleanup(this, new java.util.ArrayList<>());
                            refreshClipList();
                            toast("已清空");
                        }));
        divider(data);
        actionRow(data, "导出备份", v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "xueqing-ime-backup.json");
            startActivityForResult(i, REQ_EXPORT);
        });
        divider(data);
        actionRow(data, "导入备份", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        });
        TextView crashHead = text("崩溃日志", 12.5f, SUB);
        crashHead.setPadding(dp(6), dp(8), dp(6), dp(8));
        data.addView(crashHead);
        crashView = text("", 11, SUB);
        crashView.setTypeface(Typeface.MONOSPACE);
        crashView.setMaxLines(8);
        crashView.setEllipsize(TextUtils.TruncateAt.END);
        applyBubble(crashView, Color.WHITE, 16, 1);
        crashView.setPadding(dp(14), dp(12), dp(14), dp(12));
        data.addView(crashView);
        buttonRow(data,
                button("复制日志", false, v -> {
                    String log = CrashLog.read(this);
                    if (log.isEmpty()) { toast("没有崩溃记录"); return; }
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(
                                android.content.ClipData.newPlainText("crash", log));
                        toast("已复制,发给雪青看");
                    }
                }),
                button("清空日志", false, v -> {
                    CrashLog.clear(this);
                    refreshCrash();
                    toast("已清空");
                }));
        divider(data);
        actionRow(data, "备份到坚果云", v -> {
            saveDav();
            if (!Prefs.webdavConfigured(this)) {
                toast("先在同步页填坚果云账号和应用密码");
                return;
            }
            toast("备份中…");
            new Thread(() -> {
                try {
                    Prefs.webdav(this).uploadFile(WebDavClient.BACKUP_FILE,
                            Prefs.exportBackup(this), null);
                    main.post(() -> toast("已备份到坚果云"));
                } catch (Exception e) {
                    main.post(() -> toast("备份失败:" + e.getMessage()));
                }
            }).start();
        });
        divider(data);
        actionRow(data, "从坚果云恢复", v -> {
            saveDav();
            if (!Prefs.webdavConfigured(this)) {
                toast("先在同步页填坚果云账号和应用密码");
                return;
            }
            confirm("从坚果云恢复?",
                    "设置会被备份覆盖,学习和云端剪贴板按条合并,本地条目不动。",
                    () -> new Thread(() -> {
                        try {
                            WebDavClient.RemoteFile f = Prefs.webdav(this)
                                    .downloadFile(WebDavClient.BACKUP_FILE);
                            if (f == null) {
                                main.post(() -> toast("坚果云里还没有备份"));
                                return;
                            }
                            String msg = Prefs.importBackup(this, f.body);
                            main.post(() -> {
                                toast(msg);
                                refreshClipList();
                                refreshHeaderStatus();
                            });
                        } catch (Exception e) {
                            main.post(() -> toast("恢复失败:" + e.getMessage()));
                        }
                    }).start());
        });
        note(data, "总体备份含设置、学习、短语、表情统计和手动选的云端"
                + "剪贴板条目;本地条目不进备份。密码和 API Key 不含。");

        // ---------- 关于 ----------
        LinearLayout about = section(root, "关于");
        updateStatus = note(about, "当前 " + versionName()
                + "。检查更新只在你点的时候查 GitHub,不自动弹窗。");
        updateButton = button("检查更新", true, v -> onUpdateButton());
        buttonRow(about, updateButton);
        note(about, "打字、拼音、语音识别全在本地。联网只有三件,都可关:"
                + "剪贴板同步到自己的坚果云;翻译把原文发到免费翻译服务;"
                + "语音纠错开启后把语音文字发到所填模型服务。"
                + "密码框不读剪贴板、不学习、不发云端。");
        note(about, "开源组件:sherpa-onnx(Apache-2.0)、Paraformer-zh、"
                + "pinyin-data(MIT)、jieba 词频(MIT)、OpenCC 简繁表(Apache-2.0)。");

        selectSettingPage(0);
        setContentView(root);
        applySystemBarAppearance();
        root.requestApplyInsets();
        refreshAll();
    }

    /** 浅色底配深色状态栏/导航栏图标,全面屏下也看得清。 */
    private void applySystemBarAppearance() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    private void refreshAll() {
        refreshEnableStatus();
        refreshModelStatus();
        refreshClipList();
        refreshCrash();
        refreshHeaderStatus();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IllegalStateException("打不开文件");
                    out.write(Prefs.exportBackup(this)
                            .getBytes(StandardCharsets.UTF_8));
                    main.post(() -> toast("备份已导出"));
                } catch (Exception e) {
                    main.post(() -> toast("导出失败:" + e.getMessage()));
                }
            }).start();
        } else if (requestCode == REQ_IMPORT) {
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IllegalStateException("打不开文件");
                    ByteArrayOutputStream buf = new ByteArrayOutputStream();
                    byte[] chunk = new byte[16384];
                    int n;
                    while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
                    String msg = Prefs.importBackup(this,
                            new String(buf.toByteArray(), StandardCharsets.UTF_8));
                    main.post(() -> {
                        toast(msg);
                        recreate(); // 设置已变,整页按新值重画
                    });
                } catch (Exception e) {
                    main.post(() -> toast("导入失败:" + e.getMessage()));
                }
            }).start();
        }
    }

    private void confirm(String title, String msg, Runnable ok) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("确定", (d, w) -> ok.run())
                .setNegativeButton("取消", null)
                .show();
    }

    /** 启用三行状态:已启用/当前输入法/麦克风,一眼可辨。 */
    private void refreshEnableStatus() {
        if (enableStatus == null) return;
        boolean enabled = false;
        InputMethodManager imm =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(info.getPackageName())) enabled = true;
            }
        }
        String current = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean isCurrent = current != null && current.startsWith(getPackageName());
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        setStatus(enableStatus, enabled ? "已启用" : "未启用", enabled);
        setStatus(currentStatus, isCurrent ? "当前" : "未切换", isCurrent);
        setStatus(micStatus, mic ? "已授权" : "未授权", mic);
    }

    private void setStatus(TextView t, String s, boolean ok) {
        if (t == null) return;
        t.setText(s);
        t.setTextColor(ok ? BLUE_DEEP : WARN);
    }

    private void refreshHeaderStatus() {
        if (headerStatus == null) return;
        String model = Prefs.modelReady(this) ? "语音模型已就绪" : "语音模型未下载";
        boolean sync = !Prefs.webdavUser(this).isEmpty()
                && !Prefs.webdavPassword(this).isEmpty();
        headerStatus.setText(model + " · 同步" + (sync ? "已配置" : "未配置")
                + " · 云端纠错" + (Prefs.polishOn(this) ? "开" : "关"));
    }

    private void refreshCrash() {
        if (crashView == null) return;
        String log = CrashLog.read(this);
        crashView.setText(log.isEmpty() ? "没有崩溃记录。"
                : log.substring(Math.max(0, log.length() - 3000)));
    }

    private void savePolish() {
        Prefs.savePolish(this, polishBase.getText().toString(),
                polishModel.getText().toString(),
                polishKey.getText().toString(),
                polishPrompt.getText().toString());
    }

    private void saveDav() {
        Prefs.sp(this).edit()
                .putString("dav_base", davBase.getText().toString().trim())
                .putString("dav_user", davUser.getText().toString().trim())
                .putString("dav_pass", davPass.getText().toString())
                .apply();
    }

    private void refreshModelStatus() {
        if (modelStatus == null) return;
        long part = Prefs.modelResidualSize(this);
        boolean vadOk = Prefs.vadReady(this);
        boolean punctOk = Prefs.punctReady(this);
        if (Prefs.modelReady(this)) {
            modelStatus.setText(String.format(Locale.CHINA,
                    "模型已就绪 · %.0fMB · VAD%s · 标点%s",
                    Prefs.modelFile(this).length() / 1048576.0,
                    vadOk ? "已就绪" : "未下", punctOk ? "已就绪" : "未下")
                    + (vadOk && punctOk ? "" : ",点继续下载补下"));
            modelStatus.setTextColor(vadOk && punctOk ? BLUE_DEEP : WARN);
            modelButton.setText(part > 0 || !vadOk || !punctOk
                    ? "继续下载" : "重新下载");
            modelDeleteButton.setVisibility(View.VISIBLE);
        } else if (part > 0) {
            modelStatus.setText(String.format(Locale.CHINA,
                    "模型没下完 · 残留 %.0fMB,点继续下载接着下",
                    part / 1048576.0));
            modelStatus.setTextColor(WARN);
            modelButton.setText("继续下载");
            modelDeleteButton.setVisibility(
                    Prefs.modelFile(this).exists() ? View.VISIBLE : View.GONE);
        } else {
            modelStatus.setText("模型未下载 · 约 319MB(含 VAD 与标点),存应用私有目录");
            modelStatus.setTextColor(WARN);
            modelButton.setText("下载模型");
            modelDeleteButton.setVisibility(
                    Prefs.modelFile(this).exists() ? View.VISIBLE : View.GONE);
        }
        if (modelPartStatus != null) {
            boolean showPart = part > 0;
            modelPartStatus.setVisibility(showPart ? View.VISIBLE : View.GONE);
            // 连按钮行容器一起藏,不留空行
            ((View) modelPartDeleteButton.getParent()).setVisibility(
                    showPart ? View.VISIBLE : View.GONE);
            if (showPart) {
                modelPartStatus.setText(String.format(Locale.CHINA,
                        "下载残文件 · %.0fMB · %d 个(半成品/旧残留)",
                        part / 1048576.0, Prefs.modelResiduals(this).size()));
                modelPartStatus.setTextColor(WARN);
            }
            modelPartDeleteButton.setEnabled(!downloading);
        }
        modelButton.setEnabled(!downloading);
        refreshHeaderStatus();
    }

    private void downloadModel() {
        if (downloading) return;
        downloading = true;
        // 全下好才算重新下载;只缺 VAD/标点时继续下载只补缺的,不重下识别模型
        boolean force = Prefs.modelReady(this)
                && Prefs.modelResidualSize(this) == 0
                && Prefs.vadReady(this) && Prefs.punctReady(this);
        refreshModelStatus();
        modelStatus.setText(Prefs.modelResidualSize(this) > 0
                ? "继续下载…" : "开始下载…");
        new Thread(() -> {
            try {
                new VoiceEngine(this).downloadModel((what, done, total) ->
                        main.post(() -> modelStatus.setText(total > 0
                                ? String.format(Locale.CHINA, "下载%s %.0f%%(%.0f/%.0fMB)",
                                        what, done * 100.0 / total,
                                        done / 1048576.0, total / 1048576.0)
                                : "下载" + what + " " + (done / 1048576) + "MB")), force);
                main.post(() -> {
                    downloading = false;
                    refreshModelStatus();
                    toast("模型下载完成");
                });
            } catch (Exception e) {
                main.post(() -> {
                    downloading = false;
                    refreshModelStatus();
                    long part = Prefs.modelResidualSize(this);
                    modelStatus.setText("下载失败:" + e.getMessage()
                            + (part > 0 ? String.format(Locale.CHINA,
                                    "。已保留 %.0fMB,点「继续下载」接着下,"
                                            + "不用从头来", part / 1048576.0)
                                    : ",检查网络再试"));
                });
            }
        }, "model-download").start();
    }

    // ---------- 检查更新:手动查 GitHub Release,不自动弹窗 ----------

    private void onUpdateButton() {
        if (updateBusy) return;
        if (pendingUpdate != null) downloadUpdate();
        else checkUpdate();
    }

    private void checkUpdate() {
        updateBusy = true;
        updateButton.setEnabled(false);
        updateStatus.setText("正在查 GitHub 最新版…");
        String current = UpdateCheck.stripV(versionName());
        new Thread(() -> {
            try {
                UpdateCheck.Release r = UpdateCheck.fetchLatest();
                main.post(() -> {
                    updateBusy = false;
                    updateButton.setEnabled(true);
                    if (UpdateCheck.isNewer(r.version, current)) {
                        if (r.apkUrl.isEmpty()) {
                            updateStatus.setText("有新版 v" + r.version
                                    + ",但 Release 里没放 APK,去 GitHub 看看。");
                            return;
                        }
                        pendingUpdate = r;
                        updateStatus.setText("有新版 v" + r.version + "(当前 v"
                                + current + ")"
                                + (r.apkSize > 0 ? String.format(Locale.CHINA,
                                        " · %.0fMB", r.apkSize / 1048576.0) : "")
                                + "。下载断点续传,下完你点安装,不静默装。");
                        updateStatus.setTextColor(BLUE_DEEP);
                        updateButton.setText("下载 v" + r.version);
                    } else {
                        pendingUpdate = null;
                        updateStatus.setText("已是最新版 v" + current + "。");
                        updateStatus.setTextColor(SUB);
                        updateButton.setText("检查更新");
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    updateBusy = false;
                    updateButton.setEnabled(true);
                    updateStatus.setText("检查失败:" + e.getMessage());
                    updateStatus.setTextColor(WARN);
                });
            }
        }, "update-check").start();
    }

    private void downloadUpdate() {
        UpdateCheck.Release r = pendingUpdate;
        if (r == null) return;
        updateBusy = true;
        updateButton.setEnabled(false);
        java.io.File dir = new java.io.File(getFilesDir(), "update");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        java.io.File dest = new java.io.File(dir, r.apkName);
        long part = ModelDownload.partSize(dest);
        updateStatus.setText(part > 0 ? "继续下载…" : "开始下载…");
        new Thread(() -> {
            try {
                ModelDownload.download(r.apkUrl, dest, "更新包",
                        r.apkSize, false, (what, done, total) ->
                                main.post(() -> updateStatus.setText(total > 0
                                        ? String.format(Locale.CHINA,
                                                "下载更新包 %.0f%%(%.0f/%.0fMB)",
                                                done * 100.0 / total,
                                                done / 1048576.0,
                                                total / 1048576.0)
                                        : "下载更新包 " + (done / 1048576) + "MB")));
                main.post(() -> {
                    updateBusy = false;
                    updateButton.setEnabled(true);
                    updateButton.setText("安装 v" + r.version);
                    updateStatus.setText("v" + r.version
                            + " 下好了,点「安装」覆盖升级,数据不丢。");
                    updateStatus.setTextColor(BLUE_DEEP);
                    // 下一次点按钮直接安装,不再重下
                    updateButton.setOnClickListener(v -> installUpdate(dest));
                });
            } catch (Exception e) {
                main.post(() -> {
                    updateBusy = false;
                    updateButton.setEnabled(true);
                    long p = ModelDownload.partSize(dest);
                    updateStatus.setText("下载失败:" + e.getMessage()
                            + (p > 0 ? String.format(Locale.CHINA,
                                    "。已保留 %.0fMB,再点「下载」接着下",
                                    p / 1048576.0) : ""));
                    updateStatus.setTextColor(WARN);
                });
            }
        }, "update-download").start();
    }

    private void installUpdate(java.io.File apk) {
        if (Build.VERSION.SDK_INT >= 26
                && !getPackageManager().canRequestPackageInstalls()) {
            toast("先允许雪Touch安装应用,再回来点安装");
            startActivity(new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        Uri uri = Uri.parse("content://com.wulaxy.xueqingime.update/"
                + apk.getName());
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void refreshClipList() {
        if (clipList == null) return;
        clipList.removeAllViews();
        List<ClipboardData.Entry> entries = Prefs.clipboard(this);
        if (entries.isEmpty()) {
            TextView empty = text("还没有记录。", 13, SUB);
            empty.setPadding(dp(8), dp(6), dp(8), dp(6));
            clipList.addView(empty);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            TextView item = text(entries.get(i).text, 13.5f, INK);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            applyBubble(item, Color.WHITE, 16, 1);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            clipList.addView(item, lp);
        }
    }

    // ---------- 分组与行组件:无卡片,细分割线 ----------

    /**
     * 一个分类一页:左栏加分类钮,右侧加可滚动页面,点击切换。
     * root 参数保留旧调用形态,不再往长页里堆。
     */
    /** 词典分类行:序号 + 名称/例子 + 上下移 + 开关,排序后整表重建。 */
    private void buildDictRows() {
        if (dictList == null) return;
        dictList.removeAllViews();
        LinearLayout savedGroup = currentGroup;
        currentGroup = dictList;
        java.util.List<DictCats.Entry> entries =
                DictCats.parse(Prefs.dictConfig(this));
        for (int i = 0; i < entries.size(); i++) {
            DictCats.Entry e = entries.get(i);
            if (i > 0) divider(dictList);
            LinearLayout row = rowBase(dictList,
                    (i + 1) + "  " + DictCats.label(e.id),
                    DictCats.example(e.id));
            final String id = e.id;
            TextView up = text("↑", 14, i == 0 ? 0xFFC9D8EC : SUB);
            up.setGravity(Gravity.CENTER);
            up.setPadding(dp(8), dp(10), dp(4), dp(10));
            up.setOnClickListener(v -> {
                Prefs.setDictConfig(this,
                        DictCats.move(Prefs.dictConfig(this), id, -1));
                buildDictRows();
            });
            row.addView(up);
            TextView down = text("↓", 14,
                    i == entries.size() - 1 ? 0xFFC9D8EC : SUB);
            down.setGravity(Gravity.CENTER);
            down.setPadding(dp(4), dp(10), dp(8), dp(10));
            down.setOnClickListener(v -> {
                Prefs.setDictConfig(this,
                        DictCats.move(Prefs.dictConfig(this), id, 1));
                buildDictRows();
            });
            row.addView(down);
            Switch sw = new Switch(this);
            sw.setShowText(false);
            ColorStateList track = new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{BLUE, 0xFFC9D8EC});
            sw.setTrackTintList(track);
            sw.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
            sw.setChecked(e.enabled);
            sw.setOnCheckedChangeListener((b, checked) ->
                    Prefs.setDictConfig(this, DictCats.setEnabled(
                            Prefs.dictConfig(this), id, checked)));
            row.addView(sw);
        }
        currentGroup = savedGroup;
    }

    /**
     * 词典条目浏览区:字典排序预览做成真功能。搜拼音(weixin)
     * 或汉字(微信),看条目在字典里的真实顺序与词频分;三种
     * 看法——字典序(key 字母序、同音按分降序,文件原序)、
     * 分数高→低、分数低→高。数据懒加载:第一次进词典页才
     * 在后台读 assets/pinyin.txt,不拖设置页打开。
     */
    private void buildDictBrowse(LinearLayout body) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(11), dp(14), dp(12));
        applyBubble(wrap, Color.WHITE, 20, 2);
        TextView title = text("条目浏览", 14.5f, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(0, 0, 0, 0);
        title.setPadding(0, 0, 0, dp(8));
        wrap.addView(title);

        dictSearch = new EditText(this);
        dictSearch.setHint("搜拼音或汉字,如 weixin / 微信");
        dictSearch.setHintTextColor(0xFFA9BCD4);
        dictSearch.setTextColor(INK);
        dictSearch.setTextSize(13.5f);
        dictSearch.setSingleLine(true);
        dictSearch.setBackground(roundedBg(0xFFF2F7FD, 0, 12));
        dictSearch.setPadding(dp(12), dp(10), dp(12), dp(10));
        dictSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(
                    CharSequence s, int a, int b, int c) {
                main.removeCallbacks(dictSearchRun);
                main.postDelayed(dictSearchRun, 150);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        wrap.addView(dictSearch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.setMargins(0, dp(8), 0, dp(2));
        for (int i = 0; i < DictBrowse.SORT_LABELS.length; i++) {
            final int mode = i;
            TextView chip = text(DictBrowse.SORT_LABELS[i], 13, SUB);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(7), dp(6), dp(7));
            chip.setOnClickListener(v -> {
                dictSortMode = mode;
                paintDictSortChips();
                refreshDictBrowse();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMargins(dp(8), 0, 0, 0);
            chips.addView(chip, lp);
            dictSortChips.add(chip);
        }
        wrap.addView(chips, chipsLp);
        paintDictSortChips();

        dictBrowseStatus = text("进这一页才读词典…", 12, SUB);
        dictBrowseStatus.setPadding(dp(2), dp(6), dp(2), dp(4));
        wrap.addView(dictBrowseStatus);
        dictBrowseList = new LinearLayout(this);
        dictBrowseList.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(dictBrowseList);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        body.addView(wrap, lp);
    }

    /** 排序看法选中态:S2 蓝字+下划线,无底色(与全局选中态一致)。 */
    private void paintDictSortChips() {
        for (int i = 0; i < dictSortChips.size(); i++) {
            TextView chip = dictSortChips.get(i);
            boolean sel = i == dictSortMode;
            chip.setTextColor(sel ? BLUE_DEEP : SUB);
            chip.setTypeface(sel
                    ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    : Typeface.DEFAULT);
            int flags = chip.getPaintFlags();
            chip.setPaintFlags(sel
                    ? flags | Paint.UNDERLINE_TEXT_FLAG
                    : flags & ~Paint.UNDERLINE_TEXT_FLAG);
            // S2 无底色:只有按下瞬间浅蓝反馈,不做药丸底
            StateListDrawable chipBg = new StateListDrawable();
            chipBg.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(TINT, 0, 12));
            chipBg.addState(new int[]{}, roundedBg(0x00000000, 0, 12));
            chip.setBackground(chipBg);
        }
    }

    /** 第一次进词典页才后台读条目,读完按当前搜索词刷新。 */
    private void ensureDictBrowseLoaded() {
        if (dictRows != null || dictBrowseLoading) return;
        dictBrowseLoading = true;
        if (dictBrowseStatus != null) dictBrowseStatus.setText("读词典中…");
        new Thread(() -> {
            try {
                List<DictBrowse.Row> rows;
                try (InputStream in = getAssets().open("pinyin.txt")) {
                    rows = DictBrowse.parse(in);
                }
                try (InputStream in = getAssets().open("dict-cats.txt")) {
                    DictBrowse.applyCats(rows, in);
                } catch (Exception ignored) {
                    // 没有分类资产也照常浏览,只是不标分类
                }
                main.post(() -> {
                    dictRows = rows;
                    dictBrowseLoading = false;
                    refreshDictBrowse();
                });
            } catch (Exception e) {
                main.post(() -> {
                    dictBrowseLoading = false;
                    if (dictBrowseStatus != null) {
                        dictBrowseStatus.setText("词典读不出来:" + e.getMessage());
                    }
                });
            }
        }, "dict-browse-load").start();
    }

    /** 当前排序看法下的全表(算一次缓存,字典序就是原表)。 */
    private List<DictBrowse.Row> dictOrderedRows() {
        while (dictOrdered.size() <= dictSortMode) dictOrdered.add(null);
        List<DictBrowse.Row> ordered = dictOrdered.get(dictSortMode);
        if (ordered == null) {
            ordered = DictBrowse.sorted(dictRows, dictSortMode);
            dictOrdered.set(dictSortMode, ordered);
        }
        return ordered;
    }

    /** 按搜索词+排序看法刷新条目列表(最多露 60 条,总数照报)。 */
    private void refreshDictBrowse() {
        if (dictBrowseList == null) return;
        if (dictRows == null) {
            ensureDictBrowseLoaded();
            return;
        }
        String q = dictSearch == null ? "" : dictSearch.getText().toString();
        DictBrowse.Result r = DictBrowse.search(dictOrderedRows(), q, 60);
        // 状态行只报当下有用的:搜索时报命中,没搜时报全表规模
        if (DictBrowse.normalizeQuery(q).isEmpty()) {
            dictBrowseStatus.setText(String.format(Locale.CHINA,
                    "共 %,d 个拼音 · %,d 条",
                    DictBrowse.keyCount(dictRows), dictRows.size()));
        } else {
            dictBrowseStatus.setText(String.format(Locale.CHINA,
                    "命中 %,d 条%s", r.total,
                    r.total > r.rows.size()
                            ? " · 显示前 " + r.rows.size() + " 条" : ""));
        }
        dictBrowseList.removeAllViews();
        if (r.rows.isEmpty()) {
            TextView empty = text("没找到。换个拼音或汉字试试。", 13, SUB);
            empty.setPadding(dp(2), dp(8), dp(2), dp(8));
            dictBrowseList.addView(empty);
            return;
        }
        for (int i = 0; i < r.rows.size(); i++) {
            DictBrowse.Row row = r.rows.get(i);
            if (i > 0) {
                View line = new View(this);
                line.setBackgroundColor(0xFFE3ECF6);
                dictBrowseList.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Math.max(1, dp(0.75f))));
            }
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(2), dp(7), dp(2), dp(7));
            TextView key = text(row.key, 13, BLUE_DEEP);
            key.setSingleLine(true);
            key.setEllipsize(TextUtils.TruncateAt.END);
            key.setPadding(0, 0, dp(8), 0);
            item.addView(key, new LinearLayout.LayoutParams(
                    dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView word = text(row.word, 15, INK);
            word.setPadding(0, 0, 0, 0);
            texts.addView(word);
            String cats = row.catLabels();
            TextView meta = text(String.format(Locale.CHINA,
                    "%.2f 分 · 同音第 %d%s", row.score, row.rankInKey,
                    cats.isEmpty() ? "" : " · " + cats), 11.5f, SUB);
            meta.setPadding(0, dp(1), 0, 0);
            texts.addView(meta);
            item.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            dictBrowseList.addView(item);
        }
    }

    private LinearLayout section(LinearLayout root, String name) {
        String shortName = name.replace("语音纠错", "纠错")
                .replace("剪贴板与同步", "同步");
        final int idx = settingPages.size();
        TextView tab = text(shortName, 13.5f, SUB);
        tab.setGravity(Gravity.CENTER);
        tab.setSingleLine(true);
        tab.setIncludeFontPadding(false);
        tab.setPadding(0, 0, 0, 0);
        tab.setOnClickListener(v -> selectSettingPage(idx));
        // 左栏一个浮岛容器,分类紧凑堆在顶部(44dp/项),不再被
        // 弹性间隔拉满整屏留大片空;选中蓝字+下划线无底色(S2)。
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        if (idx > 0) tabLp.setMargins(0, dp(2), 0, 0);
        settingRail.addView(tab, tabLp);
        settingTabs.add(tab);

        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setClipChildren(false);
        page.setClipToPadding(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(dp(10), dp(2), dp(14), dp(24));
        page.addView(body);
        page.setVisibility(View.GONE);
        settingPageBox.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        settingPages.add(page);
        // 本页行分组:一个白色悬浮容器,行在里面发丝线分隔
        currentGroup = new LinearLayout(this);
        currentGroup.setOrientation(LinearLayout.VERTICAL);
        currentGroup.setPadding(dp(6), dp(6), dp(6), dp(6));
        currentGroup.setClipChildren(false);
        currentGroup.setClipToPadding(false);
        applyBubble(currentGroup, Color.WHITE, 20, 2);
        currentGroup.setVisibility(View.GONE); // 有行才露面(语音/关于无行)
        LinearLayout.LayoutParams groupLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        groupLp.setMargins(0, 0, 0, dp(12));
        body.addView(currentGroup, groupLp);
        return body;
    }

    private void selectSettingPage(int idx) {
        settingPage = idx;
        if (idx == dictPageIdx) ensureDictBrowseLoaded();
        for (int i = 0; i < settingPages.size(); i++) {
            settingPages.get(i).setVisibility(
                    i == idx ? View.VISIBLE : View.GONE);
            TextView tab = settingTabs.get(i);
            boolean sel = i == idx;
            tab.setTextColor(sel ? BLUE_DEEP : SUB);
            tab.setTypeface(sel
                    ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    : Typeface.DEFAULT);
            int flags = tab.getPaintFlags();
            tab.setPaintFlags(sel
                    ? flags | Paint.UNDERLINE_TEXT_FLAG
                    : flags & ~Paint.UNDERLINE_TEXT_FLAG);
            tab.setBackground(roundedBg(0x00000000, 0, 14));
        }
    }

    /** 分组容器内行间发丝线,左内缩与标题对齐。 */
    private void divider(LinearLayout body) {
        if (currentGroup == null) return;
        View line = new View(this);
        line.setBackgroundColor(0xFFE3ECF6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.75f)));
        lp.setMargins(dp(16), 0, dp(8), 0);
        currentGroup.addView(line, lp);
    }

    private LinearLayout rowBase(LinearLayout body, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(sub == null || sub.isEmpty() ? 52 : 60));
        row.setPadding(dp(14), dp(8), dp(10), dp(8));
        StateListDrawable rowBg = new StateListDrawable();
        rowBg.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, 0, 14));
        rowBg.addState(new int[]{}, roundedBg(0x00000000, 0, 14));
        row.setBackground(rowBg);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(title, 14.5f, INK);
        t.setPadding(0, 0, 0, 0);
        texts.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, 11.5f, SUB);
            s.setPadding(0, dp(2), dp(10), 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (currentGroup != null) currentGroup.setVisibility(View.VISIBLE);
        (currentGroup != null ? currentGroup : body).addView(row, lp);
        return row;
    }

    private void switchRow(LinearLayout body, String title, String sub,
                           BooleanSupplier get, Consumer<Boolean> set) {
        LinearLayout row = rowBase(body, title, sub);
        Switch sw = new Switch(this);
        sw.setShowText(false);
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{BLUE, 0xFFC9D8EC});
        sw.setTrackTintList(track);
        sw.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        sw.setChecked(get.getAsBoolean());
        sw.setOnCheckedChangeListener((b, checked) -> set.accept(checked));
        row.addView(sw);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    private void cycleRow(LinearLayout body, String title, String sub,
                          Supplier<String> get, Supplier<String> cycle) {
        cycleRowDyn(body, title, sub == null ? null : () -> sub, get, cycle);
    }

    /** 副标题随档位变的循环行(如候选排序四档各一句说明)。 */
    private void cycleRowDyn(LinearLayout body, String title,
                          Supplier<String> sub, Supplier<String> get,
                          Supplier<String> cycle) {
        LinearLayout row = rowBase(body, title, sub == null ? null : sub.get());
        TextView value = text(get.get(), 13.5f, BLUE_DEEP);
        value.setPadding(dp(6), 0, dp(2), 0);
        row.addView(value);
        TextView arrow = text(" ›", 15, 0xFFA9BCD4);
        arrow.setPadding(0, 0, 0, 0);
        row.addView(arrow);
        row.setOnClickListener(v -> {
            value.setText(cycle.get());
            if (sub != null && row.getChildAt(0) instanceof LinearLayout) {
                LinearLayout texts = (LinearLayout) row.getChildAt(0);
                if (texts.getChildCount() > 1
                        && texts.getChildAt(1) instanceof TextView) {
                    ((TextView) texts.getChildAt(1)).setText(sub.get());
                }
            }
        });
    }

    /** 返回右侧状态文字控件。 */
    private TextView actionRow(LinearLayout body, String title,
                               View.OnClickListener click) {
        LinearLayout row = rowBase(body, title, null);
        TextView value = text("", 12.5f, SUB);
        value.setPadding(dp(6), 0, dp(2), 0);
        row.addView(value);
        TextView arrow = text(" ›", 15, 0xFFA9BCD4);
        arrow.setPadding(0, 0, 0, 0);
        row.addView(arrow);
        row.setOnClickListener(click);
        return value;
    }

    private GradientDrawable roundedBg(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(fill);
        if (stroke != 0) g.setStroke(Math.max(1, dp(0.75f)), stroke);
        return g;
    }

    /** 页面底:一层很浅的蓝灰,分组容器靠它浮起来,不用渐变。 */
    private GradientDrawable pageBackground() {
        return roundedBg(0xFFF0F4FA, 0, 0);
    }

    /** 悬浮容器:圆角 20 + 极淡描边 + 一层轻阴影,按下时浅蓝。 */
    private void applyBubble(View v, int fill, float radiusDp, float elevationDp) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, BUBBLE_STROKE, radiusDp));
        sd.addState(new int[]{}, roundedBg(fill, BUBBLE_STROKE, radiusDp));
        v.setBackground(sd);
        v.setElevation(dp(elevationDp));
        v.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        v.setClipToOutline(false);
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    /** 分组内说明:小字,不抢行。 */
    private TextView note(LinearLayout body, String s) {
        TextView t = text(s, 12, SUB);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(10));
        body.addView(t, lp);
        return t;
    }

    /** 操作结果状态行,空时不占高。 */
    private TextView statusText(LinearLayout body) {
        TextView t = text("", 12.5f, BLUE_DEEP);
        t.setPadding(dp(6), dp(4), dp(6), dp(8));
        body.addView(t);
        return t;
    }

    /** 一排按钮平分宽度,不再整排堆叠。 */
    private void buttonRow(LinearLayout body, Button... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, dp(2), 0, dp(10));
        row.setLayoutParams(rp);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            if (i > 0) p.setMargins(dp(8), 0, 0, 0);
            row.addView(buttons[i], p);
        }
        body.addView(row);
    }

    private Button button(String s, boolean primary, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(13.5f);
        b.setTextColor(primary ? Color.WHITE : INK);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        StateListDrawable sd = new StateListDrawable();
        if (primary) {
            sd.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(BLUE_DEEP, 0, 16));
            sd.addState(new int[]{}, roundedBg(BLUE, 0, 16));
        } else {
            sd.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(0xFFDCE9F7, BUBBLE_STROKE, 16));
            sd.addState(new int[]{}, roundedBg(Color.WHITE, BUBBLE_STROKE, 16));
        }
        b.setBackground(sd);
        b.setElevation(dp(primary ? 2 : 1));
        b.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        b.setClipToOutline(false);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(click);
        return b;
    }

    /** 输入框气泡:标签和输入区收进同一个白气泡,内层浅蓝圆角。 */
    private EditText field(LinearLayout body, String label, String value,
                           boolean password) {
        LinearLayout wrap = fieldBubble(body, label);
        EditText e = new EditText(this);
        e.setHint(label);
        e.setHintTextColor(0xFFA9BCD4);
        e.setText(value);
        e.setTextColor(INK);
        e.setTextSize(13.5f);
        e.setSingleLine(true);
        e.setBackground(roundedBg(0xFFF2F7FD, 0, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        if (password) {
            e.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        wrap.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private EditText promptField(LinearLayout body, String label, String value,
                                 String hint, int minLines) {
        LinearLayout wrap = fieldBubble(body, label);
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(0xFFA9BCD4);
        e.setText(value);
        e.setTextColor(INK);
        e.setTextSize(13.5f);
        e.setSingleLine(false);
        e.setMinLines(minLines);
        e.setGravity(Gravity.TOP);
        e.setBackground(roundedBg(0xFFF2F7FD, 0, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        wrap.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private LinearLayout fieldBubble(LinearLayout body, String label) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(11), dp(14), dp(12));
        applyBubble(wrap, Color.WHITE, 20, 2);
        TextView lab = text(label, 11.5f, SUB);
        lab.setPadding(dp(2), 0, dp(2), dp(6));
        wrap.addView(lab);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        body.addView(wrap, lp);
        return wrap;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
