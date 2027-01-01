#!/usr/bin/env python3
"""生成拼音候选资产 assets/pinyin.txt + 单字全表 assets/chars.txt
+ 词典分类标签 assets/dict-cats.txt(网络热词/游戏/科技/生活/
地名/人名/文化/专业,设置里可开关可排优先级,见 DictCats.java)
来源: mozillazg/pinyin-data (MIT) 字->拼音; CC-CEDICT
(CC BY-SA 4.0) 词级读音校验; rime/rime-essay-simp
简化字八股文词频 (LGPL-3.0) 主排序 + fxsjy/jieba dict.txt (MIT)
词频校准兜底 + thunlp/THUOCL 全分类领域词 (MIT:地名/历史
名人/财经/汽车/成语/食物/动物/医疗/法律/诗词/IT)只补词表
缺口,按类内名次衰减给保底分,不压已有词频;现代应用/品牌/
人名/网络词补充表补三表语料偏旧的缺口(微信/抖音一类)。
单字分级用国家《通用规范汉字表》(2013,教育部/国家语委,一级3500常用/
二级3000/三级1605,共8105字),顺序表 .cache/tongyong8105.txt。
格式: 每行 key<TAB>候选:分数 候选:分数 ... 分数=log10(词频)量级, 越大越靠前。
字典排序(条目本身的顺序,不是候选排序设置):key 按拼音字母序
a->z;同一 key 内按词频分降序,原始分完全相同才按词序定死,
重生成结果可复现。分数落盘保留两位小数,显示同分的相邻条目
原始分仍可能差不到 0.01,顺序以原始词频分为准,不按字面重排
(百事/白石同显 2.94,原始分百事高就排前面)。引擎按字典序
读入,精确候选/精准音/纯词频模式的相对顺序与字典行内一致;
智能模式只在此基础上叠学习/上下文加成。chars.txt 同理:key
字母序,段内一级->二级->三级->表外,同级按字频分降序,
同分按字序。
chars.txt(0.0.28 重做,0.0.30 分段): 每行
音节<TAB>一级字<TAB>二级字<TAB>三级字<TAB>表外GBK字,同级按字频
(多音字次读音加重扣分),含多音字每个读音;展开页按
一级->二级->词->三级->表外 分区排,词不抢单字首位。
扩展区(>U+FFFF)且不在8105表内、以及GBK编码不了的表外字直接过滤
(手机字体大概率豆腐块)。0.0.30 简体过滤繁体:OpenCC T2S 单字映射
里表外(不在8105)的繁体字(樂來類等)整批滤掉——繁体模式是
简体上屏时转繁,字表里留繁体字只会让简体模式选出繁体;
8105表内的乾釐等规范字保留。参照雾凇拼音(rime-ice,GPL-3.0,
只学方法不抄数据):8105字表默认启用、Unihan大字表默认不启用;
朙月拼音(LGPL-3.0)与libpinyin(GPL-3.0+)同理只参照分层,不抄数据。
展开页懒加载,顶栏排序不走它,生僻字不抢首选。
排序修正:
- 分数随资产一起存, 引擎能按分数做前缀补全/分词, 不再按字母序乱排。
- 单字按字频参与排序(不再一律压到所有词后面)。
- 多音字变体读音重罚, 避免 不足(buju) 这类变体读音挤占 布局 的首选。
- 词级读音校验:单字读音笛卡尔积会造出没有(meiwei, 有读 wei)、
  即使(jizhi, 使读 zhi)这类假读音,高频词靠罚分压不住,整句里
  抢极致美味的首选。CC-CEDICT 收了的词只生成它标的读音组合
  (专名读音首字母大写 Yi1/San1,须 lower 后再校验,否则一万多
  专名整批漏检退回笛卡尔积);没收的词先按已校验子词组合推导
  (真的假的=真的+假的,全覆盖时只生成推导读音),推导不全时
  笛卡尔积变体只作重罚兜底(-3.2/处,真读音仍可达但不抢首选)。
  留出验证(CEDICT 已收词假装没收):组合推导读音命中 97.2%、
  假读音 0.03/词,笛卡尔积命中 98.9% 但假读音 0.97/词。
  睡觉/银行/音乐这类真多音词读音在 CEDICT 里有,照常生成。
- ü 规范化:pinyin-data 的 ǚ/ǜ 去调后变 u,女/绿单字成 nu/lu,
  与 CEDICT 词级 nv/lv 不一致。带调 ü 先映射 v 再去调,canonical
  用 v,另生成 u 别名(-0.5)兼容 nu/lu 打法。
- 词频换开源数据(essay-simp 主 + jieba 兜底),删手调热词表:
  jieba 书面语料把打字/输入法/弹窗这类日常词压得太低,
  essay 是输入法场景词频,口语/科技词量级对得多。
"""
import math, os, re, unicodedata
from collections import defaultdict

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.join(BASE, ".cache")
OUT = os.path.join(BASE, "assets", "pinyin.txt")
CHARS_OUT = os.path.join(BASE, "assets", "chars.txt")
CATS_OUT = os.path.join(BASE, "assets", "dict-cats.txt")

# 排序词频(开源数据,不再手调热词权重):
# - 主:rime-essay-simp 简化字八股文词频(LGPL-3.0,239959 条,
#   .cache/essay-simp/essay-zh-hans.txt,git clone rime/rime-essay-simp)
# - 兜底:jieba 词频(MIT,.cache/jieba-dict.txt),按两表共同词
#   中位差 +0.34 校准到 essay 量级,只给 essay 没收的词
# - 补词:THUOCL IT 领域词(MIT,.cache/thuocl)只补词表缺口,
#   DF 是领域文档频不可比,不参与排序,只给低保底分
# - 极小补充词表:两表都没收的现代界面/个人词,只保证能打出来,
#   保底分一档,不再逐词调权重(旧 HOT 手调表已删)
SUPPLEMENT = {}
# 词典分类(设置「词典」页可开关/排优先级):id 顺序即
# dict-cats.txt 掩码位序,必须与 DictCats.java 的 IDS 一致。
# WORD_CATS:词 -> 分类集合;基础词(essay/jieba/字幕/口语补充
# 收了的)关掉分类也保留,只失去分类加权;只靠分类补充表/
# THUOCL 进词表的词,所属分类全关就不再出候选。
CAT_ORDER = ["net", "game", "tech", "life",
             "place", "person", "culture", "pro"]
WORD_CATS = {}
def tag_cat(words, cat):
    for _w in words.split():
        WORD_CATS.setdefault(_w, set()).add(cat)
def add_supplement(words, score, cat=None):
    for _w in words.split():
        SUPPLEMENT[_w] = max(SUPPLEMENT.get(_w, 0), score)
        if cat:
            WORD_CATS.setdefault(_w, set()).add(cat)
