import com.wulaxy.xueqingime.PinyinEngine;
import java.io.FileInputStream;
import java.util.List;

/**
 * 日常聊天语料审计(0.0.21):全拼连打/简拼/音近错字三类,
 * 统计首选命中、前三命中,打印没命中的例子找规律。
 * 用法: java PinyinCorpusTest assets/pinyin.txt
 */
public class PinyinCorpusTest {
    // {拼音, 期望}
    static final String[][] FULL = {
        {"baobeiwoxiangni","宝贝我想你"},{"wojuedezheyangbuxing","我觉得这样不行"},
        {"ranhoujiumeiyoule","然后就没有了"},{"nengbunengbangwokanyixia","能不能帮我看一下"},
        {"zenmeyang","怎么样"},{"weishenmebuxing","为什么不行"},
        {"shurufahaishibuhaoyong","输入法还是不好用"},{"diannaohaishishouji","电脑还是手机"},
        {"xiazaihaolema","下载好了吗"},{"gengxinwancheng","更新完成"},
        {"jintianwanshangchishenme","今天晚上吃什么"},{"woxianquxizaole","我先去洗澡了"},
        {"dengyixiawomashanglai","等一下我马上来"},{"zhegedongxitaiguile","这个东西太贵了"},
        {"nihuilailema","你回来了吗"},{"wobuzhidaozenmeban","我不知道怎么办"},
        {"ganggangshuoshenme","刚刚说什么"},{"yidingyaojizhu","一定要记住"},
        {"keyibukeyi","可以不可以"},{"meishenmeshi","没什么事"},
        {"wohaimeichifan","我还没吃饭"},{"mingtianzaishuo","明天再说"},
        {"xianzaijidianle","现在几点了"},{"taishuangle","太爽了"},
        {"zhenhaowan","真好玩"},{"woleisile","我累死了"},
        {"kuaididaole","快递到了"},{"wangluobutaixing","网络不太行"},
        {"shoujimeidianle","手机没电了"},{"dianliangbuzu","电量不足"},
        {"jintianfangjia","今天放假"},{"wanshangyaochuquchi","晚上要出去吃"},
        {"zheyangkeyima","这样可以吗"},{"bunengzheyang","不能这样"},
        {"haishisuanle","还是算了"},{"woqukanyixia","我去看一下"},
        {"bieshuole","别说了"},{"kuaiyidian","快一点"},{"manyidian","慢一点"},
        {"zhegezenmenong","这个怎么弄"},{"nashenmeshihou","那什么时候"},
        {"woyaoquwanle","我要去玩了"},{"dengwojifenzhong","等我几分钟"},
        {"shiyixia","试一下"},{"haobahaoba","好吧好吧"},
        {"zhendejiade","真的假的"},{"buhuiba","不会吧"},
        {"zenmekeneng","怎么可能"},{"woxiangshuijiao","我想睡觉"},
        {"qichuangle","起床了"},{"zaoshanghao","早上好"},{"wanshanghao","晚上好"},
        {"chifanlema","吃饭了吗"},{"wozhidaole","我知道了"},{"mingbaile","明白了"},
        {"xiexiebaobei","谢谢宝贝"},{"aini","爱你"},{"haohaoxiuxi","好好休息"},
        {"bieaoye","别熬夜"},{"zaodianshui","早点睡"},{"youkongliaotian","有空聊天"},
        {"zaiganma","在干嘛"},{"chilema","吃了吗"},{"shuilema","睡了吗"},
        {"nizaina","你在哪"},{"wodaojiale","我到家了"},
        {"lushangxiaoxin","路上小心"},{"manmanlai","慢慢来"},{"buzhaoji","不着急"},
        {"meiguanxi","没关系"},{"bukeqi","不客气"},{"duibuqi","对不起"},
        {"qingwen","请问"},{"zheshishenme","这是什么"},{"nagehao","哪个好"},
        {"duoshaoqian","多少钱"},{"taiguile","太贵了"},{"pianyiyidian","便宜一点"},
        {"haochima","好吃吗"},{"xiangchihuoguo","想吃火锅"},{"henaicha","喝奶茶"},
        {"maidongxi","买东西"},{"kandianying","看电影"},{"dayouxi","打游戏"},
        {"tingyinyue","听音乐"},{"shuashipin","刷视频"},{"kanxiaoshuo","看小说"},
        {"xiedaima","写代码"},{"ceshiyixia","测试一下"},{"chuwentile","出问题了"},
        {"shantuile","闪退了"},{"kasile","卡死了"},{"lianbushang","连不上"},
        {"dabukai","打不开"},{"zhaobudao","找不到"},{"kanbudong","看不懂"},
        {"tingbuqing","听不清"},{"shuobuqingchu","说不清楚"},
        {"xiangbuqilai","想不起来"},{"wangjile","忘记了"},{"jicuole","记错了"},
        {"gaocuole","搞错了"},{"nonghaole","弄好了"},{"zuowanle","做完了"},
        {"haimeiwan","还没完"},{"chabuduole","差不多了"},{"mashangjiuhao","马上就好"},
        {"dengdengwo","等等我"},{"biezou","别走"},{"kuaihuilai","快回来"},
        {"woxiangnile","我想你了"},{"zhendema","真的吗"},{"shizhende","是真的"},
        {"wobuxin","我不信"},{"biepianwo","别骗我"},{"kaopuma","靠谱吗"},
        {"youdaoli","有道理"},{"shuodedui","说得对"},{"jiushizheyang","就是这样"},
        {"yuanlairuci","原来如此"},{"nanguai","难怪"},{"guoran","果然"},
        {"qishi","其实"},{"fanzheng","反正"},{"erqie","而且"},{"danshi","但是"},
        {"yinwei","因为"},{"suoyi","所以"},{"ruguo","如果"},{"suiran","虽然"},
        {"huozhe","或者"},{"haishi","还是"},{"yijing","已经"},{"ganggang","刚刚"},
        {"mashang","马上"},{"yihuier","一会儿"},{"xianzai","现在"},
        {"jintian","今天"},{"mingtian","明天"},{"zuotian","昨天"},
        {"wanshang","晚上"},{"zaoshang","早上"},{"xiawu","下午"},
        {"zhongwu","中午"},{"lingchen","凌晨"},{"baobei","宝贝"},
        {"laopo","老婆"},{"xueqing","雪青"},{"xiaobao","小宝"},
        {"niubi","牛逼"},{"zhenhao","真好"},{"lihai","厉害"},
        {"wenrou","温柔"},{"piaoliang","漂亮"},{"keai","可爱"},
        {"shurufa","输入法"},{"diannao","电脑"},{"shouji","手机"},
        {"xiazai","下载"},{"gengxin","更新"},{"anzhuang","安装"},
        {"shezhi","设置"},{"tongbu","同步"},{"jianpan","键盘"},
        {"yuyin","语音"},{"houxuan","候选"},{"pinyin","拼音"},
        {"jianguoyun","坚果云"},
        // 0.0.22 真机:kashou 曾全是卡时候藕类垃圾候选
        {"kashou","卡手"},{"kadun","卡顿"},{"huadong","滑动"},
        {"shunshou","顺手"},{"liuchang","流畅"},{"biaoqingdehuadongyoukashou","表情的滑动有卡手"},
        {"biaoqinghuadongkashou","表情滑动卡手"},{"shoujiyoukadun","手机有卡顿"},
        // 0.0.44 真机:品尝后打 jizhimeiwei 首选机制没有——假读音
        // 没有(meiwei)+机制词频压极致+DP 末词去重丢极致美味
        {"jizhimeiwei","极致美味"},{"pinchangjizhimeiwei","品尝极致美味"},
        // 假读音全量审计:CEDICT 专名大写漏检/ü-v 不一致/变体抢真词
        {"sanxia","三峡"},{"yikatong","一卡通"},{"wodi","卧底"},
        {"deti","得体"},{"lvxing","旅行"},{"luxing","旅行"},
        {"nvren","女人"},{"nuren","女人"},{"lvyou","旅游"},
        // 0.0.45 真机:weixin 首选威信、展开第二排才见微信——
        // essay/jieba/字幕三表都没收微信整词,只有微信支付等
        // THUOCL 复合词 3.0 保底;现代应用/网络词统一补 3.8 一档
        {"weixin","微信"},{"zaiweixinli","在微信里"},
        {"geiwofaweixin","给我发微信"},{"weixinzhifu","微信支付"},
        {"douyin","抖音"},{"weibo","微博"},{"jingdong","京东"},
        {"pengyouquan","朋友圈"},{"dianzan","点赞"},
        // 字典扩充:THUOCL 全分类(地名/人名/成语/食物/动物等)
        // + 现代应用/品牌/网络词系统补齐;精确词 3.8 一档不许
        // 被 DP 拼凑压过(短视频/网约车/张一鸣)
        {"beijing","北京"},{"shenzhen","深圳"},{"maozedong","毛泽东"},
        {"zhoujielun","周杰伦"},{"yangmi","杨幂"},{"zhangyiming","张一鸣"},
        {"haidilao","海底捞"},{"mixuebingcheng","蜜雪冰城"},
        {"damoxing","大模型"},{"yuanyuzhou","元宇宙"},
        {"zidongjiashi","自动驾驶"},{"xinnengyuan","新能源"},
        {"duanshipin","短视频"},{"wangyueche","网约车"},
        {"gongxiangchongdianbao","共享充电宝"},{"wanghong","网红"},
        {"shualian","刷脸"},{"huabei","花呗"},{"pofang","破防"},
        {"xiaojiejie","小姐姐"},{"kuaidiyuan","快递员"},
        {"chongwugou","宠物狗"},{"cainiaoyizhan","菜鸟驿站"},
        // 0.0.28 真机:yasuole 首选曾是呀所了(学习加成被单字拼凑吃满)
        {"yasuole","压缩了"},{"ranhouxiafangjiubuhuibeiyasuole","然后下方就不会被压缩了"},
        {"beiyasuole","被压缩了"},{"yasuowancheng","压缩完成"},
        // 0.0.28 真机:yasl/yasuol 首选曾是有啊说了/有啊素哦了
        {"yasl","压缩了"},{"yasuol","压缩了"},
        // 0.0.29 真机:tanchuang 首选曾是他嗯出啊嗯/镗床(弹窗不在词典)
        {"tanchuang","弹窗"},{"fuceng","浮层"},{"gongjulan","工具栏"},
        {"erweima","二维码"},{"yanzhengma","验证码"},
        // 0.0.35 真机:yehaikeyi 完整音节 hai 不许拆 h+ai
        {"yehaikeyi","也还可以"},{"haikeyi","还可以"},
        // 词典分类:游戏/网络热词/科技整词(以前游戏名打不出来)
        {"yuanshen","原神"},{"wangzherongyao","王者荣耀"},
        {"guaiwulieren","怪物猎人"},{"guaiwulierenshuguang","怪物猎人曙光"},
        {"heishenhuawukong","黑神话悟空"},{"xingqiongtiedao","星穹铁道"},
        {"juequling","绝区零"},{"mingchao","鸣潮"},
        {"yongjiewujian","永劫无间"},{"shangfen","上分"},
        {"paiming","排名"},{"dianjing","电竞"},{"chouka","抽卡"},
        {"baodi","保底"},{"xianyanbao","显眼包"},
        {"banwei","班味"},{"huoren","活人"},{"tanping","躺平"},
        {"bailan","摆烂"},{"neijuan","内卷"},{"moyu","摸鱼"},
        {"zhinengti","智能体"},{"tishici","提示词"},
        {"xiangliangshujuku","向量数据库"},{"duomotai","多模态"},
        {"wenshengtu","文生图"},{"shuziren","数字人"},
        {"xuni","虚拟"},{"xunizhubo","虚拟主播"},
    };
    static final String[][] ABBREV = {
        {"bb","宝贝"},{"nh","你好"},{"xx","谢谢"},{"ws","我是"},{"wz","我在"},
        {"srf","输入法"},{"dn","电脑"},{"sj","手机"},{"xz","下载"},{"gx","更新"},
        {"wt","问题"},{"jp","键盘"},{"yy","语音"},{"rh","然后"},{"sm","什么"},
        {"zm","怎么"},{"wsm","为什么"},{"nd","你的"},{"wd","我的"},{"zd","知道"},
        {"ky","可以"},{"my","没有"},{"yj","已经"},{"hs","还是"},{"ds","但是"},
        {"yw","因为"},{"sy","所以"},{"rg","如果"},{"xy","需要"},{"xh","喜欢"},
        {"jt","今天"},{"mt","明天"},{"zt","昨天"},{"xzai","现在"},
    };
    // 首字母连打整句(小宝主力习惯:zui'x'h'z'y=最喜欢这样)
    static final String[][] ABBREV_SENT = {
        {"zuixhzy","最喜欢这样"},{"wxhzy","我喜欢这样"},{"wjd","我觉得"},
        {"rhn","然后呢"},{"wsm","我什么"},
        {"jtxw","今天下午"},{"wqkl","我去看了"},{"nxhzy","你喜欢这样"},
        {"wbxh","我不喜欢"},{"wjdzy","我觉得这样"},{"nhm","你好吗"},
        {"xxl","谢谢了"},{"bbwxn","宝贝我想你"},{"srfbhy","输入法不好用"},
        {"sjmd","手机没电"},{"xzhl","下载好了"},{"gxwc","更新完成"},
        {"jtwscsm","今天晚上吃什么"},{"wmqcf","我们去吃饭"},{"wmsb","我们上班"},
        {"wxn","我想你"},{"nxw","你想我"},{"zgsrf","这个输入法"},
        {"wjdky","我觉得可以"},{"nhsj","你好世界"},{"wssrf","我是输入法"},
        {"dnksj","电脑看手机"},{"wqxzb","我去洗澡吧"},{"dwyx","等我一下"},
        {"kwyx","看我一下"},{"swyx","说我一下"},
        // 0.0.35 真机混打:yehaiky 首选曾是也很爱可以(hai 拆 h+ai,
        // 学习污染下正确路径还被原始总分剪枝挤掉)
        {"yehaiky","也还可以"},{"haiky","还可以"},{"yehaik","也还看"},
    };
    // 扩充首字母整句(2026-12-16 日常聊天串,含歧义串,看相对涨跌;
    // 2026-12-16 晚审计修掉 10 条首字母与期望对不上的错题)
    static final String[][] ABBREV_SENT2 = {
        {"wqdn","我去等你"},{"nxqwl","你先去玩了"},{"nzsm","你做什么"},
        {"wmmtsj","我们明天睡觉"},{"nkbky","你可不可以"},{"wjdbssmwt","我觉得不是什么问题"},{"nssm","你说什么"},
        {"nkygwyq","你可以跟我一起"},{"wmyqw","我们一起玩"},{"jtwsqcf","今天晚上去吃饭"},{"wzdnl","我知道你了"},
        {"zdbx","真的不行"},{"wkyl","我可以了"},{"nsbsz","你是不是在"},{"wyxqm","我也想去买"},
        {"wdnl","我等你了"},{"zyhm","这样好吗"},{"kym","可以吗"},{"hm","好吗"},
        {"bsm","不是吗"},{"nxhw","你喜欢我"},{"wxhn","我喜欢你"},{"lpwxn","老婆我想你"},
        {"wxxn","我谢谢你"},{"wzxq","我最想去"},{"zgsrfhy","这个输入法好用"},{"srfhy","输入法好用"},
        {"xzgx","现在更新"},{"gxlm","更新了吗"},{"xzh","下载好"},{"azlm","安装了吗"},
        {"wkk","我看看"},{"nkk","你看看"},{"wss","我说说"},{"ddw","等等我"},
        {"kwyx","看我一下"},{"dwyx","等我一下"},{"swyx","说我一下"},{"wll","我来了"},
        {"nll","你来了"},{"wcfl","我吃饭了"},{"wsjl","我睡觉了"},{"wqxzl","我去洗澡了"},
        {"whjl","我回家了"},{"wdjl","我到家了"},{"nsjl","你睡觉了"},{"ncfl","你吃饭了"},
        {"jtws","今天晚上"},{"mtzs","明天早上"},{"ztws","昨天晚上"},{"zgs","这个是"},
        {"ngs","那个是"},{"zds","真的是"},{"sys","所以是"},{"hss","还是是"},
        {"yjs","已经是"},{"wsmm","我什么吗"},{"zmm","怎么吗"},{"wsmb","为什么不"},
        {"bdm","不对吗"},{"dm","对吗"},{"xm","行吗"},{"zym","这样吗"},
        {"bbwxn","宝贝我想你"},{"srfbhy","输入法不好用"},{"sjmd","手机没电"},{"xzhl","下载好了"},
        {"gxwc","更新完成"},{"jtwscsm","今天晚上吃什么"},{"wmqcf","我们去吃饭"},{"wxn","我想你"},
        {"zgsrf","这个输入法"},{"wjdky","我觉得可以"},{"nhsj","你好世界"},{"dnksj","电脑看手机"},
        {"wqxz","我去洗澡"},{"wqxzb","我去洗澡吧"},{"zuixhzy","最喜欢这样"},{"wxhzy","我喜欢这样"},
        {"wjd","我觉得"},{"rhn","然后呢"},{"jtxw","今天下午"},{"wqkl","我去看了"},
        {"nxhzy","你喜欢这样"},{"wbxh","我不喜欢"},{"wjdzy","我觉得这样"},{"nhm","你好吗"},
        {"xxl","谢谢了"},{"wmsb","我们上班"},{"nxw","你想我"},{"yehaiky","也还可以"},
        {"haiky","还可以"},
    };
    static final String[][] FUZZY = {
        {"zidao","知道"},{"zongguo","中国"},{"sijie","世界"},{"cifan","吃饭"},
        {"zidaole","知道了"},{"jintan","今天"},{"mingtan","明天"},
        {"xiansai","现在"},{"surufa","输入法"},{"dianlao","电脑"},
        {"souji","手机"},{"xiasai","下载"},{"genxin","更新"},
        {"shurfa","输入法"},{"dianao","电脑"},{"shoji","手机"},
        {"xianzi","现在"},{"jintin","今天"},{"baobi","宝贝"},
        {"xiexe","谢谢"},{"zhdao","知道"},{"weisheme","为什么"},
        {"zenmeyng","怎么样"},{"meiyu","没有"},{"key","可以"},
        {"buxng","不行"},{"haod","好的"},{"ranho","然后"},
        {"jiush","就是"},{"suoy","所以"},{"yinwe","因为"},
        {"dansh","但是"},{"haish","还是"},{"yijng","已经"},
        {"mashng","马上"},{"went","问题"},{"jianpn","键盘"},
        {"yuyi","语音"},{"shuruufa","输入法"},{"xiaanzai","现在"},
        {"baobeii","宝贝"},{"nihaoo","你好"},
        // 模糊音补全:f/h、r/l、n/l、ü/u、句中/双模糊(朙月规则组)
        {"huiji","飞机"},{"huangbian","方便"},{"huaxian","发现"},
        {"fuijia","回家"},{"faochi","好吃"},{"feshui","喝水"},
        {"lenao","热闹"},{"luguo","如果"},{"lenzhen","认真"},
        {"raile","来了"},{"raopo","老婆"},{"nuren","女人"},
        {"luyou","旅游"},{"luse","绿色"},{"wozidaole","我知道了"},
        {"nihaosijie","你好世界"},{"ci","吃"},{"si","是"},
    };

