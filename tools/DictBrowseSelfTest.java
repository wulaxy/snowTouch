import com.wulaxy.xueqingime.DictBrowse;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

// 词典条目浏览:设置里看条目排序/搜索。纯逻辑(DictBrowse)+ 真资产核对。
public class DictBrowseSelfTest {
    static void eq(Object a, Object b, String msg) {
        if (!String.valueOf(a).equals(String.valueOf(b))) {
            throw new AssertionError(msg + " 期望=" + b + " 实际=" + a);
        }
    }

    static String words(List<DictBrowse.Row> rows) {
        StringBuilder sb = new StringBuilder();
        for (DictBrowse.Row r : rows) {
            if (sb.length() > 0) sb.append('/');
            sb.append(r.word);
        }
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        // 小样本:解析保序、同音名次、坏行跳过
        String sample = "dazi\t打字:4.80 大字:3.07\n"
                + "meiwei\t美味:3.66 每位:3.15 霉味:1.83\n"
                + "坏行没有tab\n"
                + "weixin\t微信:3.80 威信:2.92 维新:2.68 唯心:2.47\n"
                + "weixin2\t微信支付:3.00\n";
        List<DictBrowse.Row> rows = DictBrowse.parse(new ByteArrayInputStream(
                sample.getBytes(StandardCharsets.UTF_8)));
        eq(rows.size(), 10, "样本条数");
        eq(DictBrowse.keyCount(rows), 4, "样本 key 数");
        eq(rows.get(0).word, "打字", "字典序第一条");
        eq(rows.get(5).rankInKey, 1, "微信同音第 1");
        eq(rows.get(6).rankInKey, 2, "威信同音第 2");

        // 字典序搜索:精确 key 在前,组内保持字典行内序
        DictBrowse.Result r = DictBrowse.search(
                DictBrowse.sorted(rows, DictBrowse.SORT_DICT), "weixin", 60);
        eq(words(r.rows), "微信/威信/维新/唯心/微信支付", "weixin 精确在前");
        eq(r.total, 5, "weixin 命中总数");
        // 查询规范化:大小写/撇号/空格
        eq(words(DictBrowse.search(rows, " Wei'Xin ", 60).rows),
                words(r.rows), "查询规范化");
        // 汉字搜索查词包含
        eq(words(DictBrowse.search(rows, "微信", 60).rows),
                "微信/微信支付", "汉字搜索");
        // 前缀搜索:wei 命中 weixin 组(前缀)在 meiwei(包含)之前
        DictBrowse.Result wei = DictBrowse.search(rows, "wei", 60);
        eq(wei.rows.get(0).word, "微信", "前缀组在包含组前");
        eq(wei.total, 8, "wei 命中总数");
        // 空查询:全表前 limit,总数报全
        DictBrowse.Result all = DictBrowse.search(rows, "", 3);
        eq(all.total, 10, "空查询总数");
        eq(all.rows.size(), 3, "空查询截断");
        eq(words(DictBrowse.search(rows, "不存在的词", 60).rows), "", "无命中");

        // 分数看法:高->低 / 低->高,同分顺序定死
        eq(words(DictBrowse.sorted(rows, DictBrowse.SORT_SCORE_DESC)
                .subList(0, 3)), "打字/微信/美味", "分数高到低");
        eq(words(DictBrowse.sorted(rows, DictBrowse.SORT_SCORE_ASC)
                .subList(0, 2)), "霉味/唯心", "分数低到高");
        // 分数看法下搜索组内跟随分数序
        eq(words(DictBrowse.search(
                DictBrowse.sorted(rows, DictBrowse.SORT_SCORE_ASC),
                "weixin", 60).rows),
                "唯心/维新/威信/微信/微信支付", "低分看法搜 weixin");
        // sorted 不动原表
        eq(rows.get(0).word, "打字", "原表不动");

        // 分类标注:掩码合并、标签串
        DictBrowse.applyCats(rows, new ByteArrayInputStream(
                "1\t0\t微信 威信\n2\t0\t微信\n".getBytes(StandardCharsets.UTF_8)));
        eq(rows.get(5).catLabels(), "网络热词·游戏", "分类合并标注");
        eq(rows.get(0).catLabels(), "", "无分类空串");

        // 真资产:全表可读、weixin 行与字典一致、微信带热词标签
        List<DictBrowse.Row> real;
        try (FileInputStream in = new FileInputStream(args[0])) {
            real = DictBrowse.parse(in);
        }
        try (FileInputStream in = new FileInputStream(args[1])) {
            DictBrowse.applyCats(real, in);
        }
        if (real.size() < 150000) {
            throw new AssertionError("真资产条目太少 " + real.size());
        }
        DictBrowse.Result wx = DictBrowse.search(real, "weixin", 60);
        eq(wx.rows.get(0).word, "微信", "真资产 weixin 首选微信");
        eq(wx.rows.get(0).rankInKey, 1, "真资产微信同音第 1");
        if (!wx.rows.get(0).catLabels().contains("网络热词")) {
            throw new AssertionError("微信应带网络热词标签:"
                    + wx.rows.get(0).catLabels());
        }
        // 字典序全表 key 字母序(浏览看到的就是这个序)
        for (int i = 1; i < real.size(); i++) {
            if (real.get(i).key.compareTo(real.get(i - 1).key) < 0) {
                throw new AssertionError("key 不是字母序 @" + i);
            }
        }
        System.out.println("DictBrowseSelfTest OK 条目=" + real.size()
                + " 拼音=" + DictBrowse.keyCount(real)
                + " weixin=" + words(wx.rows.subList(0,
                        Math.min(4, wx.rows.size()))));
    }
}