# 日常口语/界面短语补充词表:essay/字幕/jieba 三表对这类短语
# (试一下/卡手/弹窗)词频系统性低估或没收,只给统一保底档,
# 不逐词调权重;排序仍由开源词频决定
for _w in ("弹窗 浮层 卡手 卡顿 扫码 闪退 坚果云 马上到 辛苦了 "
           "雪青 小宝 搜索框 工具栏 二维码 验证码 剪贴板 输入法 "
           "顶栏 底栏 状态栏 手势条 挖孔屏 全面屏 刷新率 难以置信 "
           "试一下 看一下 听一下 说一下 等一下 一下 一点 快一点 慢一点 "
           "爱你 想你 想吃 想睡 不客气 没关系 没问题 没电 没事 没空 "
           "不会 不能 不要 不行 不信 不着急 不知道 不清楚 干嘛 在哪 "
           "放假 睡觉 起床 吃饭 喝水 洗澡 上班 下班 回家 到家 到了 "
           "来了 去了 看了 说了 吃了 睡了 完了 好了 错了 忘记 记错 搞错 "
           "代码 音乐 游戏 视频 小说 电影 火锅 奶茶 快递 网络 电量 "
           "真好 好玩 好吃 好看 爽 累死 卡死 连不上 打不开 找不到 "
           "看不懂 听不清 想不起来 真的 假的 真的假的 不会吧 怎么可能 "
           "靠谱 有道理 说得对 就是这样 原来如此 难怪 果然 其实 反正 "
           "能不能 可不可以 是不是 有没有 要不要 会不会 行不行 好不好 "
           "怎么办 怎么弄 怎么回事 为什么呢 怎么样 什么事 什么时候 几点 "
           "便宜一点 太贵了 太好了 太累了 好好休息 别熬夜 早点睡 "
           "有空聊天 路上小心 慢慢来 别走 快回来 等等我 差不多了 "
           "马上就好 还没完 还没吃 滑动 顺手 流畅 跟手 掉帧 卡住 "
           "长按 双击 截图 录屏 刷新 加载 崩溃 发热 耗电 候选 热词 "
           "简拼 全拼 输入框 面板 展开 收起 图标 按钮 界面 布局 "
           "字体 字号 间距 高度 宽度 居中 对齐 预览 设置页 功能页 "
           "表情包 颜文字 翻译模式 语音输入 打字 语音 键盘 拼音 "
           "压缩 解压 文件夹 上传 下载 安装 更新 同步 识别 录音 "
           "宝贝 老婆 爱妻 真好 牛逼 厉害 漂亮 可爱 温柔 成熟 "
           "早上好 晚安 午安 早安 你好 谢谢 好的 是的 没有 应该 "
           "现在 今天 明天 昨天 怎么 什么 为什么 可以 知道 觉得 喜欢 "
           "手机 电脑 时间 时候 东西 事情 朋友 自己 大家 一起 "
           "真的 非常 已经 还是 或者 但是 因为 所以 如果 而且 只是 "
           "就是 这样 那样 问题 点击 停止 然后 发送 消息 聊天 照片 "
           "文件 打开 关闭 开始 结束 继续 取消 确认 保存 删除 复制 粘贴 "
           "好用 不好用 累了 饿了 困了 知道了 明白了 可以了 是不是 可不可以").split():
    SUPPLEMENT[_w] = 4.8
# 现代应用/网络词补充表:essay/jieba/字幕三表语料都偏旧,微信/抖音/
# 拼多多这类应用专名整词没收(微信只有微信支付/微信登录等 THUOCL
# 复合词在 3.0 保底,单独打 weixin 首选是威信),微博/京东/滴滴这类
# 收了也词频低估排在微波/惊动/弟弟后面。CEDICT 收了微信/抖音等
# 但只作读音校验、不作词表来源,救不了缺词。统一给 3.8 一档:
# 低于日常口语补充 4.8、高于 THUOCL 补缺 3.0,不逐词调权重;
# 高的(4.0)/弟弟(4.03)这类真常用同音词仍压得住高德/滴滴。
add_supplement(
    "微信 企业微信 微信支付 朋友圈 公众号 小程序 视频号 "
    "抖音 快手 哔哩哔哩 微博 知乎 小红书 头条 爱奇艺 优酷 "
    "喜马拉雅 飞书 钉钉 腾讯会议 剪映 直播间 弹幕 点赞 "
    "评论区 热搜 摆烂 躺平 内卷 摸鱼 打工人 社牛 社恐 "
    "网易云音乐", 3.8, "net")
add_supplement(
    "支付宝 淘宝 京东 拼多多 美团 美团外卖 饿了么 滴滴 "
    "高德 高德地图 闲鱼 得物 盒马 共享单车 充电宝 "
    "付款码 收款码 红包", 3.8, "life")
add_supplement("百度 腾讯 网易 小米 华为 安卓 鸿蒙", 3.8, "tech")
# 语音/输入法领域词(3.8 tech):三表低估豆包/词典/数据量这类
# 他天天打的词(doubao 曾只有2.12、shujuliang 2.16),与
# VoiceCorrect 领域热词同源——词典/热词/后纠错共用一份领域表
add_supplement(
    "豆包 豆包输入法 词典 字典 词库 热词 量化 数据量 "
    "大模型 增强档 基础档 断点续传 语音识别 专有名词 "
    "悬浮键盘 热区 颜文字 表情包 方言 口音 纠错 标点 "
    "大肥鱼 内网 信箱 旁聊", 3.8, "tech")