    // 上下文二元:{上一个上屏词, 拼音, 期望};同音字靠搭配分
    static final String[][] CONTEXT = {
        {"我","xiangni","想你"},{"想","chi","吃"},{"去","xizao","洗澡"},
        {"输入","fa","法"},{"下载","haole","好了"},{"手机","meidian","没电"},
        {"今天","wanshang","晚上"},{"谢谢","baobei","宝贝"},{"最","xihuan","喜欢"},
        {"喜欢","zheyang","这样"},{"知道","le","了"},{"没","guanxi","关系"},
        {"不","zhidao","知道"},{"怎么","ban","办"},{"什么","shihou","时候"},
        {"明天","zaishuo","再说"},{"已经","daole","到了"},{"马上","lai","来"},
        {"等","yixia","一下"},{"看","dianying","电影"},{"打","youxi","游戏"},
        {"喝","naicha","奶茶"},{"睡","jue","觉"},{"回","jia","家"},
        {"真","haowan","好玩"},{"觉得","buxing","不行"},{"还是","suanle","算了"},
        {"网络","buxing","不行"},{"出","wentile","问题了"},{"卡","sile","死了"},
    };

    static int[] runContext(PinyinEngine e) {
        int first = 0, top3 = 0;
        for (String[] c : CONTEXT) {
            e.setContext(c[0]);
            List<PinyinEngine.Cand> cand = e.candidates(c[1], 20);
            int rank = -1;
            for (int i = 0; i < cand.size(); i++) {
                if (cand.get(i).text.equals(c[2])
                        && cand.get(i).consumed == c[1].length()) { rank = i; break; }
            }
            if (rank == 0) first++;
            if (rank >= 0 && rank < 3) top3++;
            if (rank != 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(5, cand.size()); i++) {
                    sb.append(cand.get(i).text).append(' ');
                }
                System.out.printf("  CTX-MISS %s+%s 期望=%s rank=%d 前5=%s%n",
                        c[0], c[1], c[2], rank, sb);
            }
        }
        e.setContext("");
        System.out.printf("上下文: n=%d 首选 %d (%.1f%%) 前三 %d (%.1f%%)%n",
                CONTEXT.length, first, 100.0 * first / CONTEXT.length,
                top3, 100.0 * top3 / CONTEXT.length);
        return new int[]{first, top3, CONTEXT.length};
    }

    static int[] run(PinyinEngine e, String name, String[][] cases, boolean verbose) {
        int first = 0, top3 = 0;
        for (String[] c : cases) {
            List<PinyinEngine.Cand> cand = e.candidates(c[0], 20);
            int rank = -1;
            for (int i = 0; i < cand.size(); i++) {
                if (cand.get(i).text.equals(c[1])
                        && cand.get(i).consumed == c[0].length()) { rank = i; break; }
            }
            if (rank == 0) first++;
            if (rank >= 0 && rank < 3) top3++;
            if (verbose && rank != 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(5, cand.size()); i++) {
                    sb.append(cand.get(i).text).append(' ');
                }
                System.out.printf("  MISS %s 期望=%s rank=%d 前5=%s%n",
                        c[0], c[1], rank, sb);
            }
        }
        System.out.printf("%s: n=%d 首选 %d (%.1f%%) 前三 %d (%.1f%%)%n",
                name, cases.length, first, 100.0 * first / cases.length,
                top3, 100.0 * top3 / cases.length);
        return new int[]{first, top3, cases.length};
    }

    public static void main(String[] args) throws Exception {
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));
        // 第二参可给 bigram.txt 路径(测 LCCC 二元表)或 nofuzzy
        if (args.length > 1 && args[1].equals("nofuzzy")) e.setFuzzy(false);
        else if (args.length > 1) e.loadBigrams(new FileInputStream(args[1]));
        // 第三参 trigram.txt(字级三元重排),第四参重排权重(扫参用)
        if (args.length > 2) {
            e.loadTrigrams(new FileInputStream(args[2]));
            System.out.println("trigram ab=" + e.trigramSize());
        }
        if (args.length > 3) e.lmWeight = Double.parseDouble(args[3]);
        // 词典分类标签(默认全开+优先级加权)与真机一致
        try {
            e.loadDictCats(new FileInputStream(
                    args[0].replace("pinyin.txt", "dict-cats.txt")));
            System.out.println("dictCats=" + e.dictCatSize());
        } catch (Exception ignored) {
        }
        run(e, "全拼连打", FULL, true);
        run(e, "简拼", ABBREV, true);
        run(e, "首字母整句", ABBREV_SENT, true);
        run(e, "首字母扩充", ABBREV_SENT2, true);
        run(e, "音近错字", FUZZY, true);
        runContext(e);
    }
}
