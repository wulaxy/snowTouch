import com.wulaxy.xueqingime.CategoryPicker;
import com.wulaxy.xueqingime.DictCats;
import com.wulaxy.xueqingime.EmojiData;
import com.wulaxy.xueqingime.Theme;
import com.wulaxy.xueqingime.TopBarLogic;
import com.wulaxy.xueqingime.UpdateCheck;
import java.nio.file.Files;
import java.nio.file.Paths;

/** SNOW-8 功能页面点击逻辑与 UI 协调性自测:纯逻辑 + 源码接线。 */
public class UiCoherenceSelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        System.out.println(what + " -> " + got);
        if (expect == null ? got != null : !expect.equals(got)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    /** 取从 start 到 end 之间的源码片段,找不到直接失败。 */
    static String slice(String text, String start, String end) {
        int a = text.indexOf(start);
        if (a < 0) throw new AssertionError("源码缺少起点:" + start);
        int b = text.indexOf(end, a + start.length());
        if (b < 0) throw new AssertionError("源码缺少终点:" + end);
        return text.substring(a, b);
    }

    public static void main(String[] args) throws Exception {
        // 1. 松手吸附提交规则:只有 SETTLE 模式且选中确实变了才提交
        check("SETTLE 选中变化才提交",
                CategoryPicker.shouldCommitOnSnap(true, 2, 1));
        check("SETTLE 点当前项不重复提交",
                !CategoryPicker.shouldCommitOnSnap(true, 2, 2));
        check("IMMEDIATE 吸附不重复提交",
                !CategoryPicker.shouldCommitOnSnap(false, 2, 1));
        check("IMMEDIATE 同项不提交",
                !CategoryPicker.shouldCommitOnSnap(false, 2, 2));

        // 2. 四宫格应用内容选中态:非自动档才高亮
        check("自动档不高亮", !TopBarLogic.appContentSelected(0));
        check("抬高档高亮", TopBarLogic.appContentSelected(1));
        check("遮盖档高亮", TopBarLogic.appContentSelected(2));
        check("怪值回退抬高档视为选中",
                TopBarLogic.appContentSelected(-99)
                        && TopBarLogic.appContentSelected(99));

        // 3. 词典分类到头判定:首项不能上移、末项不能下移
        String raw = "net,game,tech,life,place,person,culture,pro";
        check("首项不能上移", !DictCats.canMove(raw, "net", -1));
        check("首项可下移", DictCats.canMove(raw, "net", 1));
        check("中间项可上移", DictCats.canMove(raw, "game", -1));
        check("中间项可下移", DictCats.canMove(raw, "game", 1));
        check("末项可上移", DictCats.canMove(raw, "pro", -1));
        check("末项不能下移", !DictCats.canMove(raw, "pro", 1));
        check("残缺配置自动补齐后可移动",
                !DictCats.canMove("net", "net", -1)
                        && DictCats.canMove("net", "net", 1)
                        && DictCats.canMove("net", "pro", -1)
                        && !DictCats.canMove("net", "pro", 1));
        check("未知分类不可移动",
                !DictCats.canMove(raw, "unknown", 1));
        check("关掉的分类仍可调整顺序",
                DictCats.canMove("net:0,game:0,tech:0,life:0,place:0,person:0,culture:0,pro:0",
                        "net", 1));

        // 4. SwipePickView:外层触摸跟踪、不抢手指、提交基准、选中态
        String swipe = src(
                "src/com/wulaxy/xueqingime/SwipePickView.java");
        check("外层统一跟踪触摸",
                swipe.contains("public boolean dispatchTouchEvent(MotionEvent e)")
                        && swipe.contains("case MotionEvent.ACTION_DOWN:")
                        && swipe.contains("case MotionEvent.ACTION_UP:")
                        && swipe.contains("case MotionEvent.ACTION_CANCEL:"));
        check("外层触摸标记 touching", swipe.contains("touching = true")
                && swipe.contains("touching = false"));
        check("程序设定同步提交基准",
                slice(swipe, "private void setSelectedInternal",
                        "public int selected()").contains("lastCommitted = selected;"));
        check("程序居中守卫触摸中不抢",
                swipe.contains("if (centerIt && !touching) center(selected, false);"));
        check("吸附守卫触摸中不抢",
                swipe.contains("if (touching || getWidth() <= 0) return;"));
        check("回正守卫触摸中不抢",
                swipe.contains("if (touching || !laidOut || getWidth() <= 0) return;"));
        check("吸附提交走纯逻辑",
                swipe.contains("CategoryPicker.shouldCommitOnSnap("));
        check("提交前取消待吸附",
                slice(swipe, "private void commitIndex",
                        "private void styleSelected")
                        .contains("main.removeCallbacks(snap);"));
        check("选项暴露无障碍选中状态",
                swipe.contains("t.setSelected(sel);"));

        // 5. ImeService:统一点击反馈、热区、选中态、跨页跳转
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        for (String[] m : new String[][]{
                {"toolButton", "private TextView toolButton",
                        "return t;"},
                {"iconButton", "private View iconButton",
                        "return f;"},
                {"clipSelectTextButton", "private TextView clipSelectTextButton",
                        "return t;"},
                {"clipActionRow", "private TextView clipActionRow",
                        "return t;"},
                {"funcTile", "private LinearLayout funcTile",
                        "return tile;"}}) {
            String body = slice(ime, m[1], m[2]);
            check("统一反馈:" + m[0], body.contains("vibrate();")
                    && body.contains("click.onClick(v);"));
        }
        check("图标钮有内容描述",
                ime.contains("iconButtonDesc(type)")
                        && ime.contains("case IconView.EDIT: return \"编辑\""));
        check("候选点击有反馈",
                slice(ime, "private TextView candidateView",
                        "private void addPreviewRow").contains("vibrate();"));
        check("大写锁定有反馈",
                slice(ime, "shift.setOnKey((id, gesture) -> {",
                        "row.addView(shift").contains("vibrate();"));
        check("编辑底行有反馈",
                ime.contains("editClear")
                        && slice(ime, "private void editClear",
                        "private void").contains("vibrate();"));
        check("表情搜索清空有反馈",
                slice(ime, "clear.setOnClickListener(v -> {",
                        "field.addView(clear").contains("vibrate();"));
        check("表情搜索清空仅查询非空显示",
                ime.contains("emojiSearchClear.setVisibility(")
                        && ime.contains("emojiQuery.length() > 0 ? View.VISIBLE : View.INVISIBLE"));
        check("候选网格首选改蓝框",
                ime.contains("dp(CategoryPicker.BOX_STROKE_DP)")
                        && ime.contains("dp(CategoryPicker.SEL_RADIUS_DP)"));
        check("候选网格点击有反馈",
                slice(ime, "} else if (pressedIdx >= 0",
                        "pressedIdx = -1;").contains("vibrate();"));
        check("搜索框高 40dp",
                ime.contains("dp(Theme.MIN_TOUCH_DP), dp(Theme.MIN_TOUCH_DP)"));
        check("翻译语言框三槽等分",
                ime.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 27f")
                        && !ime.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 32f"));
        check("上屏胶囊触控 36dp 视觉 26dp",
                ime.contains("new android.graphics.drawable.InsetDrawable(")
                        && ime.contains("pressBg(BLUE, BLUE_DEEP, 999), 0, dp(5), 0, dp(5))")
                        && ime.contains("dp(52), dp(36)"));
        check("语音结果下排 38dp",
                ime.contains("bp = new LinearLayout.LayoutParams(")
                        && ime.contains("dp(Math.max(60, avail)), dp(38))"));
        check("剪贴板浮层宽度钳制",
                ime.contains("private int clipOverlayBoxWidth(int wantDp)")
                        && ime.contains("clipOverlayBoxWidth(248)")
                        && ime.contains("clipOverlayBoxWidth(292)"));
        check("剪贴板选中卡片蓝框",
                ime.contains("private StateListDrawable clipCardBg(boolean selected)")
                        && ime.contains("card.setSelected(selected);"));
        check("繁简切换先刷新候选再回显",
                slice(ime, "private void toggleTraditional()",
                        "// ----- 编辑面板")
                        .indexOf("updateCandidates();")
                        < slice(ime, "private void toggleTraditional()",
                        "// ----- 编辑面板")
                        .indexOf("setStatus(traditional"));
        check("设置跳转带目标页",
                ime.contains("private void openSettings(int page)")
                        && ime.contains("i.putExtra(SettingsActivity.EXTRA_PAGE, page);"));
        check("设置跳转落点正确",
                ime.contains("openSettings(SettingsActivity.PAGE_ENABLE)")
                        && ime.contains("openSettings(SettingsActivity.PAGE_SYNC)")
                        && ime.contains("openSettings(SettingsActivity.PAGE_VOICE)")
                        && ime.contains("voiceNoticePage = SettingsActivity.PAGE_POLISH"));
        check("四宫格选中态走纯逻辑",
                ime.contains("TopBarLogic.appContentSelected(mode)")
                        && ime.contains("funcAppContentTile.setSelected(selected);")
                        && ime.contains("funcFloatingTile.setSelected(floating);"));
        check("顶栏按钮暴露选中态",
                ime.contains("translateTopBtn.setSelected(on);")
                        && ime.contains("tradTopBtn.setSelected(traditional);"));
        check("旋转后刷新四宫格选中态",
                slice(ime, "public void onConfigurationChanged",
                        "private ").contains("refreshFuncSwitches();"));

        // 6. SettingsActivity:页跳转、词典箭头、禁用态、色块热区、清空确认
        String settings = src(
                "src/com/wulaxy/xueqingime/SettingsActivity.java");
        eq("设置页 9 个一级分区", settings.split("section\\(root,", -1).length - 1, 9);
        check("页常量连续对应分区",
                settings.contains("public static final String EXTRA_PAGE = \"setting_page\";")
                        && settings.contains("PAGE_ENABLE = 0;")
                        && settings.contains("PAGE_KEYBOARD = 1;")
                        && settings.contains("PAGE_INPUT = 2;")
                        && settings.contains("PAGE_DICT = 3;")
                        && settings.contains("PAGE_VOICE = 4;")
                        && settings.contains("PAGE_POLISH = 5;")
                        && settings.contains("PAGE_SYNC = 6;")
                        && settings.contains("PAGE_DATA = 7;")
                        && settings.contains("PAGE_ABOUT = 8;"));
        check("支持带页打开与已开实例切页",
                settings.contains("getIntent().getIntExtra(EXTRA_PAGE, 0)")
                        && settings.contains("protected void onNewIntent(Intent intent)"));
        check("权限回调刷新启用状态",
                settings.contains("public void onRequestPermissionsResult("));
        check("词典箭头整行热区且到头不穿透",
                settings.contains("private TextView dictArrow(")
                        && settings.contains("DictCats.canMove(raw, id, -1)")
                        && settings.contains("DictCats.canMove(raw, id, 1)")
                        && settings.contains("t.setContentDescription(desc);")
                        && settings.contains("t.setAlpha(enabled ? 1f : 0.45f);")
                        && settings.contains("if (enabled) click.onClick(v);"));
        check("词典开关可无障碍读出",
                settings.contains("sw.setContentDescription(DictCats.label(e.id));"));
        check("主题色块热区 36dp 带按下蓝描边",
                slice(settings, "private void themeColorRow",
                        "private int colorAt")
                        .contains("dp(36), dp(36)")
                        && slice(settings, "private void themeColorRow",
                        "private int colorAt")
                        .contains("roundedBg(c, BLUE, 8)"));
        check("设置输入框不再重复 hint",
                !slice(settings, "private EditText field(LinearLayout body",
                        "private EditText promptField")
                        .contains("e.setHint(label)"));
        check("按钮有禁用态",
                slice(settings, "private Button button(String s",
                        "private ").contains("-android.R.attr.state_enabled")
                        && settings.contains("new ColorStateList("));
        check("开关行有内容描述",
                settings.contains("sw.setContentDescription(title);"));
        check("清空最近表情先确认",
                slice(settings, "\"清空最近表情\"",
                        "Prefs.clearRecentEmoji").contains("confirm("));
        check("设置页选中态暴露",
                settings.contains("tab.setSelected(sel);"));
        check("模型下载完成跟随当前设置页",
                settings.contains("private static SettingsActivity downloadOwner;")
                        && settings.contains("pendingDownloadKind")
                        && settings.contains("private static void finishDownload(")
                        && settings.contains("private void handleDownloadDone(")
                        && settings.contains("downloadUi = new java.lang.ref.WeakReference<>(this);"));

        // 7. 文档同步:本轮行为写进 LOGIC / README / 现状
        String logic = src("docs/LOGIC.md");
        check("LOGIC 记录滑动触摸跟踪",
                logic.contains("dispatchTouchEvent") || logic.contains("外层统一跟踪"));
        check("LOGIC 记录统一点击反馈与热区",
                logic.contains("点击反馈") || logic.contains("按键反馈"));
        check("README 记录设置页带目标页与热区",
                src("README.md").contains("设置页支持带目标页打开")
                        && src("README.md").contains("热区不小于 40dp"));
        check("现状记录 SNOW-8",
                src("docs/现状.md").contains("SNOW-8")
                        && src("docs/现状.md").contains("UiCoherenceSelfTest"));


        // 8. 本轮七条遗留项:统一弹窗主题、语音短 Toast、表情回车无操作、
        //    更新下载跟随、主题即时换色、语言框热区理由、遗留代码清理
        java.io.File srcDir = new java.io.File("src/com/wulaxy/xueqingime");
        int builders = 0;
        String builderFile = "";
        java.io.File[] srcFiles = srcDir.listFiles((d, n) -> n.endsWith(".java"));
        if (srcFiles != null) {
            for (java.io.File f : srcFiles) {
                String t = new String(Files.readAllBytes(f.toPath()), "UTF-8");
                int c = t.split("new AlertDialog.Builder", -1).length - 1;
                if (c > 0) {
                    builders += c;
                    builderFile = f.getName();
                }
            }
        }
        eq("全仓库 AlertDialog 构建点唯一", builders, 1);
        eq("AlertDialog 统一走 ThemeDialog", builderFile, "ThemeDialog.java");
        String dialog = src("src/com/wulaxy/xueqingime/ThemeDialog.java");
        check("统一弹窗取主题色板",
                dialog.contains("Theme.CARD") && dialog.contains("Theme.LINE")
                        && dialog.contains("Theme.INK") && dialog.contains("Theme.MUTED")
                        && dialog.contains("Theme.BLUE_DEEP"));
        check("统一弹窗设置卡片底/标题/正文/按钮",
                dialog.contains("setBackgroundDrawable(cardBg(context))")
                        && dialog.contains("android.R.id.message")
                        && dialog.contains("AlertDialog.BUTTON_POSITIVE")
                        && dialog.contains("AlertDialog.BUTTON_NEGATIVE"));
        check("设置页确认弹窗走统一主题",
                settings.contains("ThemeDialog.show(this, title, msg, ok);")
                        && !settings.contains("new AlertDialog.Builder")
                        && !ime.contains("AlertDialog"));

        check("语音阻断 Toast 改短", !ime.contains("Toast.LENGTH_LONG")
                && ime.contains("Toast.makeText(this, \"先在设置里给麦克风权限\", Toast.LENGTH_SHORT)")
                && ime.contains("Toast.makeText(this, blocked, Toast.LENGTH_SHORT)"));
        check("设置页无长时 Toast", !settings.contains("Toast.LENGTH_LONG"));

        check("表情回车空查询无操作", EmojiData.enterCommit(null) == null
                && EmojiData.enterCommit("") == null
                && EmojiData.enterCommit("   ") == null);
        java.util.List<String> emojiHits = EmojiData.search("笑");
        check("表情回车有查询命中取第一条", !emojiHits.isEmpty()
                && emojiHits.get(0).equals(EmojiData.enterCommit("笑")));
        check("表情回车没命中无操作", EmojiData.enterCommit("zzzz不存在") == null);
        String enterBody = slice(ime, "private void onEnter()", "private void onBackspace()");
        check("表情回车走纯逻辑且空查询不直接提交",
                enterBody.contains("EmojiData.enterCommit(emojiQuery.toString())")
                        && !enterBody.contains("EmojiData.search(emojiQuery.toString())"));

        eq("更新动作:进行中不重复", UpdateCheck.action(true, false, false, false), UpdateCheck.ACTION_NONE);
        eq("更新动作:下载中优先不触发", UpdateCheck.action(false, true, true, true), UpdateCheck.ACTION_NONE);
        eq("更新动作:已下好先安装", UpdateCheck.action(false, false, true, true), UpdateCheck.ACTION_INSTALL);
        eq("更新动作:有新版先下载", UpdateCheck.action(false, false, false, true), UpdateCheck.ACTION_DOWNLOAD);
        eq("更新动作:否则检查", UpdateCheck.action(false, false, false, false), UpdateCheck.ACTION_CHECK);
        eq("更新按钮文案:下载中", UpdateCheck.actionLabel(UpdateCheck.ACTION_NONE, false, true, "1", "2"), "下载中…");
        eq("更新按钮文案:检查中", UpdateCheck.actionLabel(UpdateCheck.ACTION_NONE, true, false, "1", "2"), "检查中…");
        eq("更新按钮文案:安装", UpdateCheck.actionLabel(UpdateCheck.ACTION_INSTALL, false, false, "0.1.0", ""), "安装 v0.1.0");
        eq("更新按钮文案:下载", UpdateCheck.actionLabel(UpdateCheck.ACTION_DOWNLOAD, false, false, "", "0.2.0"), "下载 v0.2.0");
        eq("更新按钮文案:检查", UpdateCheck.actionLabel(UpdateCheck.ACTION_CHECK, false, false, "", ""), "检查更新");
        check("更新状态静态跟随字段",
                settings.contains("private static boolean updateChecking;")
                        && settings.contains("private static boolean updateDownloading;")
                        && settings.contains("private static UpdateCheck.Release pendingUpdate;")
                        && settings.contains("private static UpdateCheck.Release readyUpdate;")
                        && settings.contains("private static java.io.File readyUpdateApk;")
                        && settings.contains("private static String updateStatusText = \"\";")
                        && settings.contains("private static String pendingUpdateNotice = \"\";")
                        && settings.contains("private static java.lang.ref.WeakReference<SettingsActivity> updateUi;"));
        check("更新区按静态状态恢复",
                slice(settings, "private void refreshAll()", "private String clipSyncText()").contains("applyUpdateUi();")
                        && slice(settings, "protected void onResume()", "protected void onPause()").contains("updateUi = new java.lang.ref.WeakReference<>(this);")
                        && slice(settings, "protected void onResume()", "protected void onPause()").contains("pendingUpdateNotice")
                        && slice(settings, "protected void onPause()", "protected void onDestroy()").contains("updateUi = null;")
                        && slice(settings, "protected void onDestroy()", "protected void onSaveInstanceState").contains("updateUi = null;"));
        String updateBlock = slice(settings, "private void onUpdateButton()", "private void installUpdate");
        check("更新按钮统一按状态走检查/下载/安装",
                updateBlock.contains("UpdateCheck.action(updateChecking, updateDownloading,")
                        && updateBlock.contains("UpdateCheck.ACTION_INSTALL")
                        && updateBlock.contains("UpdateCheck.ACTION_DOWNLOAD")
                        && updateBlock.contains("UpdateCheck.ACTION_CHECK")
                        && slice(settings, "private void applyUpdateUi()", "private void onUpdateButton()").contains("UpdateCheck.actionLabel(")
                        && !settings.contains("updateButton.setOnClickListener(v -> installUpdate"));
        String checkBlock = slice(settings, "private void checkUpdate()", "private void downloadUpdate()");
        String downloadBlock = slice(settings, "private void downloadUpdate()", "private void installUpdate");
        check("更新检查/下载线程只改静态状态再通知当前页",
                !checkBlock.contains("updateStatus.setText(")
                        && !checkBlock.contains("updateButton.")
                        && !downloadBlock.contains("updateStatus.setText(")
                        && !downloadBlock.contains("updateButton.")
                        && downloadBlock.contains("notifyUpdateUi();")
                        && downloadBlock.contains("readyUpdateApk = dest;")
                        && downloadBlock.contains("pendingUpdateNotice"));

        check("主题提交后设置页立即换色并保留当前页",
                slice(settings, "private void applyMaterialChoice", "private void applyThemeChoice").contains("recreate();")
                        && slice(settings, "private void applyThemeChoice", "private void previewTheme").contains("recreate();")
                        && slice(settings, "private void saveCustomTheme", "private void resetTheme").contains("recreate();")
                        && slice(settings, "private void resetTheme", "private static int ccSafe").contains("recreate();")
                        && settings.contains("protected void onSaveInstanceState(Bundle outState)")
                        && settings.contains("outState.putInt(STATE_PAGE, settingPage);")
                        && settings.contains("savedInstanceState.containsKey(STATE_PAGE)"));

        check("翻译语言框受 81dp 恒高限制保持三槽均分",
                TopBarLogic.TOPBAR_DP == 81
                        && TopBarLogic.RIGHT_BTN_W_DP >= Theme.MIN_TOUCH_DP
                        && 3 * Theme.MIN_TOUCH_DP > TopBarLogic.TOPBAR_DP
                        && ime.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 27f")
                        && !ime.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 40f"));

        String top = src("src/com/wulaxy/xueqingime/TopBarLogic.java");
        check("未使用遗留面板按钮已清理",
                !ime.contains("private TextView panelButton")
                        && !ime.contains("private TextView gridButton")
                        && !ime.contains("private LinearLayout buttonRow("));
        check("未使用导航栈遗留类已清理",
                !top.contains("NavStack") && !top.contains("Snapshot")
                        && !top.contains("PANEL_NONE")
                        && !src("tools/TopBarSelfTest.java").contains("NavStack"));
        check("LOGIC 记录本轮七项",
                logic.contains("ThemeDialog") && logic.contains("enterCommit")
                        && logic.contains("UpdateCheck.action/actionLabel")
                        && logic.contains("recreate()")
                        && logic.contains("LENGTH_SHORT")
                        && logic.contains("panelButton")
                        && logic.contains("120dp")
                        && logic.contains("InsetDrawable"));
        check("README/现状记录本轮补齐",
                src("README.md").contains("ThemeDialog")
                        && src("README.md").contains("更新检查与 APK 下载状态切出设置再回来仍保留")
                        && src("docs/现状.md").contains("SNOW-13")
                        && src("docs/现状.md").contains("ThemeDialog"));

        System.out.println("UICOHeRENCE_SELFTEST_OK");
    }
}
