import com.wulaxy.xueqingime.CandidateLayout;

/** 候选两行分行/展开网格打包自测(0.0.17)。 */
public class CandidateLayoutSelfTest {
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        // 估宽:字越多越宽,空串按 1 字
        check(CandidateLayout.estWidthDp("打字", 15.5f)
                > CandidateLayout.estWidthDp("我", 15.5f), "est width grows");
        check(CandidateLayout.estWidthDp("", 15.5f)
                == CandidateLayout.estWidthDp("我", 15.5f), "empty as one char");
        // 0.0.26 候选左右间距收窄:内边距 7dp,估宽同步变小多露候选
        check(CandidateLayout.CAND_PAD_DP == 7, "cand pad 7");
        check(CandidateLayout.estWidthDp("打字", 15.5f) == 47,
                "cand est width narrow "
                        + CandidateLayout.estWidthDp("打字", 15.5f));

        // 第一行:放得下几个放几个,首选必在第一行
        int[] w = {55, 55, 55, 55, 55};
        check(CandidateLayout.firstRowCount(w, 120) == 2, "two fit");
        check(CandidateLayout.firstRowCount(w, 54) == 1, "at least first");
        check(CandidateLayout.firstRowCount(w, 1000) == 5, "all fit");
        check(CandidateLayout.firstRowCount(new int[0], 100) == 0, "none");
        // 长整句候选占满第一行,后面的去第二行
        int[] w2 = {180, 55, 55};
        check(CandidateLayout.firstRowCount(w2, 160) == 1, "long first alone");

        // 网格打包:从 start 起一行放几个
        check(CandidateLayout.gridRowCount(w, 0, 170) == 3, "grid 3");
        check(CandidateLayout.gridRowCount(w, 3, 170) == 2, "grid rest");
        check(CandidateLayout.gridRowCount(w, 5, 170) == 0, "grid end");
        check(CandidateLayout.gridRowCount(w2, 0, 100) == 1, "grid long alone");

        // 默认行去重(0.0.23):去掉智能行露面的,余下按原序补位
        java.util.List<Integer> keep = CandidateLayout.dedupeDefaultIndices(
                java.util.Arrays.asList("打字", "大字"),
                java.util.Arrays.asList("打字", "大事", "大字", "达孜"));
        check(keep.equals(java.util.Arrays.asList(1, 3)),
                "dedupe default " + keep);
        check(CandidateLayout.dedupeDefaultIndices(
                java.util.Arrays.asList("打字"),
                java.util.Arrays.asList("打字")).isEmpty(),
                "dedupe all shown empty");
        check(CandidateLayout.dedupeDefaultIndices(
                java.util.Collections.emptyList(),
                java.util.Arrays.asList("大事")).size() == 1,
                "dedupe none shown keeps");

        System.out.println("CANDIDATELAYOUT_SELFTEST_OK");
    }
}