# 现代词系统补齐(同 3.8 一档):应用/平台/科技/网络日常,
# 三表语料偏旧整词没收或词频低估的都在这里,不逐词调权重
for _cat, _words in (
        # 应用与平台 -> 生活
        ("life",
        "微信读书 QQ音乐 酷狗音乐 酷我音乐 咪咕音乐 哔哩哔哩漫画 "
        "快看漫画 腾讯视频 芒果TV 搜狐视频 乐视 暴风影音 迅雷 "
        "夸克浏览器 UC浏览器 搜狗输入法 百度输入法 讯飞输入法 "
        "百度地图 腾讯地图 滴滴出行 曹操出行 哈啰 哈啰单车 青桔单车 "
        "美团单车 摩拜单车 货拉拉 满帮 运满满 货车帮 "
        "链家 贝壳找房 安居客 58同城 赶集网 智联招聘 前程无忧 "
        "猎聘 拉勾网 牛客 网易有道 有道词典 金山词霸 百词斩 扇贝 "
        "作业帮 小猿搜题 猿辅导 学而思 网易云课堂 腾讯课堂 "
        "得到 樊登读书 樊登 逻辑思维 罗辑思维 混沌大学 "
        "小宇宙 汽水音乐 番茄小说 七猫小说 晋江文学城 起点中文网 "
        "纵横中文网 掌阅 咪咕阅读 书旗小说 米读小说 "
        "虎牙直播 斗鱼直播 映客直播 花椒直播 一直播 "
        "陌陌 探探 积目 积目社区 牵手 伊对 "
        "美柚 宝宝树 妈妈网 育儿网 亲宝宝 小步早教 "
        "keep 咕咚 悦跑圈 小米运动 华为运动健康 苹果健康 "
        "墨迹天气 彩云天气 中国天气 网易新闻 腾讯新闻 今日头条 "
        "新浪新闻 凤凰新闻 澎湃新闻 观察者网 环球网 人民网 新华网 "
        "央视新闻 央视网 人民日报 光明日报 经济日报 中国青年报 "
        ),
        # 电商与生活服务 -> 生活
        ("life",
        "天猫 淘宝特价版 闲鱼 转转 拍拍 京东到家 京东金融 "
        "苏宁易购 苏宁 国美电器 当当网 亚马逊中国 唯品会 聚美优品 "
        "蘑菇街 美丽说 小红书商城 抖音商城 快手小店 视频号小店 "
        "美团优选 多多买菜 盒马鲜生 叮咚买菜 每日优鲜 朴朴超市 "
        "永辉超市 大润发 华润万家 沃尔玛 家乐福 麦德龙 山姆会员店 "
        "开市客 宜家家居 宜家 无印良品 优衣库  迪卡侬 "
        "耐克 阿迪达斯 李宁 安踏 特步 鸿星尔克 回力 飞跃 "
        "海底捞 瑞幸咖啡 瑞幸 星巴克 麦当劳 肯德基 必胜客 "
        "德克士 华莱士 蜜雪冰城 喜茶 奈雪的茶 奈雪 古茗 茶百道 "
        "沪上阿姨 书亦烧仙草 一点点 coco都可 益禾堂 甜啦啦 "
        "海伦司 酒馆 烧烤 火锅店 麻辣烫 麻辣香锅 黄焖鸡米饭 "
        "沙县小吃 兰州拉面 重庆小面 螺蛳粉 酸辣粉 凉皮 肉夹馍 "
        "煎饼果子 手抓饼 烤冷面 炸鸡 汉堡 薯条 可乐 奶茶店 "
        ),
        # 科技与数码 -> 科技
        ("tech",
        "人工智能 大模型 语言模型 聊天机器人 机器学习 深度学习 "
        "神经网络 自然语言 计算机视觉 人脸识别 图像识别 语音识别 "
        "指纹识别 虹膜识别 声纹识别 掌纹识别 步态识别 "
        "云计算 云服务 云存储 云服务器 边缘计算 雾计算 "
        "区块链 比特币 以太坊 数字货币 数字人民币 数字藏品 "
        "元宇宙 虚拟现实 增强现实 混合现实 扩展现实 "
        "自动驾驶 无人驾驶 辅助驾驶 智能座舱 车联网 "
        "新能源 电动车 电动汽车 混动车 增程式 充电桩 换电站 "
        "锂电池 固态电池 钠离子电池 氢燃料电池 光伏 风电 "
        "碳中和 碳达峰 碳排放 碳交易 绿电 储能 抽水蓄能 "
        "芯片 半导体 光刻机 光刻胶 晶圆 封装 测试 集成电路 "
        "处理器 显卡 内存条 硬盘 固态硬盘 机械硬盘 主板 电源 "
        "机箱 显示器 机械键盘 鼠标垫 耳机 音箱 麦克风 摄像头 "
        "路由器 光猫 网线 无线网络 蓝牙耳机 降噪耳机 头戴耳机 "
        "智能手表 智能手环 智能眼镜 智能音箱 智能门锁 智能家居 "
        "扫地机器人 洗地机 空气净化器 加湿器 除湿机 新风系统 "
        "中央空调 壁挂空调 立式空调 冰箱 洗衣机 烘干机 洗碗机 "
        "净水器 热水器 燃气灶 油烟机 微波炉 烤箱 空气炸锅 电饭煲 "
        "破壁机 豆浆机 榨汁机 咖啡机 饮水机 净水机 软水机 "
        "无人机 机器人 机械臂 机器狗 人形机器人 工业机器人 "
        "操作系统 数据库 服务器 浏览器 搜索引擎 社交媒体 "
        "短视频 直播带货 电商 网约车 共享充电宝 共享汽车 "
        "移动支付 二维码支付 刷脸支付 指纹支付 密码支付 "
        "推荐算法 推荐系统 信息流 搜索引擎优化 自然流量 "
        "算力 矿机 挖矿 私钥 公钥 助记词 钱包地址 通证 "
        "光纤 宽带 基站 信号塔 覆盖 漫游 套餐 话费 流量包 "
        "手机号 座机 区号 邮编 快递柜 丰巢 菜鸟驿站 驿站 "
        "揽收 派送 签收 拒收 退回 发货 收货人 运单号 物流 "
        ),
        # 网络日常与社交 -> 网络热词
        ("net",
        "网红 主播 粉丝 流量 热搜榜 弹幕 点赞 转发 评论 收藏 "
        "关注 取关 拉黑 屏蔽 举报 账号 密码 验证码 登录 注册 "
        "退出 注销 绑定 解绑 实名认证 刷脸 扫码 付款 收款 "
        "转账 红包 余额 银行卡 信用卡 花呗 借呗 白条 分期 "
        "贷款 利息 基金 股票 期货 债券 保险 理财 存款 取款 "
        "汇款 兑换 汇率 房价 房租 房贷 首付 月供 公积金 社保 "
        "医保 养老金 失业金 工伤 产假 病假 年假 加班 调休 "
        "包邮 满减 拼单 砍价 助力 提现 到账 账单 明细 流水 "
        "发票 收据 合同 协议 条款 隐私 权限 授权 同意 拒绝 "
        "允许 禁止 提醒 通知 消息 推送 订阅 取消订阅 会员 "
        "充值 续费 自动续费 试用 免费 付费 订阅制 广告 弹窗 "
        "开屏广告 信息流广告 推荐页 发现页 首页 详情页 列表页 "
        "磨皮 瘦脸 大眼 滤镜 美颜 贴纸 特效 背景音乐 字幕 "
        "封面 标题 简介 标签 话题 挑战 活动 抽奖 福利 红包雨 "
        "消费券 优惠券 团购 秒杀 折扣 补贴 消费 购物 购物车 "
        "订单 退款 退货 换货 售后 客服 投诉 商家 平台 用户 "
        "租客 房东 中介 物业 保安 保洁 快递员 外卖员 司机 "
        "老板 员工 同事 领导 下属 客户 萌新 大佬 菜鸟 高手 "
        "新手 村长 师傅 小姐姐 小哥哥 老阿姨 大叔 小鲜肉 "
        "渣男 渣女 海王 海后 备胎 舔狗 沸羊羊 暖男 直男 直女 "
        "钢铁直男 白莲花 绿茶 圣母 心机 凡尔赛 夺笋 奥利给 "
        "破防 破大防 绝绝子 卷王 割韭菜 韭菜 社畜 打工人 "
        "躺平 摆烂 内卷 摸鱼 划水 偷懒 加班狗 夜猫子 起床气 "
        "选择困难症 强迫症 拖延症 晚期 尴尬症 社交恐惧症 "
        "干饭人 干饭 干饭魂 奶茶续命 咖啡续命 熬夜冠军 "
        "秃头 秃然 头发 脱发 植发 假发 发际线 黑眼圈 眼袋 "
        "痘痘 痘印 粉刺 黑头 毛孔 出油 干燥 敏感肌 油皮 干皮 "
        "防晒 隔离 粉底 遮瑕 口红 眼影 腮红 眉笔 睫毛膏 "
        "卸妆 洗面奶 爽肤水 精华液 面霜 面膜 护手霜 身体乳 "
        "洗发水 护发素 沐浴露 牙膏 牙刷 电动牙刷 剃须刀 "
        "卫生巾 卫生纸 湿巾 纸巾 垃圾袋 保鲜膜 保鲜袋 锡纸 "
        ),
        ):
    add_supplement(_words, 3.8, _cat)
# 品牌/公司/人名/地名专名(3.6 一档):THUOCL 地名/历史名人
# 分类另有大批补缺,这里只补现代高频专名,同音常用词仍可竞争
for _cat, _words in (
        ("tech",
        "苹果 三星 索尼 微软 谷歌 亚马逊 特斯拉 英伟达 英特尔 "
        "高通 联发科 台积电 中芯国际 比亚迪 蔚来 小鹏 理想 "
        "吉利 长城 长安 上汽 广汽 一汽 东风 红旗 奔驰 宝马 "
        "奥迪 大众 丰田 本田 日产 福特 通用 现代 起亚 沃尔沃 "
        "保时捷 法拉利 兰博基尼 路虎 捷豹 宾利 劳斯莱斯 玛莎拉蒂 "
        "联想 戴尔 惠普 华硕 宏碁 微星 技嘉 影驰 七彩虹 "
        "大疆 影石 科大讯飞 商汤 旷视 依图 云从 寒武纪 地平线 "
        "字节跳动 快手科技 美团点评 滴滴出行 拼多多控股 "
        ),
        ("pro",
        "中国移动 中国联通 中国电信 中国广电 中国铁塔 "
        "国家电网 南方电网 中国石油 中国石化 中国海油 中国中车 "
        "中国建筑 中国中铁 中国铁建 中国交建 中国电建 中国能建 "
        "工商银行 建设银行 农业银行 中国银行 交通银行 邮储银行 "
        "招商银行 兴业银行 浦发银行 中信银行 光大银行 民生银行 "
        "平安银行 华夏银行 广发银行 宁波银行 南京银行 江苏银行 "
        "中国人寿 中国平安 中国太保 中国人保 新华保险 太平洋保险 "
        "茅台 五粮液 泸州老窖 洋河股份 山西汾酒 古井贡酒 "
        "伊利 蒙牛 光明乳业 三元食品 洽洽食品 三只松鼠 良品铺子 "
        ),
        ("person",
        "周杰伦 林俊杰 邓紫棋 李荣浩 薛之谦 毛不易 华晨宇 "
        "蔡徐坤 肖战 王一博 杨幂 赵丽颖 刘亦菲 胡歌 孙俪 "
        "姚明 刘翔 李娜 马云 马化腾 任正非 雷军 刘强东 "
        "张一鸣 王健林 宗庆后 曹德旺 董明珠 陶华碧 老干妈 "
        "屠呦呦 袁隆平 钱学森 邓稼先 华罗庚 陈景润 吴文俊 "
        "莫言 刘慈欣 余华 路遥 陈忠实 贾平凹 王朔 刘震云 "
        "鲁迅 老舍 巴金 冰心 钱钟书 杨绛 张爱玲 林语堂 沈从文 "
        "毛泽东 周恩来 邓小平 江泽民 胡锦涛 习近平 李克强 "
        "朱德 刘少奇 陈云 叶剑英 李先念 陈毅 贺龙 聂荣臻 "
        "徐向前 罗荣桓 林彪 彭德怀 刘伯承 "
        ),
        ("place",
        "北京 上海 广州 深圳 成都 重庆 武汉 西安 南京 杭州 "
        "苏州 天津 长沙 郑州 青岛 大连 厦门 福州 昆明 合肥 "
        "济南 哈尔滨 长春 沈阳 石家庄 太原 南昌 南宁 贵阳 "
        "兰州 海口 呼和浩特 乌鲁木齐 拉萨 银川 西宁 台北 "
        "香港 澳门 中国 美国 日本 韩国 英国 法国 德国 俄罗斯 "
        "印度 泰国 越南 新加坡 马来西亚 印度尼西亚 菲律宾 "
        "澳大利亚 加拿大 巴西 墨西哥 意大利 西班牙 葡萄牙 "
        "荷兰 瑞士 瑞典 挪威 丹麦 芬兰 波兰 乌克兰 土耳其 "
        "伊朗 伊拉克 以色列 埃及 南非 尼日利亚 肯尼亚 阿根廷 "
        "智利 秘鲁 哥伦比亚 委内瑞拉 新西兰 爱尔兰 冰岛 "
        "希腊 捷克 匈牙利 罗马尼亚 保加利亚 克罗地亚 塞尔维亚 "
        ),
        ):
    add_supplement(_words, 3.6, _cat)

