import com.wulaxy.xueqingime.Theme;

import java.nio.file.Files;
import java.nio.file.Paths;

/** 主题与热区回归:预设完整、自定义存取、对比度兜底、备份字段。 */
public class ThemeSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        checks++;
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError(what + " got=" + got + " want=" + want);
        }
    }

    public static void main(String[] args) throws Exception {
        ok(Theme.MIN_TOUCH_DP >= 40, "小图标热区下限 40dp");
        ok(Theme.CAND_TOUCH_H_DP >= 38, "候选热区高 38dp");

        // 预设齐全:蓝白/深色/纯白极简/秋日暖色/自定义
        eq("预设 5 套", Theme.PRESET_NAMES.length, 5);
        for (int i = 0; i < Theme.PRESET_NAMES.length - 1; i++) {
            Theme.Palette p = Theme.preset(i);
            ok(p != null, "预设可取 " + i);
            eq("预设名 " + i, p.name, Theme.PRESET_NAMES[i]);
            ok(p.radiusDp >= 0 && p.radiusDp <= 20, "圆角范围 " + i);
            ok(Theme.contrast(p.ink, p.key) >= 4.5, "文字/键面对比 " + i);
            ok(Theme.contrast(p.ink, p.bg) >= 4.5, "文字/背景对比 " + i);
        }
        eq("自定义槽名", Theme.customFromBlue().name,
                Theme.PRESET_NAMES[Theme.PRESET_CUSTOM]);
        // 蓝白默认必须与现行完全一致,不许换主题时默认样貌漂移
        Theme.Palette b = Theme.preset(Theme.PRESET_BLUE);
        eq("默认主色", b.primary, 0xFF2B7DE0);
        eq("默认深主色", b.primaryDeep, 0xFF1B62BC);
        eq("默认墨色", b.ink, 0xFF182A40);
        eq("默认底", b.bg, 0xFFE2EBF6);
        eq("默认键面", b.key, 0xFFFFFFFF);
        eq("默认圆角", b.radiusDp, 8);

        // 自定义:四个基础色 + 圆角/描边/底影,编码往返不丢
        Theme.Palette c = Theme.custom(0xFF7B61C9, 0xFFF3EEFF,
                0xFFFFFFFF, 0xFF221A33, 13, false, false);
        eq("自定义主色", c.primary, 0xFF7B61C9);
        eq("自定义背景", c.bg, 0xFFF3EEFF);
        eq("自定义键面", c.key, 0xFFFFFFFF);
        eq("自定义文字", c.ink, 0xFF221A33);
        eq("自定义圆角", c.radiusDp, 13);
        ok(!c.outline && !c.shadowOn, "自定义描边/底影开关");
        String code = Theme.encodeCustom(c);
        Theme.Palette back = Theme.decodeCustom(code);
        eq("往返主色", back.basePrimary, c.basePrimary);
        eq("往返背景", back.baseBg, c.baseBg);
        eq("往返键面", back.baseKey, c.baseKey);
        eq("往返文字", back.baseInk, c.baseInk);
        eq("往返圆角", back.radiusDp, c.radiusDp);
        eq("往返描边", back.outline, c.outline);
        eq("往返底影", back.shadowOn, c.shadowOn);
        ok(Theme.decodeCustom("垃圾").name.equals("自定义"), "坏串回默认自定义槽");

        // 对比度兜底:白底白字/深底深字都会被修正
        Theme.Palette bad = Theme.custom(0xFF2B7DE0, 0xFFFFFFFF,
                0xFFFFFFFF, 0xFFFEFEFE, 8, true, true);
        ok(Theme.contrast(bad.ink, bad.key) >= 4.5, "白底白字已修正");
        ok(Theme.inkAdjusted(bad), "记录文字色被修正");
        Theme.Palette darkBad = Theme.custom(0xFF2B7DE0, 0xFF111111,
                0xFF121212, 0xFF151515, 8, true, true);
        ok(Theme.contrast(darkBad.ink, darkBad.key) >= 4.5, "深底深字已修正");
        ok(Theme.contrast(darkBad.onPrimary, darkBad.primary) >= 3.0,
                "主色键文字可读");

        // 颜色解析:3/6 位十六进制,坏值回退
        eq("解析 #RRGGBB", Theme.parseColor("#2b7de0", 0), 0xFF2B7DE0);
        eq("解析无井号", Theme.parseColor("2B7DE0", 0), 0xFF2B7DE0);
        eq("坏值回退", Theme.parseColor("#xyz", 7), 7);
        eq("hex 格式化", Theme.hex(0xFF2B7DE0), "#2B7DE0");

        // 当前色板切换:静态快照跟着变,currentKey 能识别变化
        Theme.setCurrent(b);
        String keyBlue = Theme.currentKey();
        Theme.setCurrent(Theme.DARK);
        ok(!keyBlue.equals(Theme.currentKey()), "切主题 currentKey 变化");
        ok(Theme.BG == Theme.DARK.bg, "静态 BG 跟着换");
        Theme.setCurrent(b);

        // 材质包:5 套预设;默认材质原样不改观感;各自覆盖形状/圆角/
        // 描边/底影/纹理/键面层次;随完全体备份走。
        eq("材质包 5 套", Theme.MATERIAL_NAMES.length, 5);
        Theme.Palette md = Theme.applyMaterial(b, Theme.MATERIAL_DEFAULT);
        eq("默认材质编号", md.materialId, Theme.MATERIAL_DEFAULT);
        eq("默认材质形状", md.shape, Theme.SHAPE_ROUNDED);
        eq("默认材质纹理", md.texture, Theme.TEXTURE_NONE);
        eq("默认材质层次", md.layer, Theme.LAYER_FLAT);
        eq("默认材质圆角不变", md.keyRadiusDp, b.radiusDp);
        eq("默认材质描边不变", md.outline, b.outline);
        eq("默认材质底影不变", md.shadowOn, b.shadowOn);
        for (int i = 1; i < Theme.MATERIALS.length; i++) {
            Theme.Material material = Theme.material(i);
            Theme.Palette mp = Theme.applyMaterial(b, i);
            eq("材质编号 " + i, mp.materialId, i);
            eq("材质形状 " + i, mp.shape, material.shape);
            eq("材质纹理 " + i, mp.texture, material.texture);
            eq("材质层次 " + i, mp.layer, material.layer);
            ok(mp.keyRadiusDp >= 0 && (mp.keyRadiusDp <= 24
                    || mp.shape == Theme.SHAPE_CAPSULE), "材质圆角范围 " + i);
            ok(mp.primary == b.primary && mp.bg == b.bg && mp.ink == b.ink,
                    "材质只叠外观不改色板 " + i);
        }
        eq("胶囊键圆角=半高", Theme.applyMaterial(b, 2).keyRadiusDp, 999);
        eq("方角键圆角=3dp", Theme.applyMaterial(b, 4).keyRadiusDp, 3);
        eq("材质随设置存取", Theme.fromSetting(Theme.PRESET_BLUE, "", 2)
                .materialId, 2);
        ok(Theme.currentKey().contains(":" + Theme.KEY_TEXTURE + ":")
                        || Theme.currentKey().endsWith(":" + Theme.KEY_LAYER),
                "currentKey 含材质维度");
        ok(new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/Prefs.java")), "UTF-8")
                .contains("\"theme_material\""), "材质随完全体备份走");
        ok(new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/SettingsActivity.java")), "UTF-8")
                .contains("材质包"), "设置页可切换材质包");

        // 源码:主题与键面颜色只从 Theme 来,备份字段齐全
        String ime = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/ImeService.java")), "UTF-8");
        String settings = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/SettingsActivity.java")), "UTF-8");
        ok(ime.contains("Theme.BLUE") && settings.contains("Theme.BLUE"),
                "键盘与设置共用 Theme 色板");
        ok(!ime.contains("0xFF42597A"), "旧图标色已收进 Theme.ICON");
        ok(ime.contains("Theme.MIN_TOUCH_DP"), "清除钮热区走下限");
        ok(ime.contains("KEY_FACE"), "字母键面色走主题");
        ok(ime.contains("THEME_SHADOW"), "键面底影受主题开关控制");
        String prefs = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/Prefs.java")), "UTF-8");
        ok(prefs.contains("\"theme_id\"") && prefs.contains("\"theme_custom\""),
                "主题进完全体备份");
        ok(prefs.contains("\"app_content_mode\""), "应用内容三档进备份");
        ok(prefs.contains("\"float_x_port\"") && prefs.contains("\"float_x_land\""),
                "悬浮位置横竖屏各存一份");

        String doc = new String(Files.readAllBytes(
                Paths.get("docs/LOGIC.md")), "UTF-8");
        for (String s : new String[]{"打字", "语音两档", "完全体备份",
                "点击热区", "审计清单", "主题", "滑动选择"}) {
            ok(doc.contains(s), "逻辑文档含:" + s);
        }
        System.out.println("ThemeSelfTest OK " + checks + " 项");
    }
}
