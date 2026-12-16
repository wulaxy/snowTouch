import com.wulaxy.xueqingime.ModelDownload;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 模型断点续传自测(纯逻辑+文件层)。
 * 沙箱里 Java 网络不通,HTTP 行为(206/416/重定向带 Range)靠
 * 2026-12-16 对 HF 实测:Range 请求回 206 且 Content-Range 对齐。
 * 这里测:Range 头解析、已下好跳过、残文件大小/删除不动完整模型。
 */
public class ModelDownloadSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        long[] r = ModelDownload.parseContentRange("bytes 1000000-243371211/243371212");
        check("Content-Range 解析", r != null && r[0] == 1000000
                && r[1] == 243371211 && r[2] == 243371212);
        r = ModelDownload.parseContentRange("bytes 0-99/*");
        check("Content-Range 总大小未知", r != null && r[2] == -1);
        check("Content-Range 垃圾输入", ModelDownload.parseContentRange("nope") == null
                && ModelDownload.parseContentRange(null) == null);
        check("416 总大小解析",
                ModelDownload.parseRangeTotal("bytes */243371212") == 243371212);
        check("416 解析不了", ModelDownload.parseRangeTotal("bytes */*") == -1
                && ModelDownload.parseRangeTotal(null) == -1);

        Path dir = Files.createTempDirectory("modeldl");
        File dest = dir.resolve("model.onnx").toFile();
        byte[] data = new byte[300_000];
        new Random(7).nextBytes(data);
        Files.write(dest.toPath(), data);

        // 已下好(大小对上)跳过,不发请求——给个假 URL 也不该碰网络
        ModelDownload.download("http://127.0.0.1:1/m", dest, "模型",
                data.length, false, null);
        check("已下好跳过不重下", dest.length() == data.length);

        // 残文件大小/删除:只删 .part,不动完整模型
        Files.write(ModelDownload.partFile(dest).toPath(), new byte[12345]);
        check("残文件大小", ModelDownload.partSize(dest) == 12345);
        check("删残文件返回字节", ModelDownload.deletePart(dest) == 12345);
        check("删残文件不动完整模型", dest.length() == data.length
                && ModelDownload.partSize(dest) == 0);
        check("没残文件删返回 0", ModelDownload.deletePart(dest) == 0);

        // 残留扫描:正式名半成品、旧名字、.part 都算,完整文件不算
        Path mdir = Files.createTempDirectory("modelres");
        File model = mdir.resolve("model.int8.onnx").toFile();
        File tokens = mdir.resolve("tokens.txt").toFile();
        Files.write(model.toPath(), new byte[1000]);      // 没下满的正式文件
        Files.write(tokens.toPath(), new byte[75756]);    // 完整 tokens
        Files.write(mdir.resolve("model.int8.onnx.part").toFile().toPath(),
                new byte[500]);
        Files.write(mdir.resolve("old-model.tmp").toFile().toPath(),
                new byte[300]);
        java.util.List<File> res = ModelDownload.residualFiles(mdir.toFile(),
                new File[]{model, tokens}, new long[]{243371212L, 75756L});
        check("残留扫描抓正式名半成品+旧名+.part", res.size() == 3
                && ModelDownload.residualSize(res) == 1800);
        check("删残留不动完整 tokens",
                ModelDownload.deleteResiduals(res) == 1800
                && tokens.length() == 75756 && !model.exists());
        // 正式名半成品收编为 .part 续传起点;完整文件不收编
        Files.write(model.toPath(), new byte[2000]);
        check("半成品收编 .part", ModelDownload.adoptIncomplete(model, 243371212L)
                && !model.exists()
                && ModelDownload.partSize(model) == 2000);
        Files.write(model.toPath(), new byte[3000]);
        check("完整文件不收编", !ModelDownload.adoptIncomplete(model, 3000)
                && model.length() == 3000);

        System.out.println("MODELDOWNLOAD ALL OK");
    }
}