# 游戏词典(3.8 一档):三表语料里游戏名整词大面积缺失
# (原神/王者荣耀/怪物猎人打不出来),补热门游戏名/品类/
# 常用术语/电竞词。只收中文词形,英文名走英文键盘。
add_supplement(
    # 热门游戏名
    "原神 王者荣耀 英雄联盟 绝地求生 和平精英 怪物猎人 "
    "黑神话悟空 塞尔达传说 宝可梦 我的世界 迷你世界 蛋仔派对 "
    "星穹铁道 崩坏三 绝区零 鸣潮 永劫无间 三角洲行动 "
    "无畏契约 守望先锋 炉石传说 魔兽世界 地下城与勇士 "
    "穿越火线 逆水寒 剑网三 燕云十六声 光遇 第五人格 "
    "阴阳师 明日方舟 少女前线 碧蓝航线 恋与深空 光与夜之恋 "
    "世界之外 无期迷途 白荆回廊 尘白禁区 战双帕弥什 幻塔 "
    "七日世界 暗区突围 金铲铲之战 云顶之弈 梦幻西游 "
    "大话西游 问道 剑侠情缘 天涯明月刀 倩女幽魂 一梦江湖 "
    "江南百景图 旅行青蛙 动物森友会 马里奥派对 星之卡比 "
    "艾尔登法环 只狼 仁王 卧龙 刺客信条 荒野大镖客 "
    "侠盗猎车手 巫师三 死亡搁浅 最后生还者 "
    "战神 漫威蜘蛛侠 地平线 底特律变人 双人成行 胡闹厨房 "
    "星露谷物语 泰拉瑞亚 饥荒 戴森球计划 异星工厂 环世界 "
    "文明六 全面战争 三国志 信长之野望 钢铁雄心 欧陆风云 "
    "群星 缺氧 杀戮尖塔 哈迪斯 空洞骑士 蔚蓝 奥日 "
    "茶杯头 盐与避难所 死亡细胞 以撒的结合 小丑牌 "
    "动物派对 猛兽派对 咩咩启示录 潜水员戴夫 暖雪 "
    "火山的女儿 揽星者 逸剑风云决 大侠立志传 嗜血印 "
    "仙剑奇侠传 轩辕剑 古剑奇谭 太吾绘卷 鬼谷八荒 "
    "中国式家长 房产达人 模拟人生 "
    "城市天际线 欧洲卡车模拟 农场模拟 欧洲飞车 "
    "极品飞车 地平线五 尘埃拉力赛 神力科莎 "
    "实况足球 街头霸王 拳皇 铁拳 罪恶装备 碧蓝幻想 "
    "怪物猎人崛起 怪物猎人曙光 怪物猎人冰原 怪物猎人荒野 "
    "怪物猎人世界 猎人 随从猫 艾露猫 牙猎犬 "
    "太刀 大剑 双刀 片手剑 大锤 狩猎笛 长枪 铳枪 斩斧 "
    "盾斧 操虫棍 轻弩 重弩 弓箭 弓手 剑士 斩味 会心 "
    "弱点特效 超会心 看破 攻击珠 防御珠 达人珠 痛击珠 "
    "配装 猫饭 猫车 剥取 捕获 讨伐 历战 怪异化 傀异化 "
    "天慧龙 爵银龙 原初爵银龙 岚龙 霞龙 炎王龙 炎妃龙 "
    "冰咒龙 溟波龙 麒麟 钢龙 炎戈龙 泡狐龙 斩龙 电龙 "
    "迅龙 轰龙 角龙 雌火龙 雄火龙 火龙 樱火龙 苍火龙 "
    "黑狼鸟 毒妖鸟 飞雷龙 蛮颚龙 恐暴龙 碎龙 猛牛龙 "
    "泥鱼龙 水妖鸟 浮空龙 风漂龙 骨锤龙 土砂龙 搔鸟 "
    "大贼龙 毒怪鸟 眩鸟 泥翁龙 人鱼龙 冰鲨 雪鬼兽 "
    "妃蜘蛛 镰鼬龙王 伞鸟 河童蛙 奇怪龙 雪狮子 白兔兽 "
    "青熊兽 赤甲兽 镰鼬龙 狗龙 速龙王 跳狗龙 "
    # 游戏品类与玩法
    "单机游戏 网络游戏 手机游戏 电脑游戏 主机游戏 掌机 "
    "角色扮演 动作游戏 射击游戏 策略游戏 模拟经营 益智游戏 "
    "恐怖游戏 冒险游戏 竞速游戏 格斗游戏 音游 桌游 卡牌游戏 "
    "塔防游戏 生存游戏 沙盒游戏 开放世界 线性关卡 魂类 "
    "肉鸽 游戏外设 手柄 摇杆 方向键 "
    "扳机键 肩键 背键 连发 宏按键 机械轴 青轴 红轴 茶轴 "
    "黑轴 银轴 静电容 光轴 磁轴 霍尔摇杆 漂移 校准 "
    "帧率 刷新率 分辨率 画质 特效 光追 光线追踪 抗锯齿 "
    "垂直同步 动态模糊 景深 材质 纹理 贴图 建模 渲染 "
    "服务器 延迟 丢包 卡顿 掉帧 闪退 崩溃 存档 读档 "
    "自动存档 云存档 备份存档 二周目 多周目 通关 全成就 "
    "白金奖杯 奖杯 成就系统 收集品 支线任务 主线任务 "
    "日常任务 周常任务 限时活动 活动奖励 签到奖励 累充 "
    "首充 月卡 战令 通行证 赛季 段位 排位赛 匹配机制 "
    "匹配系统 天梯 竞技场 决斗场 副本 团本 秘境 深渊 "
    "爬塔 刷本 刷图 刷怪 刷材料 刷金币 搬砖 倒金 商人 "
    "工作室 脚本 外挂 封号 解封 举报系统 语音聊天 "
    "组队 开黑 车队 固定队 散人 野队 指挥 团长 队长 "
    "坦克 治疗 输出 辅助 射手 法师 战士 刺客 坦克位 "
    "打野 中单 上单 下路 辅助位 游走 抓人 反野 控龙 "
    "大龙 小龙 主宰 暴君 先知主宰 风暴龙王 兵线 补刀 "
    "推塔 守塔 偷塔 带线 分推 团战 开团 先手 后手 "
    "控制 减速 眩晕 沉默 击飞 击退 嘲讽 护盾 治疗量 "
    "暴击 爆伤 攻速 移速 冷却 缩减 吸血 回血 蓝量 "
    "法力值 生命值 攻击力 法术强度 物理防御 法术防御 "
    "穿透 破甲 韧性 免伤 减伤 增伤 易伤 标记 叠层 "
    "连招 技能冷却 大招 小技能 被动技能 主动技能 天赋 "
    "符文 铭文 出装 神装 六神装 核心装 防御装 输出装 "
    "打野刀 惩戒 闪现 治疗术 净化 眩晕术 疾跑 狂暴 "
    "终结 弱化 干扰 传送 斩杀 恢复 "
    "抽卡 卡池 限定池 常驻池 武器池 角色池 保底 小保底 "
    "大保底 歪了 出货 出金 出紫 十连 单抽 垫池子 "
    "原石 纠缠之缘 相遇之缘 创世结晶 摩拉 树脂 浓缩树脂 "
    "脆弱树脂 圣遗物 词条 主词条 副词条 暴击率 暴击伤害 "
    "元素精通 元素充能 攻击力百分比 生命值百分比 "
    "命之座 命座 天赋等级 技能等级 角色等级 武器精炼 "
    "精炼等级 突破材料 培养材料 天赋书 经验书 摩拉本 "
    "地脉之花 秘境副本 周本 世界等级 冒险等阶 尘歌壶 "
    "深境螺旋 幻想真境剧诗 幽境危战 纳塔 枫丹 须弥 "
    "稻妻 璃月 蒙德 至冬 坎瑞亚 天空岛 旅行者 "
    "派蒙 温迪 钟离 雷电将军 纳西妲 芙宁娜 玛薇卡 "
    "胡桃 甘雨 神里绫华 神里绫人 八重神子 宵宫 "
    "万叶 枫原万叶 夜兰 行秋 香菱 班尼特 莫娜 "
    "迪卢克 可莉 阿贝多 优菈 申鹤 云堇 荒泷一斗 "
    "久岐忍 鹿野院平藏 柯莱 提纳里 赛诺 妮露 艾尔海森 "
    "迪希雅 米卡 白术 卡维 绮良良 林尼 琳妮特 菲米尼 "
    "那维莱特 莱欧斯利 夏洛蒂 娜维娅 千织 闲云 嘉明 "
    "阿蕾奇诺 克洛琳德 希格雯 艾梅莉埃 基尼奇 玛拉妮 "
    "卡齐娜 恰斯卡 欧洛伦 希诺宁 茜特菈莉 蓝砚 伊安珊 "
    "瓦雷莎 塔利雅 丝柯克 爱可菲 伊涅芙 菈乌玛 奈芙尔 "
    "菲林斯 雅珂达 杜林 哥伦比娅 兹白 "
    "开拓者 三月七 丹恒 姬子 瓦尔特 希儿 布洛妮娅 "
    "杰帕德 克拉拉 彦卿 白露 景元 卡芙卡 银狼 "
    "罗刹 镜流 托帕 藿藿 银枝 阮梅 真理医生 黑天鹅 "
    "花火 黄泉 砂金 知更鸟 波提欧 流萤 翡翠 云璃 "
    "椒丘 飞霄 灵砂 貊泽 乱破 忘归人 星期日 大黑塔 "
    "阿格莱雅 缇宝 万敌 遐蝶 那刻夏 风堇 赛飞儿 "
    "白厄 刻律德菈 海瑟音 长夜月 丹恒腾荒 昔涟 "
    # 电竞与直播游戏词
    "电竞 职业选手 俱乐部 战队 教练 分析师 领队 替补 "
    "首发阵容 转会期 转会 续约 退役 复出 首秀 冠军 "
    "亚军 季军 决赛 半决赛 四分之一决赛 小组赛 淘汰赛 "
    "瑞士轮 双败淘汰 单败淘汰 败者组 胜者组 复活赛 "
    "让一追二 让二追三 横扫 零封 翻盘 逆风翻盘 绝境翻盘 "
    "偷家 守家 泉水 复活甲 名刀司命 辉月 金身 复活 "
    "直播间 主播 解说 嘉宾 弹幕礼物 飞机 火箭 超级火箭 "
    "办卡 续费 粉丝牌 贵宾 皇帝 国王 公爵 伯爵 子爵 "
    "陪玩 代练 上分 掉分 晋级赛 渡劫 守门员 演员 导演 "
    "狙击 撞车 明星局 高端局 低端局 鱼塘局 炸鱼 虐菜 "
    "人机局 匹配局 排位局 巅峰赛 巅峰分 战力 英雄战力 "
    "国服 省标 市标 区标 村标 金标 银标 铜标 小国标 "
    "大国标 万战 千场 百场 胜率 场次 熟练度 "
    "皮肤 限定皮肤 史诗皮肤 传说皮肤 神话皮肤 典藏皮肤 "
    "星传说 抽奖皮肤 免费皮肤 碎片商店 皮肤碎片 英雄碎片 "
    "点券 钻石夺宝 积分夺宝 荣耀水晶 王者水晶 幸运值 "
    "亲密关系 恋人 基友 死党 闺蜜 情侣皮肤 关系称号 "
    "游戏好友 黑名单 屏蔽词 敏感词 和谐词 语音转文字 "
    "快捷消息 信号 集合 撤退 进攻 防守 请求支援 "
    "敌人消失 草丛 视野 眼位 插眼 排眼 真眼 假眼 "
    "河道 野区 红区 蓝区 红爸爸 蓝爸爸 河蟹 蜥蜴 "
    "三狼 六鸟 石甲虫 魔沼蛙 峡谷先锋 元素巨龙 远古巨龙 "
    "纳什男爵 男爵之手 巨龙之魂 炼金科技巨龙 海克斯科技 "
    "海克斯 符文之地 召唤师峡谷 嚎哭深渊 扭曲丛林 "
    "水晶枢纽 防御塔 外塔 内塔 高地塔 门牙塔 水晶 "
    "超级兵 炮车 近战兵 远程兵 兵营 泉水商店 出门装 "
    "多兰剑 多兰盾 多兰戒 腐败药水 治疗宝珠 女神之泪 "
    "耀光 蜂刺 小木锤 净蚀 考尔菲德战锤 十字镐 暴风大剑 "
    "无尽之刃 饮血剑 守护天使 复活甲 中娅沙漏 帽子 "
    "虚空之杖 法穿棒 鬼书 莫雷洛秘典 "
    "冰杖 面具 兰德里的苦楚 影焰 "
    "卢登的回声 卢登的伴随 血手 "
    "兰顿之兆 亡者的板甲 荆棘之甲 反甲 振奋盔甲 "
    "自然之力 狂徒铠甲 暖机甲 救赎 米凯尔的祝福 "
    "坩埚 钢铁烈阳之匣 鸟盾 骑士之誓 基克的聚合 "
    "流水法杖 炽热香炉 救赎之光 月石再生器 帝国指令 "
    "舒瑞娅的战歌 皇冠 涡轮炼金罐 日炎圣盾 冰霜之心 "
    "冰心 凛冬之临 末日寒冬 巨型九头蛇 贪欲九头蛇 "
    "提亚马特 渴血战斧 挺进破坏者 三相之力 神圣分离者 "
    "破败王者之刃 破败 智慧末刃 纳什之牙 巫妖之祸 "
    "视界专注 影焰 余烬之冠 恶意 "
    "兰德里的折磨 黑火炬 黯影阔剑 机会 收集者 "
    "海妖杀手 智慧末刃 幻影之舞 绿叉 疾射火炮 火炮 "
    "卢安娜的飓风 分裂弓 暴风之剑 饮血剑 守护天使 "
    "死亡之舞 血色之刃 巨蛇之牙 毒蛇之牙 "
    "黑色切割者 黑切 斯特拉克 血手 死亡之舞 "
    "大饮魔刀 智慧末刃 自然之力 "
    "振奋盔甲 狂徒铠甲 兰顿之兆 亡者的板甲 荆棘之甲 "
    "冰霜之心 凛冬之临 末日寒冬 巨型九头蛇 贪欲九头蛇 ",
    3.8, "game")
