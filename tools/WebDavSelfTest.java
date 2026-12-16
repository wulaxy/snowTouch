import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.WebDavClient;
import java.util.Arrays;
import java.util.List;

public class WebDavSelfTest {
    public static void main(String[] args) throws Exception {
        String base = args[0];
        WebDavClient c = new WebDavClient(base, "user@example.com", "app-password");
        System.out.println("test: " + c.testConnection());

        List<ClipboardData.Entry> local = Arrays.asList(
                new ClipboardData.Entry("你好 \"世界\"\n第二行", 2000, "phone"),
                new ClipboardData.Entry("旧条目", 1000, "phone"));
        int code = c.upload(ClipboardData.toJson(local, "phone"));
        System.out.println("upload HTTP " + code);

        String got = c.download();
        List<ClipboardData.Entry> back = ClipboardData.fromJson(got);
        System.out.println("download 条目=" + back.size() + " 首条=" + back.get(0).text.replace("\n", "/"));
        if (back.size() != 2 || !back.get(0).text.startsWith("你好")) {
            throw new AssertionError("往返不一致");
        }

        // 合并:远端新条目 + 本地同文更新时间
        List<ClipboardData.Entry> merged = ClipboardData.merge(back, Arrays.asList(
                new ClipboardData.Entry("电脑复制的", 3000, "pc"),
                new ClipboardData.Entry("旧条目", 4000, "pc")));
        System.out.println("merged=" + merged.size() + " 顺序=" + merged.get(0).text
                + "," + merged.get(1).text + "," + merged.get(2).text);
        if (merged.size() != 3 || !"旧条目".equals(merged.get(0).text)) {
            throw new AssertionError("合并逻辑不对");
        }

        WebDavClient bad = new WebDavClient(base, "user@example.com", "wrong");
        System.out.println("bad-auth test: " + bad.testConnection());
        System.out.println("WEBDAV_SELFTEST_OK");
    }
}
