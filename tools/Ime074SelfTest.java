import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * 0.0.74 接线自测(纯逻辑/源码断言,不跑真机 UI):
 * 1) 键盘 5 行 + 数字键双排小符号 + 底行中英与符号交换;
 * 2) 长按中英临时翻符号语言(原地刷新,不重建键),点按仍切中英;
 * 3) 横滑光标按前后长度钳制,最左/最右不越界;
 * 4) 大写锁定有组词时刷新拼音条,不被状态字覆盖;
 * 5) 翻译接入共用列表故障转移 + 缓存 + 设置页类型 UI。
 */
public class Ime074SelfTest {
    static int fail = 0;

    static void ok(String name, boolean cond) {
        System.out.println((cond ? "PASS " : "FAIL ") + name);
        if (!cond) fail++;
    }

    static boolean ordered(String s, String... needles) {
        int last = -1;
        for (String n : needles) {
            int at = s.indexOf(n, last + 1);
            if (at < 0 || at < last) return false;
            last = at;
        }
        return true;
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
        String settings = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/SettingsActivity.java")),
                "UTF-8");

        // 1. 5 行等权 + 数字独立成排 + 双排小符号
        ok("键盘 5 行按顺序(数字/Q/A/Z/底行)",
                ordered(ime,
                        "digitRow(zhRows[0], enRows[0], zhRows[4], enRows[4])",
                        "letterRow(ROWS[0], zhRows[1], enRows[1], 0)",
                        "letterRow(ROWS[1], zhRows[2], enRows[2], 0.5f)",
                        "thirdRow(zhRows[3], enRows[3])",
                        "bottomRow()"));
        ok("每行等权 weight=1", ime.contains(
                "ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f"));
        ok("数字键保存上滑/下滑两套符号",
                ime.contains("k.subDownZh = downZh;")
                        && ime.contains("k.subDownEn = downEn;")
                        && ime.contains("k.subDown = symZh ? downZh : downEn;"));
        ok("键面绘制下滑符号", ime.contains("canvas.drawText(subDown"));
        ok("数字键下滑手势提交符号",
                between(ime, "private void onDigit(", "private void onLetter(")
                        .contains("k.subDown"));
        ok("普通字母 Q 行也有上滑符号",
                between(ime, "private LinearLayout letterRow(",
                        "private LinearLayout thirdRow(")
                        .contains("k.setOnKey((id, gesture) -> onLetter(c, k.sub, gesture))"));

        // 2. 底行顺序 + 长按中英临时翻符号
        String bottom = between(ime, "private LinearLayout bottomRow()",
                "private void ");
        ok("底行顺序中英/表情/逗号/空格/句号/符号/换行",
                ordered(bottom,
                        "langKey = new KeyView(",
                        "KeyView emojiBtn = new KeyView(",
                        "KeyView comma = new KeyView(",
                        "spaceKey = new KeyView(",
                        "KeyView period = new KeyView(",
                        "KeyView symbolBtn = new KeyView(",
                        "KeyView enter = new KeyView("));
        ok("中英键绑定长按语言手势",
                bottom.contains("langKey.longPressLang = true;")
                        && bottom.contains("onLangKey(gesture)"));
        ok("长按中英键启动计时",
                ime.contains("if (longPressVoice || longPressLang)"));
        // 0.0.75 改为按下即切 + LangKeyLogic 状态机:原长按才翻的断言按新语义更新
        String langKey = between(ime, "private void onLangKey(int gesture)",
                "private void applyLanguageState(");
        ok("中英键按状态机处理按下/长按/松手/取消",
                langKey.contains("langLogic.onDown()")
                        && langKey.contains("langLogic.onLongPress()")
                        && langKey.contains("langLogic.onUp()")
                        && langKey.contains("langLogic.onCancel()"));
        ok("按下即切语言(gesture 8)",
                langKey.contains("case 8:")
                        && ime.contains("if (longPressLang && onKey != null) onKey.onKey(label, 8);"));
        ok("临时切换原地换键面不重建",
                ime.contains("k.applySymbolLanguage(symZh)")
                        && ime.contains("if (labelZh != null) label = symZh ? labelZh : labelEn;")
                        && ime.contains("subDown = symZh ? subDownZh : subDownEn;"));
        ok("符号语言直接跟当前语言",
                between(ime, "private boolean symbolChinese()",
                        "private void applySymbolLanguage()").contains("return chinese;"));
        ok("中英键按住期间面板切换不重建键盘只同步激活态",
                ime.contains("if (!langLogic.isPressed()) buildKeys();")
                        && ime.contains("else syncBottomKeyActive();"));
        String onLang = between(ime, "private void onLangKey(int gesture)",
                "private void applyLanguageState(");
        ok("松手/取消原地刷新不重建按住的键",
                onLang.contains("applyLanguageState(")
                        && !onLang.contains("buildKeys();"));
        ok("符号面板可见时同步刷新",
                ime.contains("refreshSymbolPanelIfOpen();"));
        ok("逗号/句号随临时语言切换",
                bottom.contains("boolean sz = symbolChinese();")
                        && bottom.contains("commitSymbol(gesture == 1 ? (sz ? \"《\" : \"<\")")
                        && bottom.contains("commitSymbol(gesture == 1 ? (sz ? \"》\" : \">\")"));

