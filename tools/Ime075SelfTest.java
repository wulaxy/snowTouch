import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 0.0.75 接线自测(纯逻辑/源码断言,不跑真机 UI):
 * 1) 中英键按下即切/长按临时/松手取消回退,按住期间面板不重建按键;
 * 2) IME insets 显式上报 + 窗口显示后 post/80ms 重排与 requestApplyInsets;
 * 3) 表情键使用 Doro 提供的蓝白图标资源,深色主题垫白底;
 * 4) 数字键三区布局:左上上滑符号、正中数字、右下下滑符号。
 */
public class Ime075SelfTest {
    static int fail = 0;

    static void ok(String name, boolean cond) {
        System.out.println((cond ? "PASS " : "FAIL ") + name);
        if (!cond) fail++;
    }

    static String between(String s, String start, String end) {
        int a = s.indexOf(start);
        if (a < 0) return "";
        int b = s.indexOf(end, a + start.length());
        return b < 0 ? s.substring(a) : s.substring(a, b);
    }

    public static void main(String[] args) throws Exception {
        String ime = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/ImeService.java")),
                "UTF-8");
        String langLogic = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/LangKeyLogic.java")),
                "UTF-8");
        String punct = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/Punct.java")),
                "UTF-8");

        // 1. 中英键状态机接线
        ok("纯逻辑状态机存在且含四动作",
                langLogic.contains("onDown()")
                        && langLogic.contains("onLongPress()")
                        && langLogic.contains("onUp()")
                        && langLogic.contains("onCancel()"));
        ok("ImeService 持有 LangKeyLogic",
                ime.contains("private final LangKeyLogic langLogic = new LangKeyLogic(true);"));
        String onLang = between(ime, "private void onLangKey(int gesture)",
                "private void applyLanguageState(");
        ok("按下立即调用 onDown 并应用语言",
                onLang.contains("case 8:")
                        && onLang.contains("langLogic.onDown()")
                        && onLang.contains("applyLanguageState("));
        ok("长按只标记临时并高亮键面",
                onLang.contains("case 3:")
                        && onLang.contains("langLogic.onLongPress()")
                        && onLang.contains("langKey.active = true;"));
        ok("松手区分轻点保持/长按恢复/取消回退",
                onLang.contains("case 0:")
                        && onLang.contains("case 4:")
                        && onLang.contains("langLogic.onUp()")
                        && onLang.contains("case 5:")
                        && onLang.contains("langLogic.onCancel()"));
        ok("按键 ACTION_DOWN 立刻发手势 8",
                ime.contains("if (longPressLang && onKey != null) onKey.onKey(label, 8);"));
        ok("横滑接管/上下滑/ACTION_CANCEL 取消中英键",
                between(ime, "cursorSwipe = true;", "vibrate();")
                        .contains("if (longPressLang && onKey != null)")
                        && ime.contains("if (longPressLang && g != 0 && onKey != null)")
                        && ime.contains("else if (longPressLang && onKey != null) onKey.onKey(label, 5);"));
        String applyState = between(ime, "private void applyLanguageState(boolean newChinese)",
                "// 候选 TextView 复用池");
        ok("按下/切换原地刷新不重建按键",
                applyState.contains("applySymbolLanguage();")
                        && applyState.contains("refreshSymbolPanelIfOpen();")
                        && !applyState.contains("buildKeys();"));
        ok("按住期间面板切换不重建键盘",
                ime.contains("if (!langLogic.isPressed()) buildKeys();")
                        && ime.contains("else syncBottomKeyActive();"));
        ok("符号语言只跟当前 chinese",
                between(ime, "private boolean symbolChinese()",
                        "private void applySymbolLanguage()").contains("return chinese;"));

        // 2. IME insets / 首帧重排
        ok("重写 onComputeInsets 并保留全屏默认",
                ime.contains("public void onComputeInsets(Insets outInsets)")
                        && ime.contains("super.onComputeInsets(outInsets);")
                        && ime.contains("if (isFullscreenMode() || isExtractViewShown()) return;"));
        String compute = between(ime, "public void onComputeInsets(Insets outInsets)",
                "public void onWindowShown()");
        ok("按根视图窗口位置显式报 content/visible insets",
                compute.contains("input.getLocationInWindow(loc);")
                        && compute.contains("outInsets.contentTopInsets = loc[1];")
                        && compute.contains("outInsets.visibleTopInsets = loc[1];"));
        ok("窗口显示后 post + 80ms 各触发一次重排/insets",
                ime.contains("main.post(insetsKick);")
                        && ime.contains("main.postDelayed(insetsKick, 80);")
                        && ime.contains("rootView.requestLayout();")
                        && ime.contains("rootView.requestApplyInsets();")
                        && ime.contains("window.getDecorView().requestLayout();"));
        String shown = between(ime, "public void onWindowShown()",
                "/** 旋转时重算高度");
        ok("onWindowShown 重新应用窗口并调度 insetsKick",
                shown.contains("applyFloatingWindow();")
                        && shown.contains("main.removeCallbacks(insetsKick);")
                        && shown.contains("main.post(insetsKick);"));

        // 3. Doro 表情图标资源与深色主题白底
        Path icon = Paths.get("res/drawable/emoji_icon.png");
        ok("表情图标资源存在", Files.exists(icon));
        if (Files.exists(icon)) {
            byte[] png = Files.readAllBytes(icon);
            ok("图标是 PNG", png.length > 24
                    && (png[0] & 0xFF) == 0x89 && png[1] == 'P'
                    && png[2] == 'N' && png[3] == 'G');
            int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16)
                    | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF);
            int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16)
                    | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
            ok("图标 256x256", w == 256 && h == 256);
        }
        String bottom = between(ime, "private LinearLayout bottomRow()",
                "private LinearLayout.LayoutParams keyParams(");
        ok("表情键挂图标类型",
                bottom.contains("emojiKey.icon = KeyView.ICON_EMOJI;"));
        String iconDraw = between(ime, "} else if (icon == ICON_EMOJI) {",
                "} else { // backspace");
        ok("表情图标从 res/drawable/emoji_icon 加载",
                ime.contains("getIdentifier(")
                        && ime.contains("\"emoji_icon\", \"drawable\", getPackageName())")
                        && iconDraw.contains("canvas.drawBitmap(bmp, null, dst, paint);"));
        ok("深色主题垫白色圆底保证蓝白图标清楚",
                iconDraw.contains("Theme.luminance(KEY_FACE) < 0.35")
                        && iconDraw.contains("0xFFFFFFFF")
                        && iconDraw.contains("canvas.drawCircle(cx, cy, size * 0.46f, paint);"));
        ok("表情键不再自绘假笑脸",
                !ime.contains("canvas.drawArc(new RectF(cx - dp(4.8f)"));

        // 4. 数字键三区布局
        String digitRow = between(ime, "private LinearLayout digitRow(",
                "private LinearLayout letterRow(");
        ok("数字键取消上移偏移,让数字居中",
                digitRow.contains("k.labelShiftUpDp = 0f;"));
        String subDraw = between(ime, "boolean hasSubDown =", "String mainText = label;");
        ok("上滑符号在左上、数字居中、下滑符号在右下",
                subDraw.contains("hasSubDown ? dp(12) : dp(13)")
                        && subDraw.contains("paint.setTextAlign(Paint.Align.RIGHT);")
                        && subDraw.contains("canvas.drawText(subDown, getWidth() - dp(6),")
                        && subDraw.contains("getHeight() - dp(5)"));
        ok("数字主字不因双符号再偏下",
                ime.contains("+ ((sub.isEmpty() || hasSubDown) ? 0 : dp(2.5f))"));

        // 5. Punct 键面第一页筛选口径源码也在(运行断言见 PunctSelfTest)
        ok("键面第一页符号表独立筛选",
                punct.contains("private static final String[] KEY_FACE_EN")
                        && punct.contains("keyFaceSymbols(chinese)"));
        ok("符号池仍保留不常用符号",
                punct.contains("categoryRows(cat, chinese)")
                        && punct.contains("if (seen.add(sym)) out.add(sym);"));

        System.out.println(fail == 0 ? "IME075_SELFTEST_OK"
                : "IME075_SELFTEST_FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
