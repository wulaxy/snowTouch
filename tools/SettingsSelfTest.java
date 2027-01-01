import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.ImeSettings;
import java.util.ArrayList;
import java.util.List;

/** 0.0.13 设置逻辑自测:档位钳制/循环、英文自动大写、双击空格、剪贴板裁剪。 */
public class SettingsSelfTest {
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

    public static void main(String[] args) {
        // 档位钳制与循环:怪值不崩,点按循环回头
        eq("钳制负数", ImeSettings.clampIndex(-5, 3), 0);
        eq("钳制过大", ImeSettings.clampIndex(99, 3), 2);
        eq("循环回头", ImeSettings.nextIndex(2, 3), 0);
        eq("默认震动=原8ms", ImeSettings.vibrateMs(1), 8L);
        eq("震动怪值钳制", ImeSettings.vibrateMs(99), 16L);
        eq("标准行高48", ImeSettings.keyHeightDp(1), 48);
        eq("矮行高", ImeSettings.keyHeightDp(0), 43);
        eq("特高行高", ImeSettings.keyHeightDp(3), 58);
        eq("标准候选字号", ImeSettings.candSizeSp(1), 15.5f);
        eq("默认候选个数30", ImeSettings.candCount(2), 30);
        eq("标准滑动阈值20", ImeSettings.swipeDp(1), 20);
        eq("标准长按300", ImeSettings.longPressMs(1), 300);
        eq("默认剪贴板上限50", ImeSettings.clipMax(1), 50);
        eq("默认保留不限", ImeSettings.clipKeepDays(0), 0);
        check("候选排序副标题与档位一一对应",
                ImeSettings.CAND_SORT_SUBS.length
                        == ImeSettings.CAND_SORT_LABELS.length);
        eq("语音模型常驻默认闲置30分钟释放", ImeSettings.VOICE_KEEP_DEFAULT,
                ImeSettings.VOICE_KEEP_30M);
        eq("一直保留不排闲置释放", ImeSettings.voiceKeepIdleMs(0), 0L);
        eq("闲置30分钟档", ImeSettings.voiceKeepIdleMs(1), 30 * 60 * 1000L);
        eq("闲置5分钟档", ImeSettings.voiceKeepIdleMs(2), 5 * 60 * 1000L);
        eq("常驻档位怪值钳制", ImeSettings.clampVoiceKeep(99), 2);

        // 英文自动大写
        check("空输入大写", ImeSettings.shouldCapitalize(null));
        check("空串大写", ImeSettings.shouldCapitalize(""));
        check("句号空格后大写", ImeSettings.shouldCapitalize("hello. "));
        check("问号空格后大写", ImeSettings.shouldCapitalize("really? "));
        check("中文句号后大写", ImeSettings.shouldCapitalize("好的。 "));
        check("换行后大写", ImeSettings.shouldCapitalize("line\n"));
        check("词中间不大写", !ImeSettings.shouldCapitalize("hel"));
        check("空格后普通词不大写", !ImeSettings.shouldCapitalize("hello "));
        check("句号没空格不大写", !ImeSettings.shouldCapitalize("hello."));

        // 双击空格出句号
        eq("英文双击空格", ImeSettings.doubleSpaceReplacement("hello ", false), ". ");
        eq("中文双击空格", ImeSettings.doubleSpaceReplacement("你好 ", true), "。");
        eq("数字后双击空格", ImeSettings.doubleSpaceReplacement("3 ", false), ". ");
        eq("没空格不触发", ImeSettings.doubleSpaceReplacement("hello", false), null);
        eq("两个空格不触发", ImeSettings.doubleSpaceReplacement("hello  ", false), null);
        eq("句号后不触发", ImeSettings.doubleSpaceReplacement("hello. ", false), null);
        eq("空不触发", ImeSettings.doubleSpaceReplacement(" ", false), null);
        eq("null不触发", ImeSettings.doubleSpaceReplacement(null, false), null);

        // 剪贴板裁剪:条数上限+保留天数
        long now = 1_700_000_000_000L;
        List<ClipboardData.Entry> list = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            list.add(new ClipboardData.Entry("t" + i, now - i * 1000L, "dev"));
        }
        eq("上限50裁剪", ClipboardData.prune(list, 50, 0, now).size(), 50);
        eq("上限20裁剪", ClipboardData.prune(list, 20, 0, now).size(), 20);
        eq("裁剪保留最新", ClipboardData.prune(list, 20, 0, now).get(0).text, "t0");
        List<ClipboardData.Entry> aged = new ArrayList<>();
        aged.add(new ClipboardData.Entry("新", now - 3600_000L, "dev"));
        aged.add(new ClipboardData.Entry("八天前", now - 8L * 86400_000L, "dev"));
        aged.add(new ClipboardData.Entry("无时间", 0, "dev"));
        eq("保留7天", ClipboardData.prune(aged, 50, 7, now).size(), 2);
        eq("不限保留", ClipboardData.prune(aged, 50, 0, now).size(), 3);
        eq("merge带上限", ClipboardData.merge(list, null, 20).size(), 20);
        eq("merge默认上限50", ClipboardData.merge(list, null).size(), 50);