        // 3. 横滑光标按前后长度钳制
        String move = between(ime, "private void moveCursorBy(int delta)",
                "private void setStatus(String s)");
        ok("横滑光标读取前后文本长度",
                move.contains("ic.getTextBeforeCursor(")
                        && move.contains("ic.getTextAfterCursor("));
        ok("按 clampCursorSteps 钳制后只发实际步数",
                move.contains("CompositionEdit.clampCursorSteps(")
                        && move.contains("for (int i = 0; i < Math.abs(steps); i++)"));

        // 4. 大写锁定有组词刷新拼音条
        String third = between(ime, "private LinearLayout thirdRow(",
                "private LinearLayout bottomRow()");
        ok("Shift 有组词刷新拼音条,空闲才报大写锁定",
                third.contains("if (composition.length() > 0) refreshCompositionStatus();")
                        && third.contains("else setStatus(capsLock ? \"大写锁定\" : \"\");"));
        ok("Shift 不再无条件用状态字覆盖拼音条",
                !third.contains("buildKeys();\n            setStatus(capsLock"));

        // 5. 翻译接入共用列表故障转移 + 缓存 + 设置类型 UI
        ok("ImeService 挂多句翻译缓存",
                ime.contains("TranslateCache translateCache = new TranslateCache()"));
        String trans = between(ime, "private void doTranslateNow()",
                "private void commitTranslation()");
        ok("翻译先查缓存再联网",
                trans.indexOf("translateCache.get(key)")
                        < trans.indexOf("Translate.translateWithFailover("));
        ok("翻译走共用服务列表故障转移",
                trans.contains("Prefs.polishProviders(this)")
                        && trans.contains("Translate.translateWithFailover(providers"));
        ok("翻译日志只记套名/状态/耗时",
                trans.contains("CrashLog.event(")
                        && trans.contains("name + \" \" + status + \" ms=\" + ms"));
        ok("联网成功写缓存", trans.contains("translateCache.put(key, r)"));
        ok("设置页每套可选类型",
                settings.contains("VoicePolish.typeLabel(provider.type)")
                        && settings.contains("VoicePolish.typeHint(provider.type)")
                        && settings.contains("VoicePolish.nextType(provider.type)"));
        ok("设置页收集/保存类型",
                settings.contains("h.type = provider.type;")
                        && settings.contains("h.type == null ? VoicePolish.TYPE_LLM : h.type"));
        ok("设置页测试按类型选纠错/翻译",
                settings.contains("VoicePolish.testConnection(target")
                        && settings.contains("Translate.testConnection(target)"));

        System.out.println(fail == 0 ? "IME074_SELFTEST_OK"
                : "IME074_SELFTEST_FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