# 网络热词补充(3.8):近几年热梗/网络日常,三表偏旧收不全
add_supplement(
    "绝绝子 破大防 夺笋 奥利给 凡尔赛 割韭菜 社畜 "
    "干饭人 奶茶续命 咖啡续命 熬夜冠军 选择困难症 "
    "显眼包 搭子 饭搭子 旅游搭子 游戏搭子 学习搭子 "
    "特种兵旅游 多巴胺穿搭 美拉德穿搭 格雷系穿搭 新中式 "
    "马面裙 簪花 汉服 旗袍 洛丽塔 氛围感 松弛感 高级感 "
    "仪式感 破碎感 清冷感 班味 活人感 牛马 窝囊费 淡人 "
    "浓人 偷感 人机感 发疯文学 废话文学 网抑云 深夜emo "
    "破防了 绷不住了 笑不活了 心态崩了 逆天 离谱 炸裂 "
    "看傻了 目瞪口呆 石化 裂开 躺平了 摆烂了 开摆了 "
    "卷不动了 卷生卷死 摸鱼日常 打工日常 社畜日常 "
    "纯欲风 辣妹风 甜酷风 学院风 复古风 港风 日系风 "
    "韩系风 小香风 名媛风 千金风 御姐风 少年感 少女感 "
    "妈味 爹味 人味 死人感 "
    "多巴胺 内啡肽 血清素 肾上腺素 催产素 皮质醇 褪黑素 "
    "荷尔蒙 显眼包本包 退退退 栓扣 芭比扣 尊嘟假嘟 "
    "尊嘟 假嘟 鼠鼠我呀 鸭鸭我呀 猫猫我呀 狗狗我呀 "
    "i人 e人 社恐人 社牛人 淡人浓人 浓淡相宜 ",
    3.8, "net")
