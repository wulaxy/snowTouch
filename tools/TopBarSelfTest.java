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
        // 右侧框语言切换;组词时两行回候选;非翻译右侧把手+展开
        check(TopBarLogic.translateShowsSource(true, false),
                "translate row1 source");
        check(TopBarLogic.translateShowsResult(true, false),
                "translate row2 result");
        check(!TopBarLogic.translateShowsSource(true, true),
                "composing rows back to candidates");
        check(!TopBarLogic.translateShowsResult(true, true),
                "composing row2 candidates");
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

        System.out.println("TOPBAR_SELFTEST_OK");
    }
}