        // 设置页一级/二级折叠:左栏一级分类,页内二级组小项可展开
        try {
            String src = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get(
                            "src/com/wulaxy/xueqingime/SettingsActivity.java")),
                    "UTF-8");
            int folds = src.split("fold\\((enable|kb|input|dictSec|voiceSec"
                    + "|polishSec|syncSec|data|about),", -1).length - 1;
            check("二级折叠组>=20", folds >= 20);
            for (String title : new String[]{"按键反馈", "键盘外观", "打字",
                    "手势与长按", "常用短语", "分类开关与排序",
                    "当前组合", "识别模型 · 基础 Paraformer",
                    "识别模型 · 增强 Fun-ASR-Nano", "VAD 切段 · Silero",
                    "本地标点 · 基础档用", "下载残文件",
                    "服务配置", "同步设置",
                    "坚果云账号", "剪贴板历史", "清理", "备份文件",
                    "坚果云完全体"}) {
                check("折叠组:" + title, src.contains("\"" + title));
            }
            check("再点一级整页展开收起",
                    src.contains("再点当前一级分类"));
            check("折叠展开收起文字", src.contains("\"展开\"") && src.contains("\"收起\""));
            check("加行不强制露面收起组",
                    !src.contains("currentGroup.setVisibility(View.VISIBLE)"));
            check("切换模型先确认", src.contains("confirmVoiceTier")
                    && src.contains("切换到"));
            check("VAD标点单独下载", src.contains("downloadComponent(\"vad\")")
                    && src.contains("downloadComponent(\"punct\")"));
            // 容器滑动:滚动视口必须裁剪,卡片不能滑到页眉/左栏上;
            // 阴影靠内边距留位,全页不许再关裁剪
            check("设置页不关容器裁剪",
                    !src.contains("setClipChildren(false)")
                            && !src.contains("setClipToPadding(false)"));
            check("滚动页关过拉伸与滚动条",
                    src.contains("OVER_SCROLL_NEVER")
                            && src.contains("setVerticalScrollBarEnabled(false)"));
            // 去气泡:设置保存/主题/材质/选项 Toast 全部去掉,必要提示
            // 缩成 LENGTH_SHORT 不挡操作
            check("设置保存类Toast已去掉",
                    !src.contains("toast(\"已保存\")")
                            && !src.contains("toast(\"主题已保存")
                            && !src.contains("toast(\"已选自定义主题")
                            && !src.contains("已恢复蓝白默认主题\")")
                            && !src.contains("自定义主题与材质已保存")
                            && !src.contains("已保存,回键盘立即生效\""));
            check("Toast全部短时且不再LONG",
                    src.contains("Toast.LENGTH_SHORT")
                            && !src.contains("Toast.LENGTH_LONG"));
            check("保留必要错误提示",
                    src.contains("Toast.makeText")
                            && src.contains("备份上传失败:")
                            && src.contains("导出失败:")
                            && src.contains("备份恢复失败:")
                            && src.contains("从备份文件恢复失败:"));
            check("输入页有模糊错键开关",
                    src.contains("\"模糊错键\"")
                            && src.contains("Prefs.keyNeighborOn(this)"));
        } catch (java.io.IOException e) {
            throw new AssertionError("读 SettingsActivity 失败:" + e);
        }

        System.out.println("SETTINGS_SELFTEST_OK");
    }
}