# 科技补充(3.8):AI/编程/数码新词,THUOCL IT 是 2016 年的表
add_supplement(
    "智能体 提示词 提示工程 幻觉 微调 推理 蒸馏 量化 "
    "上下文窗口 向量数据库 检索增强 生成式人工智能 "
    "多模态 文生图 文生视频 图生视频 数字人 虚拟主播 "
    "大语言模型 基础模型 预训练 后训练 强化学习 "
    "人类反馈 思维链 工具调用 函数调用 智能代理 "
    "多智能体 具身智能 世界模型 视频生成 图像生成 "
    "语音合成 语音克隆 声音克隆 换脸 深伪 深度伪造 "
    "数字水印 内容审核 敏感词过滤 风险控制 推荐系统 "
    "个性化推荐 千人千面 信息茧房 回音室 过滤气泡 "
    "算法偏见 数据偏见 模型偏见 幻觉率 准确率 召回率 "
    "转化率 点击率 曝光量 播放量 完播率 互动率 "
    "留存率 次日留存 七日留存 月活 日活 周活 "
    "月活跃用户 日活跃用户 新增用户 注册用户 付费用户 "
    "会员用户 超级会员 高级会员 普通会员 试用会员 "
    "终身会员 永久会员 月度会员 年度会员 季度会员 "
    "编程 代码 程序 软件 硬件 系统 网络 数据库 "
    "服务器 客户端 前端 后端 全栈 移动端 桌面端 "
    "网页端 小程序端 骁龙芯片 天玑芯片 麒麟芯片 "
    "澎湃芯片 紫光展锐 苹果芯片 英特尔芯片 英伟达显卡 "
    "开源模型 闭源模型 模型权重 模型参数 参数量 "
    "训练数据 推理速度 生成速度 输出速度 响应速度 "
    "延迟时间 首字延迟 吞吐量 并发量 请求量 访问量 "
    "调用量 使用量 消耗量 免费额度",
    3.8, "tech")

