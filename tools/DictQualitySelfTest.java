import com.wulaxy.xueqingime.PinyinEngine;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/** 词典质量回归自测:本轮修过的多音词/分歧词/成语/四字复合词首选。 */
public class DictQualitySelfTest {
    static void checkFirst(PinyinEngine e, String py, String expect) {
        List<PinyinEngine.Cand> c = e.candidates(py, 10);
        if (c.isEmpty() || !c.get(0).text.equals(expect)) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(6, c.size()); i++) {
                sb.append(c.get(i).text).append(' ');
            }
            throw new AssertionError(py + " 首选应是 " + expect + " 实际 " + sb);
        }
        System.out.println(py + " -> " + expect + " OK");
    }

    public static void main(String[] args) throws Exception {
        Path dp = Paths.get(args[0]).toAbsolutePath();
        PinyinEngine e = new PinyinEngine(new FileInputStream(dp.toFile()));
        Path dir = dp.getParent();
        Path bigram = dir.resolve("bigram.txt");
        if (Files.exists(bigram)) {
            e.loadBigrams(new FileInputStream(bigram.toFile()));
        }
        Path trigram = dir.resolve("trigram.txt");
        if (Files.exists(trigram)) {
            e.loadTrigrams(new FileInputStream(trigram.toFile()));
        }
        Path cats = dir.resolve("dict-cats.txt");
        if (Files.exists(cats)) {
            e.loadDictCats(new FileInputStream(cats.toFile()));
        }
        checkFirst(e, "chongdian", "充电");
        checkFirst(e, "zhaoji", "着急");
        checkFirst(e, "tanxiaofengsheng", "谈笑风生");
        checkFirst(e, "xingzhengquanli", "行政权力");
        checkFirst(e, "pianyi", "便宜");
        System.out.println("DICT_QUALITY_SELFTEST_OK");
    }
}
