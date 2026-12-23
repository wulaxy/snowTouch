import com.wulaxy.xueqingime.ImeSettings;
import com.wulaxy.xueqingime.TopBarLogic;
import java.util.List;

/** ∧○∨ 状态栈/拖动跟手/高度真统一/空闲混排自测(0.0.20)。 */
public class TopBarSelfTest {
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    static TopBarLogic.Snapshot snap(int panel, float body) {
        return new TopBarLogic.Snapshot(panel, body, false, "", 0,
                false, false, "");
    }

    public static void main(String[] args) {
        // 点击判定:小位移算点击,拖动跟手
        check(TopBarLogic.isHandleTap(0), "tap 0");
        check(TopBarLogic.isHandleTap(9.9f), "tap 9.9");
        check(!TopBarLogic.isHandleTap(10), "drag 10");
        check(!TopBarLogic.isHandleTap(80), "drag 80");

        // 拖动连续高度:跟随位移,下限默认 0.8,上限总高屏幕 70%
        float def = 219f;
        float min = TopBarLogic.minBodyDp(def);
        check(Math.abs(min - 175.2f) < 0.01f, "min 0.8x");
        float max = TopBarLogic.maxBodyDp(def, 800f);
        check(Math.abs(TopBarLogic.totalHeightDp(max) - 560f) < 0.01f,
                "max total 70% screen");
        check(TopBarLogic.dragBodyDp(def, -50, min, max) == def + 50,
                "drag up follows");
        check(TopBarLogic.dragBodyDp(def, 30, min, max) == def - 30,
                "drag down follows");
        check(TopBarLogic.dragBodyDp(def, 500, min, max) == min,
                "drag clamp min");
        check(TopBarLogic.dragBodyDp(def, -500, min, max) == max,
                "drag clamp max");
        check(TopBarLogic.maxBodyDp(def, 300f) == def,
                "small screen max at least default");

        // 手势意图(0.0.24):时长+停留,短暂甩动无停留才关闭
        check(TopBarLogic.decideHandleRelease(5, 5, 80, 0, 2000)
                == TopBarLogic.HANDLE_INTENT_TAP, "small move tap reset height");
        // 短甩无停留:极短时间快速下移松手,末段速度不衰减 -> 关闭
        check(TopBarLogic.decideHandleRelease(60, 60, 120, 0, 800)
                == TopBarLogic.HANDLE_INTENT_CLOSE_FLING,
                "short fling no dwell closes");
        check(TopBarLogic.decideHandleRelease(40, 40, 180, 10, 350)
                == TopBarLogic.HANDLE_INTENT_CLOSE_FLING,
                "fling at duration edge closes");
        // 短拖有停留:时长短但停了一下 -> 调整,不关闭
        check(TopBarLogic.decideHandleRelease(60, 60, 160, 80, 800)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "short drag with dwell resize");
        // 快拖后停住松手:末段速度衰减+停留 -> 调整
        check(TopBarLogic.decideHandleRelease(80, 80, 300, 120, 0)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "fast then held resize");
        check(TopBarLogic.decideHandleRelease(80, 80, 150, 90, 50)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "fast then stop short resize");
        // 长拖:时长超了哪怕速度快也不关闭
        check(TopBarLogic.decideHandleRelease(120, 120, 600, 0, 1200)
                == TopBarLogic.HANDLE_INTENT_RESIZE, "long drag resize");
        // 慢拖过下限多远都只压缩停住,不关闭
        check(TopBarLogic.decideHandleRelease(300, 300, 900, 0, 200)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "slow drag past min never closes");
        check(TopBarLogic.decideHandleRelease(500, 500, 2000, 0, 0)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "slow drag far never closes");
        // 位移太短/向上甩不关闭
        check(TopBarLogic.decideHandleRelease(20, 20, 80, 0, 2000)
                == TopBarLogic.HANDLE_INTENT_RESIZE,
                "fast but too short no close");
        check(TopBarLogic.decideHandleRelease(80, -80, 100, 0, 2000)
                == TopBarLogic.HANDLE_INTENT_RESIZE, "fling up no close");
        // 停留计算:移动后停住算停留,按下先停再甩不算
        long dwellHeld = TopBarLogic.handleDwellMs(
                new long[]{0, 40, 80, 200, 260},
                new float[]{0, 30, 60, 61, 61});
        check(dwellHeld >= 150, "dwell after move " + dwellHeld);
        long dwellFling = TopBarLogic.handleDwellMs(
                new long[]{0, 90, 130, 170},
                new float[]{0, 2, 35, 70});
        check(dwellFling < TopBarLogic.HANDLE_DWELL_MS,
                "press pause then fling no dwell " + dwellFling);
        long dwellShort = TopBarLogic.handleDwellMs(
                new long[]{0, 30, 60, 140, 160},
                new float[]{0, 25, 45, 46, 60});
        check(dwellShort >= TopBarLogic.HANDLE_DWELL_MS,
                "short drag pause dwell " + dwellShort);
        // 接近关闭提示同步:时长内无停留才预警,超时/停留熄灭
        check(TopBarLogic.nearHandleCloseZone(40, 100, 0, 700),
                "fling warn");
        check(!TopBarLogic.nearHandleCloseZone(40, 300, 0, 700),
                "overtime no warn");
        check(!TopBarLogic.nearHandleCloseZone(40, 120, 80, 700),
                "dwell no warn");
        check(!TopBarLogic.nearHandleCloseZone(300, 900, 0, 200),
                "slow to min no warn");
        check(!TopBarLogic.nearHandleCloseZone(10, 60, 0, 2000),
                "short fast no warn");
        // 近窗口速度:快甩算得出,拖住停住再松手归零
        float vFast = TopBarLogic.recentVelocityDpPerSec(
                new long[]{0, 50, 100}, new float[]{0, 40, 90}, 100, 120);
        check(vFast > 800, "recent velocity fast " + vFast);
        float vHeld = TopBarLogic.recentVelocityDpPerSec(
                new long[]{0, 50, 100}, new float[]{0, 40, 90}, 400, 120);
        check(vHeld == 0, "held still velocity zero");

        // 左侧四键 2 列×2 行(编辑/译、表情/剪贴板):每键
        // 32×40.5,左侧总宽 64;412 屏第二行中段 302
        check(TopBarLogic.LEFT_COLS == 2 && TopBarLogic.LEFT_ROWS == 2,
                "left keys 2x2");
        check(TopBarLogic.ICON_W_DP == 32, "left icon width 32");
        check(TopBarLogic.ICON_H_DP == 40
                && Math.abs(TopBarLogic.ICON_H_DP * TopBarLogic.LEFT_ROWS
                        - TopBarLogic.TOPBAR_DP) <= 1,
                "left icon height 40x2~=topbar");
        check(TopBarLogic.LEFT_BLOCK_W_DP == 64, "left block 64");
        check(TopBarLogic.SECTION_DIVIDER_W_DP == 1,
                "section divider slot 1dp");
        // 顶部格子线一套:同色同粗,竖线贯通两行上下内缩8
        check(TopBarLogic.TOP_DIVIDER_THICKNESS_DP == 0.5f
                && TopBarLogic.TOP_DIVIDER_INSET_DP == 8
                && TopBarLogic.TOP_DIVIDER_V_LEN_DP
                        == TopBarLogic.TOPBAR_DP - 16,
                "top divider grid spec");
        check(TopBarLogic.rowContentAvailDp(412, 0) == 302,
                "row2 avail 302");
        check(TopBarLogic.rowContentAvailDp(412, 38) == 264,
                "row1 avail with pinyin at end 264");
        // 左对齐:两行首词左边缘同 x,贴左分割线(边距2+左侧64+线1)
        check(TopBarLogic.CONTENT_LEFT_X_DP == 67,
                "content left x 67 both rows");

        // 状态栈:逐步回退,同状态不重复压,栈空返回 null(收起)
        TopBarLogic.NavStack nav = new TopBarLogic.NavStack();
        check(nav.pop() == null, "empty pop null");
        nav.push(snap(TopBarLogic.PANEL_NONE, def));
        nav.push(snap(TopBarLogic.PANEL_EMOJI, def));
        nav.push(snap(TopBarLogic.PANEL_EMOJI, def)); // 同状态去重
        check(nav.size() == 2, "dedupe same state");
        nav.push(new TopBarLogic.Snapshot(TopBarLogic.PANEL_NONE, def + 88,
                true, "你好", 2, true, false, ""));
        check(nav.size() == 3, "push translate state");
        TopBarLogic.Snapshot s1 = nav.pop();
        check(s1.translate && s1.translateSource.equals("你好")
                && s1.translatePair == 2 && s1.translateDirLocked
                && s1.translateTopLang == 0 && s1.translateBottomLang == 2
                && s1.translateInputRow == 0
                && s1.bodyDp == def + 88, "pop translate+pair+height");
        // 双行槽位快照:上日下英焦点下行原样恢复
        TopBarLogic.Snapshot slot = new TopBarLogic.Snapshot(
                TopBarLogic.PANEL_NONE, def, true, "hello", -1, true,
                2, 1, 1, false, "");
        check(slot.translateTopLang == 2 && slot.translateBottomLang == 1
                && slot.translateInputRow == 1, "translate slots snapshot");
        check(nav.pop().panel == TopBarLogic.PANEL_EMOJI, "pop emoji");
        check(nav.pop().panel == TopBarLogic.PANEL_NONE, "pop keyboard");
        check(nav.pop() == null, "stack empty again");

        // 高度真统一:四档键盘高度 × 全部页面,默认总高像素一致;
        // 栏/结果区在 body 内挤压键盘区,stack+bar+results == body
        for (int i = 0; i < ImeSettings.HEIGHT_SCALE.length; i++) {
            int body = TopBarLogic.panelHeightDp(i);
            check(body == 4 * ImeSettings.keyHeightDp(i) + 27,
                    "panel height idx " + i);
            float total = -1;
            for (int page = 0; page < TopBarLogic.PAGE_COUNT; page++) {
                float t = TopBarLogic.totalHeightDp(body);
                if (total < 0) total = t;
                check(t == total, "page total equal idx " + i
                        + " page " + page);
                float parts = TopBarLogic.pageBarDp(page)
                        + TopBarLogic.pageSearchResultsDp(page, body)
                        + TopBarLogic.pageStackDp(page, body);
                check(Math.abs(parts - body) < 0.01f,
                        "page parts sum body idx " + i + " page " + page);
                check(TopBarLogic.pageStackDp(page, body) > 40,
                        "stack usable idx " + i + " page " + page);
            }
            // 翻译复用顶栏两行不占 body(0.0.28),键盘区不被挤压
            check(TopBarLogic.pageBarDp(TopBarLogic.PAGE_TRANSLATE) == 0,
                    "translate no bar idx " + i);
            check(TopBarLogic.pageStackDp(TopBarLogic.PAGE_TRANSLATE, body)
                    == body, "translate stack full idx " + i);
            check(TopBarLogic.pageBarDp(TopBarLogic.PAGE_EMOJI_SEARCH)
                    == 0, "search in topbar idx " + i);
        }
        check(TopBarLogic.panelHeightDp(1) == 219, "standard panel 219");
        check(TopBarLogic.totalHeightDp(219) == 81 + 1 + 219 + 16,
                "standard total");

        // 短语解析:空行丢弃、空配置回默认、上限 12
        List<String> defP = TopBarLogic.parsePhrases("");
        check(defP.size() == TopBarLogic.DEFAULT_PHRASES.length,
                "default phrases");
        check(TopBarLogic.parsePhrases(null).size() == defP.size(),
                "null phrases");
        List<String> custom = TopBarLogic.parsePhrases("你好\n\n 世界 \n");
        check(custom.size() == 2 && custom.get(1).equals("世界"),
                "custom phrases");

        // 空闲两行(0.0.34 后):第一排全部短语横滑,第二排表情横滑
        check(TopBarLogic.IDLE_EMOJI_COUNT == 20, "idle emoji 20");
        check(defP.size() == 12, "default phrases 12");

        // 翻译顶栏布局(0.0.28):无组词第一行原文第二行译文,
        // 右侧框语言切换;组词时输入行保留原文、另一行一排候选
        // (同表情搜索,两行全变候选会把原文顶没);
        // 非翻译右侧把手+展开
        check(TopBarLogic.translateShowsSource(true, false),
                "translate row1 source");
        check(TopBarLogic.translateShowsResult(true, false),
                "translate row2 result");
        check(!TopBarLogic.translateShowsSource(true, true),
                "composing source row is input row only");
        check(!TopBarLogic.translateShowsResult(true, true),
                "composing result row yields to candidates");
        check(TopBarLogic.translateShowsInputRow(true),
                "translate input row stays while composing");
        check(!TopBarLogic.translateShowsInputRow(false),
                "normal no translate input row");
        check(TopBarLogic.translateShowsCandidates(true, true),
                "translate candidates composing");
        check(!TopBarLogic.translateShowsCandidates(true, false),
                "translate idle no candidates row");
        check(!TopBarLogic.translateShowsCandidates(false, true),
                "normal composing not translate row");
        check(TopBarLogic.translateCandidateRow(0) == 1,
                "input top candidates bottom");
        check(TopBarLogic.translateCandidateRow(1) == 0,
                "input bottom candidates top");
        check(!TopBarLogic.translateShowsSource(false, false),
                "normal no source row");
        check(TopBarLogic.translateShowsLangBox(true),
                "translate lang box shown");
        check(!TopBarLogic.translateShowsLangBox(false),
                "normal no lang box");
        check(TopBarLogic.rightControlsVisible(true),
                "translate handle+menu stay");
        check(TopBarLogic.rightControlsVisible(false),
                "normal handle+menu stay");
        check(TopBarLogic.TRANSLATE_LANG_W_DP
                == TopBarLogic.RIGHT_BTN_W_DP, "lang box same width");
        check(TopBarLogic.TRANSLATE_RIGHT_W_DP == 80,
                "translate right two columns");
        check(TopBarLogic.rowContentAvailDp(412, 0, true) == 262,
                "translate middle narrows one column");

        // 表情搜索顶栏:上栏恒搜索框(组词不消失),下栏打字
        // 候选栏(组词才有候选,没组词空着不放常用词)
        check(TopBarLogic.emojiSearchShowsSearchBar(true),
                "emoji search top bar search idle");
        check(TopBarLogic.emojiSearchShowsCandidates(true, true),
                "emoji search bottom candidates composing");
        check(!TopBarLogic.emojiSearchShowsCandidates(true, false),
                "emoji search bottom empty idle no common words");
        check(!TopBarLogic.emojiSearchShowsSearchBar(false),
                "no emoji search no search bar");
        check(!TopBarLogic.emojiSearchShowsCandidates(false, true),
                "normal composing not emoji search row");

        // 横屏适配+应用内容开关:抬高不用全屏 extract(系统默认
        // 横屏铺满盖应用,应用拿不到输入法高度),遮盖只横屏进;
        // 竖屏恒抬高,悬浮开着恒不进;总高封顶 68%,竖屏不变
        check(!TopBarLogic.useFullscreenExtract(true, false, true),
                "lift landscape no extract");
        check(TopBarLogic.useFullscreenExtract(false, false, true),
                "cover landscape extract");
        check(!TopBarLogic.useFullscreenExtract(false, false, false),
                "cover portrait still lift");
        check(!TopBarLogic.useFullscreenExtract(false, true, true),
                "floating never extract");
        check(!TopBarLogic.useFullscreenExtract(true, true, true),
                "lift+floating no extract");
        // 悬浮键盘:竖屏宽 88%,横屏 60% 封顶 560,位置钳制不出屏
        check(Math.abs(TopBarLogic.floatingWidthDp(412, 915)
                        - 412 * 0.88f) < 0.6f,
                "floating portrait width 88%");
        check(Math.abs(TopBarLogic.floatingWidthDp(800, 366)
                        - 480f) < 0.6f,
                "floating landscape width 60%");
        check(TopBarLogic.floatingWidthDp(1200, 500) == 560f,
                "floating landscape width capped");
        check(TopBarLogic.clampFloatXDp(999, 412, 915)
                        <= (412 - TopBarLogic.floatingWidthDp(412, 915)) / 2,
                "floating x clamped in screen");
        check(TopBarLogic.clampFloatXDp(-999, 412, 915)
                        >= -(412 - TopBarLogic.floatingWidthDp(412, 915)) / 2,
                "floating x clamped left");
        check(TopBarLogic.clampFloatXDp(10, 412, 915) == 10f,
                "floating x inside unchanged");
        check(TopBarLogic.clampFloatBottomDp(9999, 915, 317)
                        <= 915 - 317 - 8 + 0.6f,
                "floating bottom clamped top");
        check(TopBarLogic.clampFloatBottomDp(-50, 915, 317) == 8f,
                "floating bottom floor");
        check(TopBarLogic.clampFloatBottomDp(28, 915, 317) == 28f,
                "floating default bottom unchanged");
        check(TopBarLogic.isLandscape(800, 366), "landscape 800x366");
        check(!TopBarLogic.isLandscape(412, 915), "portrait not landscape");
        check(!TopBarLogic.isLandscape(600, 600), "square not landscape");
        float landBody = TopBarLogic.defaultBodyDp(1, 800, 366);
        check(Math.abs(TopBarLogic.totalHeightDp(landBody)
                        - 366 * 0.68f) < 0.6f,
                "landscape total capped 68% " + landBody);
        check(landBody < TopBarLogic.panelHeightDp(1),
                "landscape body shorter than portrait");
        check((landBody - 7) / 4 > 34,
                "landscape key row still tappable " + landBody);
        check(TopBarLogic.defaultBodyDp(1, 412, 915)
                        == TopBarLogic.panelHeightDp(1),
                "portrait default unchanged");
        check(TopBarLogic.defaultBodyDp(3, 800, 366) == landBody,
                "tall setting capped in landscape");
        check(TopBarLogic.defaultBodyDp(0, 800, 460)
                        == TopBarLogic.panelHeightDp(0),
                "short setting under cap unchanged");
        check(TopBarLogic.defaultBodyDp(1, 800, 300)
                        >= TopBarLogic.LANDSCAPE_MIN_BODY_DP,
                "very short landscape floor");
        check(TopBarLogic.maxBodyDp(landBody, 366) >= landBody
                        && TopBarLogic.totalHeightDp(
                                TopBarLogic.maxBodyDp(landBody, 366))
                                <= 366 * 0.7f + 0.6f,
                "landscape drag max within 70%");

        // 应用内容三档(0.0.61):自动竖抬横遮/抬高/遮盖;
        // 竖屏遮盖没有安全做法,实际抬高并在状态字里明说;
        // 悬浮恒为悬浮小窗(既不上移也不遮盖),状态字不矛盾
        check(TopBarLogic.APP_CONTENT_LABELS.length == 3,
                "app content 3 modes");
        check(TopBarLogic.clampAppContentMode(-1) == TopBarLogic.APP_LIFT,
                "app mode clamp low");
        check(TopBarLogic.clampAppContentMode(9) == TopBarLogic.APP_LIFT,
                "app mode clamp high");
        check(TopBarLogic.appContentActual(TopBarLogic.APP_AUTO, false, false)
                == TopBarLogic.APP_LIFT, "auto portrait lifts");
        check(TopBarLogic.appContentActual(TopBarLogic.APP_AUTO, false, true)
                == TopBarLogic.APP_COVER, "auto landscape covers");
        check(TopBarLogic.appContentActual(TopBarLogic.APP_LIFT, false, true)
                == TopBarLogic.APP_LIFT, "lift landscape still lifts");
        check(TopBarLogic.appContentActual(TopBarLogic.APP_COVER, false, false)
                == TopBarLogic.APP_LIFT, "cover portrait tells truth");
        check(TopBarLogic.appContentActual(TopBarLogic.APP_COVER, true, true)
                == TopBarLogic.APP_FLOAT, "floating wins over cover");
        check(TopBarLogic.useFullscreenExtract(TopBarLogic.APP_AUTO,
                false, true), "auto landscape extract");
        check(!TopBarLogic.useFullscreenExtract(TopBarLogic.APP_COVER,
                false, false), "cover portrait no extract");
        check(TopBarLogic.appContentStatus(TopBarLogic.APP_AUTO, false, true)
                .equals("自动 · 遮盖"), "auto landscape status");
        check(TopBarLogic.appContentStatus(TopBarLogic.APP_AUTO, false, false)
                .equals("自动 · 抬高"), "auto portrait status");
        check(TopBarLogic.appContentStatus(TopBarLogic.APP_COVER, true, true)
                .equals("遮盖 · 悬浮"), "cover floating status");
        check(TopBarLogic.appContentStatus(TopBarLogic.APP_LIFT, false, false)
                .equals("抬高"), "lift status plain");

        // 悬浮宽度三档:标准保持原比例,窄/宽按比例,横竖屏钳制
        check(Math.abs(TopBarLogic.floatingWidthDp(412, 915, 1)
                - 412 * 0.88f) < 0.6f, "float width standard portrait");
        check(TopBarLogic.floatingWidthDp(412, 915, 0)
                < TopBarLogic.floatingWidthDp(412, 915, 1), "float narrow");
        check(TopBarLogic.floatingWidthDp(412, 915, 2)
                > TopBarLogic.floatingWidthDp(412, 915, 1), "float wide");
        check(Math.abs(TopBarLogic.floatingWidthDp(800, 366, 1) - 480f) < 0.6f,
                "float width standard landscape");
        check(TopBarLogic.floatingWidthDp(1200, 500, 2) == 560f,
                "float width wide capped");
        check(TopBarLogic.clampFloatXDp(999, 800, 366, 0)
                <= (800 - TopBarLogic.floatingWidthDp(800, 366, 0)) / 2,
                "float clamp uses width idx");

        // 顶栏长语音展开:只有语音原文或优化结果超过两排才打通成
        // 约五排滚动块;短文本/打字候选保持原两排高 81dp 不乱跳。
        check(TopBarLogic.estimateLines("短句", 300, 14.5f) == 1,
                "短句一行");
        check(TopBarLogic.estimateLines("字".repeat(60), 300, 14.5f) >= 3,
                "长中文多行");
        check(!TopBarLogic.voiceNeedsExpand("今天天气不错", null, 300),
                "短语音不展开");
        check(TopBarLogic.voiceNeedsExpand("字".repeat(80), null, 300),
                "长语音原文要展开");
        check(!TopBarLogic.voiceNeedsExpand("短句", "优化短句", 300),
                "短优化结果不展开");
        check(TopBarLogic.voiceNeedsExpand("短句",
                "字".repeat(80), 300), "长优化结果要展开");
        check(TopBarLogic.voiceTopBarHeightDp("短句", null, 300)
                == TopBarLogic.TOPBAR_DP, "短文本顶栏原高81");
        int expandedH = TopBarLogic.voiceTopBarHeightDp(
                "字".repeat(80), null, 300);
        check(expandedH >= 100 && expandedH <= 130,
                "长语音展开约五排高: " + expandedH);
        check(TopBarLogic.voiceBlockHeightDp()
                == Math.round(TopBarLogic.VOICE_EXPAND_LINES
                * TopBarLogic.VOICE_LINE_DP
                + 2f * TopBarLogic.VOICE_BLOCK_PAD_DP), "五排块高公式");
        check(TopBarLogic.voiceTopBarHeightDp("字".repeat(80), null, 300)
                > TopBarLogic.TOPBAR_DP, "长语音只此时增高");

        System.out.println("TOPBAR_SELFTEST_OK");
    }
}