ESSAY = {}
_essay_path = os.path.join(CACHE, "essay-simp", "essay-zh-hans.txt")
if os.path.exists(_essay_path):
    with open(_essay_path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 2 and parts[1].isdigit():
                ESSAY[parts[0]] = int(parts[1])
else:
    print("警告: essay-simp 词频不存在,退回 jieba 词频"
          "(git clone https://github.com/rime/rime-essay-simp .cache/essay-simp)")

# 字幕口语词频:hermitdave/FrequencyWords zh_50k(OpenSubtitles,
# 内容 CC BY-SA 4.0,.cache/freqwords/content/2016/zh/zh_50k.txt),
# 只作口语校准与 essay 混合,不单独决定排序
SUBTITLE = {}
_sub_path = os.path.join(CACHE, "freqwords", "content", "2016", "zh",
                         "zh_50k.txt")
if os.path.exists(_sub_path):
    with open(_sub_path, encoding="utf-8") as f:
        for line in f:
            parts = line.split()
            if len(parts) == 2 and parts[1].isdigit():
                SUBTITLE[parts[0]] = int(parts[1])

# THUOCL 全分类(MIT):文件 -> (取前 N 条, 榜首保底分, 榜尾保底分)。
# DF 是领域文档频、跨类不可比,只在类内按名次衰减给保底分;
# 只补词表缺口(已有词频的词不抬分),地名/人名/成语给高一档。
THUOCL_CATS = {
    "THUOCL_diming.txt": (12000, 3.5, 2.7, "place"),  # 地名
    "THUOCL_lishimingren.txt": (7000, 3.4, 2.7, "person"),  # 历史名人
    "THUOCL_chengyu.txt": (8000, 3.4, 2.7, "culture"),  # 成语
    "THUOCL_caijing.txt": (99999, 3.3, 2.6, "pro"),  # 财经
    "THUOCL_car.txt": (99999, 3.3, 2.6, "life"),  # 汽车
    "THUOCL_food.txt": (7000, 3.3, 2.6, "life"),  # 食物
    "THUOCL_medical.txt": (9000, 3.3, 2.6, "pro"),  # 医疗
    "THUOCL_IT.txt": (12000, 3.3, 2.6, "tech"),  # IT
    "THUOCL_animal.txt": (6000, 3.2, 2.5, "life"),  # 动物
    "THUOCL_law.txt": (6000, 3.2, 2.5, "pro"),  # 法律
    "THUOCL_poem.txt": (4000, 3.2, 2.6, "culture"),  # 诗词名句
}
THUOCL_FLOOR = {}
CHENGYU_FLOOR = {}
for _fname, (_cap, _top, _bottom, _cat) in THUOCL_CATS.items():
    _path = os.path.join(CACHE, "thuocl", "data", _fname)
    if not os.path.exists(_path):
        continue
    _rank = 0
    with open(_path, encoding="utf-8-sig") as f:
        for line in f:
            if _rank >= _cap:
                break
            _parts = line.split()
            if not _parts:
                continue
            w = _parts[0].lstrip("\ufeff")
            _maxlen = 7 if _fname == "THUOCL_poem.txt" else 5
            if not (2 <= len(w) <= _maxlen
                    and all("\u4e00" <= c <= "\u9fff" for c in w)):
                continue
            _rank += 1
            _score = _top - (_top - _bottom) * (
                math.log10(_rank) / math.log10(max(_cap, 10))
                if _cap < 99999 else min(1.0, math.log10(_rank) / 4.0))
            if _score > THUOCL_FLOOR.get(w, 0):
                THUOCL_FLOOR[w] = _score
            if _fname == "THUOCL_chengyu.txt":
                CHENGYU_FLOOR[w] = max(CHENGYU_FLOOR.get(w, 0), _score)
            WORD_CATS.setdefault(w, set()).add(_cat)
if not THUOCL_FLOOR:
    print("警告: THUOCL 词表不存在,领域补缺跳过"
          "(git clone https://github.com/thunlp/THUOCL .cache/thuocl)")

def plain(py):
    # 带调 ü(ǖǘǚǜ)去调会丢掉 ü 变 u,与 CEDICT 的 v 不一致,先映射
    for _u in "ǖǘǚǜü":
        py = py.replace(_u, "v")
    for _u in "ǕǗǙǛÜ":
        py = py.replace(_u, "v")
    s = unicodedata.normalize("NFD", py)
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    return s.lower()

char_py = {}
with open(os.path.join(CACHE, "pinyin.txt"), encoding="utf-8") as f:
    for line in f:
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        m = re.match(r"U\+([0-9A-Fa-f]+):\s*([^#]+)#\s*(.)", line)
        if not m:
            continue
        ch = m.group(3)
        pys = []
        for p in m.group(2).split(","):
            p = plain(p.strip())
            if p and p not in pys and re.fullmatch(r"[a-z]+", p):
                pys.append(p)
        if pys:
            char_py[ch] = pys

# 通用规范汉字表分级:1=一级3500常用 2=二级3000 3=三级1605 4=表外
LEVEL = {}
with open(os.path.join(CACHE, "tongyong8105.txt"), encoding="utf-8") as f:
    table8105 = [ln.strip() for ln in f if ln.strip()]
assert len(table8105) == 8105, len(table8105)
for i, ch in enumerate(table8105):
    LEVEL[ch] = 1 if i < 3500 else (2 if i < 6500 else 3)

# 繁体过滤(0.0.30):OpenCC T2S 单字映射(繁->简)里的表外字是纯繁体字
# (樂來類這國等),简体字表/词典里滤掉;8105表内的乾釐麽等是规范字,
# 简体也在用,保留。楽是日式新字体异体,OpenCC 没收,单列。
TRAD_ONLY = {"楽"}
_opencc = os.path.join(BASE, "assets", "opencc.txt")
if os.path.exists(_opencc):
    _sec = None
    with open(_opencc, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if line == "#S2T":
                _sec = "s2t"
                continue
            if line == "#T2S":
                _sec = "t2s"
                continue
            if _sec != "t2s" or "\t" not in line:
                continue
            a, b = line.split("\t")[:2]
            if len(a) == 1 and len(b) == 1 and a != b \
                    and LEVEL.get(a, 4) == 4:
                TRAD_ONLY.add(a)
else:
    print("警告: assets/opencc.txt 不存在,繁体过滤跳过"
          "(build.sh 已把 OpenCC 生成排在词典前面)")

def keep_char(ch):
    """豆腐块+繁体过滤:8105表内全留;表外只留GBK能编码的BMP字
    (异体/人名常用字手机字体基本都有),扩展区表外字与纯繁体字滤掉。"""
    if ch in TRAD_ONLY:
        return False
    if ch in LEVEL:
        return True
    if ord(ch) > 0xFFFF:
        return False
    try:
        ch.encode("gbk")
        return True
    except UnicodeEncodeError:
        return False

jieba_freq = {}
char_freq = defaultdict(int)
with open(os.path.join(CACHE, "jieba-dict.txt"), encoding="utf-8") as f:
    for line in f:
        parts = line.split()
        if len(parts) < 2:
            continue
        w, freq = parts[0], int(parts[1])
        if len(w) == 1 and w in char_py:
            char_freq[w] = max(char_freq[w], freq)
        elif 2 <= len(w) <= 6:
            jieba_freq[w] = max(jieba_freq.get(w, 0), freq)
for ch, freq in ESSAY.items():
    if len(ch) == 1 and ch in char_py:
        char_freq[ch] = max(char_freq[ch], freq)

def score_of(word, freq=0):
    """开源词频分:essay(输入法场景)0.45 与字幕口语词频 0.55
    加权混合(聊天打字更接近字幕对话,原 0.62/0.38 时手机/睡觉
    这类口语词被时间/建立等书面词压住,扩充首字母语料验证后调),
    jieba 校准兜底(+0.34 中位差),补充词保底 4.8,封顶 5.9 防
    的/我 这类超高频单字在 DP 里压垮多字词。
    freq 是 jieba 词频(单字传字频)。"""
    parts = []
    if word in ESSAY:
        parts.append((0.45, math.log10(ESSAY[word] + 10)))
    if word in SUBTITLE:
        parts.append((0.55, math.log10(SUBTITLE[word] + 10)))
    if parts:
        s = sum(w * v for w, v in parts) / sum(w for w, _ in parts)
        # 两表都收说明是真常用词,给小额共识加成
        if len(parts) == 2:
            s += 0.25
    else:
        s = -1.0
    jf = freq or jieba_freq.get(word, 0)
    if jf > 0:
        js = math.log10(jf + 10) + (0.34 if ESSAY else 0) - 0.15
        if parts and len(word) >= 2 and js > s + 0.35:
            # jieba 书面/新闻语料与输入法/对话词频分歧过大时只留小幅
            # 校准(召集新闻高分曾压过着急口语);分歧不大时照常兜底
            # (如今/如果这类两表一致或接近的保留 jieba 校准)
            s = max(s, s + 0.12)
        else:
            s = max(s, js) if parts else js
    if word in SUPPLEMENT:
        s = max(s, SUPPLEMENT[word])
    return min(s, 5.9)

# 字频自然规律(候选排序专项):essay 单字条目频不是真实字频
# (伱 essay 5504、恏 2481、悳 612 这类生僻字被词表条目抬到
# 常用字前面)。真字频从词频反推:essay+字幕两表按总量归一、
# 词频按字数均摊到每个字(Zipf 分布),的/我/你/是/了居前,
# 猫>>淼、呵>>锕、你>>伱。再叠通用规范汉字表分级先验:
# 一级不扣、二级 -0.15、三级 -0.45、表外 -0.8——同频时
# 常用字在前、生僻复杂字在后。旧分保留 45% 防整句 DP 失衡。
CHAR_SHARE = defaultdict(float)
for _src, _wgt in ((ESSAY, 0.45), (SUBTITLE, 0.55)):
    _tot = sum(_src.values()) or 1
    for _w, _f in _src.items():
        for _c in _w:
            CHAR_SHARE[_c] += _wgt * _f / _tot / len(_w)
LEVEL_PEN = {1: 0.0, 2: 0.15, 3: 0.45, 4: 0.8}

def char_score(ch):
    old = score_of(ch, char_freq.get(ch, 0))
    share = CHAR_SHARE.get(ch, 0)
    if share > 0:
        derived = 5.9 + 0.9 * (math.log10(share) + 1.35)
        s = 0.7 * old + 0.3 * derived
    else:
        s = old - 0.6  # 两表词里都没出现过:真生僻,垫后
    s -= LEVEL_PEN[LEVEL.get(ch, 4)]
    if ch in SUPPLEMENT:
        s = max(s, SUPPLEMENT[ch])
    return min(s, 5.9)

def rare_pen(word):
    """多字词含生僻字扣分:复杂词不压常用词,封顶 0.6。"""
    pen = sum(0.2 if LEVEL.get(c, 4) == 3 else
              0.4 if LEVEL.get(c, 4) == 4 else 0.0 for c in word)
    return min(pen, 0.6)

# 词表并集:essay + jieba + THUOCL IT 补缺 + 补充词,按开源词频分截断
vocab = set(jieba_freq) | set(SUPPLEMENT)
vocab |= {w for w in ESSAY if 2 <= len(w) <= 6}
thuocl_added = 0
for w in THUOCL_FLOOR:
    if w not in vocab:
        vocab.add(w)
        thuocl_added += 1
words = []
for w in vocab:
    if not all(c in char_py and keep_char(c) for c in w):
        continue
    s = score_of(w)
    if w in CHENGYU_FLOOR:
        s = max(s, CHENGYU_FLOOR[w])
    if len(w) == 4 and score_of(w[:2]) >= 3.8 and score_of(w[2:]) >= 3.8:
        s += 0.8
    if w not in SUPPLEMENT:
        s -= rare_pen(w)
    if s < 0:
        # THUOCL 补缺词按类内名次保底,不压已有词频的词
        s = THUOCL_FLOOR.get(w, 3.0)
    words.append((w, s))
words.sort(key=lambda x: (-x[1], x[0]))  # 同分按词序,截断结果可复现
words = words[:185000]
print(f"vocab={len(vocab)} thuocl_added={thuocl_added} kept={len(words)} "
      f"min_score={words[-1][1]:.2f}")

cand = defaultdict(dict)
def add(key, score, text):
    old = cand[key].get(text)
    if old is None or score > old:
        cand[key][text] = score
    # ü 别名:canonical v(lvxing/nvren),u 打法(luxing/nuren)也出,
    # 扣 0.5 不抢 lu/nu 本音词
    if "v" in key:
        alias = re.sub(r"(?<=[nl])v", "u", key)
        if alias != key:
            old = cand[alias].get(text)
            if old is None or score - 0.5 > old:
                cand[alias][text] = score - 0.5

# CC-CEDICT 词级读音:.cache/cedict.txt,格式 繁 简 [pin1 yin1] /释义/
# 只取简体词的去调读音组合;音节数与字数对不上的(儿化/缩略)不校验
CEDICT = defaultdict(set)
_cedict_path = os.path.join(CACHE, "cedict.txt")
if os.path.exists(_cedict_path):
    with open(_cedict_path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            m = re.match(r"\S+ (\S+) \[([^\]]+)\]", line)
            if not m:
                continue
            w, py = m.group(1), m.group(2)
            # 专名读音首字母大写(Yi1 qian1/San1 xia2),不 lower
            # 会被 [a-z]+ 校验整批漏掉,退回笛卡尔积造假读音
            syls = [re.sub(r"[0-9']", "", s).replace("u:", "v").lower()
                    for s in py.split()]
            if len(syls) == len(w) and all(
                    re.fullmatch(r"[a-z]+", s) for s in syls):
                CEDICT[w].add(tuple(syls))
else:
    print("警告: CC-CEDICT 不存在,词级读音校验跳过"
          "(build.sh 会下载 .cache/cedict.txt)")
print(f"cedict words={len(CEDICT)}")

def derive(w):
    """CEDICT 没收的词按已校验子词组合推导读音:DP 切分,子词
    (len>=2)用 CEDICT 标的读音,单字用主读音;目标依次最大化
    已校验覆盖字数、最小化多音单字数、最小化段数。返回
    (读音 key 集合, 已校验覆盖字数)。真的假的=真的+假的 全覆盖;
    搜索框=搜索+框 部分覆盖。"""
    n = len(w)
    dp = [dict() for _ in range(n + 1)]
    dp[0][(0, 0, 0)] = {()}
    for i in range(n):
        for (ac, negamb, negpieces), tuples in list(dp[i].items()):
            pys = char_py.get(w[i], [])
            if pys:
                amb = 1 if len(pys) > 1 else 0
                ns = (ac, negamb - amb, negpieces - 1)
                s = dp[i + 1].setdefault(ns, set())
                for t in tuples:
                    s.add(t + (pys[0],))
            for j in range(i + 2, n + 1):
                piece = w[i:j]
                if piece in CEDICT:
                    ns = (ac + (j - i), negamb, negpieces - 1)
                    s = dp[j].setdefault(ns, set())
                    for t in tuples:
                        for syls in CEDICT[piece]:
                            s.add(t + syls)
        for k in range(i + 1, n + 1):
            if len(dp[k]) > 1:
                best = max(dp[k])
                dp[k] = {best: set(list(dp[k][best])[:16])}
    if not dp[n]:
        return set(), 0
    best = max(dp[n])
    return {"".join(t) for t in dp[n][best]}, best[0]

cedict_checked = 0
derived_full = derived_partial = 0
for w, base in words:
    attested = CEDICT.get(w)
    if attested:
        cedict_checked += 1
        if len(attested) > 1:
            def _mismatch(syls):
                return sum(1 for c, sy in zip(w, syls)
                           if char_py.get(c) and sy != char_py[c][0])
            _min = min(_mismatch(syls) for syls in attested)
            for syls in attested:
                add("".join(syls), base - 1.0 * (_mismatch(syls) - _min), w)
        else:
            for syls in attested:
                add("".join(syls), base, w)
        continue
    keys, covered_chars = derive(w)
    for key in keys:
        add(key, base, w)
    if covered_chars >= len(w):
        derived_full += 1
        continue  # 全覆盖推导可信,不再生成笛卡尔积假读音
    derived_partial += 1
    if base < 2.9:
        # 低分补缺词只留推导读音,不生成笛卡尔积变体:
        # 领域词扩充后变体 key 会把资产撑大一半,生僻词
        # 次读音可达性不值这个体积
        continue
    # 推导不全:笛卡尔积变体只作兜底,重罚 -3.2/处(原 -1.6 时
    # 我的(wodi 3.72)压卧底、的是(deti)压得体)。真次读音词
    # 仍可达/进展开,但不抢同音真词首选
    combos = [("", 0)]
    for c in w:
        pys = char_py[c][:2]
        combos = [(pre + p, v + (0 if i == 0 else 1))
                  for pre, v in combos for i, p in enumerate(pys)][:8]
    for key, variants in combos:
        if variants and key not in keys:
            add(key, base - 3.2 * variants, w)
print(f"cedict checked={cedict_checked}/{len(words)} "
      f"derived_full={derived_full} derived_partial={derived_partial}")

for ch, pys in char_py.items():
    freq = char_freq.get(ch, 0)
    if freq <= 0 and ch not in SUPPLEMENT:
        continue
    if not keep_char(ch):
        continue
    base = char_score(ch)
    for i, p in enumerate(pys[:3]):
        # 次读音扣分 2.0/位(0.0.30,原1.2):是(ti)/不(fou)这类
        # 高频字次读音不混进 t/f 首字母常用字,地(de)不抢得(de)
        add(p, base - 2.0 * i, ch)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
n = 0
with open(OUT, "w", encoding="utf-8") as f:
    for key in sorted(cand):
        # 字典序:词频分降序,原始分完全相同按词序(可复现)
        items = sorted(cand[key].items(),
                       key=lambda x: (-x[1], x[0]))[:40]
        f.write(key + "\t" + " ".join(f"{t}:{s:.2f}" for t, s in items) + "\n")
        n += 1
print(f"keys={n} size={os.path.getsize(OUT)/1048576:.2f}MB")

# 词典分类标签 assets/dict-cats.txt:按 (掩码,是否基础词) 分组,
# 每行 掩码<TAB>基础标记(1/0)<TAB>词 词 ...;掩码位序=CAT_ORDER。
# 基础词=essay/jieba/字幕收了或口语补充(4.8 一档,无分类标签
# 的补充词):关掉分类仍保留。只写最终保留词表里的词。
_cat_groups = {}
_cat_counts = {c: 0 for c in CAT_ORDER}
for _w, _s in words:
    _cats = WORD_CATS.get(_w)
    if not _cats:
        continue
    _mask = 0
    for _c in _cats:
        _mask |= 1 << CAT_ORDER.index(_c)
        _cat_counts[_c] += 1
    _base = 1 if (_w in ESSAY or _w in SUBTITLE or _w in jieba_freq
                  or SUPPLEMENT.get(_w, 0) >= 4.8) else 0
    _cat_groups.setdefault((_mask, _base), []).append(_w)
with open(CATS_OUT, "w", encoding="utf-8") as f:
    for (_mask, _base) in sorted(_cat_groups):
        _ws = sorted(_cat_groups[(_mask, _base)])
        f.write(f"{_mask}\t{_base}\t" + " ".join(_ws) + "\n")
print(f"dict-cats groups={len(_cat_groups)} "
      f"size={os.path.getsize(CATS_OUT)/1024:.0f}KB counts={_cat_counts}")

# 单字全表(0.0.28 分级,0.0.30 分段写出):通用规范汉字表
# 一级->二级->三级->表外GBK,同级内按字频(多音字次读音扣分
# 1.6/位,台/叹/它这类次读音常用字不混 yi 前排;热词抬分),
# 同级扩展区字垫后;豆腐块与纯繁体字已在 keep_char 过滤。
# 每行 音节<TAB>一级<TAB>二级<TAB>三级<TAB>表外,展开页按
# 一级->二级->词->三级->表外 分区。只给展开页,不进顶栏排序。
def char_sort_key(item):
    ch, s = item
    # 字典序:分级->扩展区垫后->字频分降序,同分按字序
    return (LEVEL.get(ch, 4), 1 if ord(ch) > 0xFFFF else 0, -s, ch)

char_cand = defaultdict(dict)
dropped = 0
for ch, pys in char_py.items():
    if not keep_char(ch):
        dropped += 1
        continue
    base = char_score(ch)
    for i, p in enumerate(pys):
        s = base - 1.6 * i
        old = char_cand[p].get(ch)
        if old is None or s > old:
            char_cand[p][ch] = s
        # ü 字展开页 lu/nu 下也露(绿/女),canonical 仍是 lv/nv
        if re.match(r"[nl]v", p):
            alias = p[0] + "u" + p[2:]
            old = char_cand[alias].get(ch)
            if old is None or s - 0.5 > old:
                char_cand[alias][ch] = s - 0.5
total_chars = 0
level_entries = defaultdict(int)
with open(CHARS_OUT, "w", encoding="utf-8") as f:
    for key in sorted(char_cand):
        items = sorted(char_cand[key].items(), key=char_sort_key)
        total_chars += len(items)
        sections = ["", "", "", ""]
        for t, _ in items:
            lv = LEVEL.get(t, 4)
            level_entries[lv] += 1
            sections[lv - 1] += t
        f.write(key + "\t" + "\t".join(sections) + "\n")
print(f"chars keys={len(char_cand)} entries={total_chars} "
      f"size={os.path.getsize(CHARS_OUT)/1024:.0f}KB dropped_chars={dropped} "
      f"trad_only={len(TRAD_ONLY)}")
print("level entries:", dict(sorted(level_entries.items())))
for k in ("le", "lai", "yi", "li", "wang", "da", "ben", "miao", "yan", "yao"):
    items = sorted(char_cand.get(k, {}).items(), key=char_sort_key)
    print(k, len(items), "".join(t for t, _ in items[:16]),
          "...", "".join(t for t, _ in items[-6:]))
for k in ("dazi", "yuyin", "dianji", "buju", "wo", "de", "ta", "shi",
          "xianzai", "shurufa", "wenti", "tingzhi", "ranhou", "jianpan",
          "meiyou", "yinggai", "nanyizhixin", "nihao", "xiexie"):
    items = sorted(cand.get(k, {}).items(),
                   key=lambda x: (-x[1], x[0]))[:6]
    print(k, [t for t, _ in items])
