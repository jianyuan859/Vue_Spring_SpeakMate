package com.speakmate.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OfflineTranslator —— 没配 Key 时的"够用级"翻译
 *
 * 做两件事：
 *   1. 整句表：把我们自己会说的开场白、高频回应整句写好中文，命中就是准的
 *   2. 词表兜底：日/英逐词查表、拼成中文，看不懂语法但能看懂意思，输出会标"离线近似"
 *
 * 定位很清楚：真实翻译靠在线模型；这里只保证"不配 Key 也有东西可看"。
 */
public final class OfflineTranslator {

    private OfflineTranslator() {}

    /** 整句表：原句 -> 中文（覆盖七个语种的问候与常见回应） */
    private static final Map<String, String> SENTENCES = new LinkedHashMap<>();

    /** 词表：按长度降序匹配，保证"気づいた"不会被"気"抢先 */
    private static final Map<String, String> JA = new LinkedHashMap<>();
    private static final Map<String, String> EN = new LinkedHashMap<>();

    static {
        // ---------- 整句 ----------
        SENTENCES.put("もしもし、{coach}だよ。やっと一息ついた。今日はどんな感じ？", "喂，我是{coach}。总算歇一口气了，今天感觉怎么样？");
        SENTENCES.put("もしもし、{coach}だよ。元気？今日はどんな一日だった？", "喂，我是{coach}。还好吗？今天过得怎么样？");
        SENTENCES.put("Hey, it's {coach}. Finally taking a break — how's your day going?", "嘿，我是{coach}。终于能歇会儿了——你今天怎么样？");
        SENTENCES.put("Hi, this is {coach}. How are you doing today?", "嗨，我是{coach}。你今天过得怎么样？");
        SENTENCES.put("いい質問だね。私はのんびりしてたよ。", "这个问题问得好。我就在家悠闲待着。");
        SENTENCES.put("そっちは今日どう？", "你那边今天怎么样？");
        SENTENCES.put("Good question — I'm just chilling at home, honestly.", "问得好——说实话我就在家躺着。");
        SENTENCES.put("What about you, how's your day going?", "你呢，今天过得怎么样？");
        SENTENCES.put("この前、先生に言われたことを思い出したよ。", "我想起之前老师跟我说过的话了。");

        // ---------- 日语短句（MockBrain 的反应句，出现频率极高） ----------
        SENTENCES.put("うん、聞いてるよ。", "嗯，我在听。");
        SENTENCES.put("そうなんだ。", "是这样啊。");
        SENTENCES.put("うん、そうなんだ。", "嗯，是这样啊。");
        SENTENCES.put("なるほどね。", "原来如此。");
        SENTENCES.put("いいね。", "不错。");
        SENTENCES.put("いいなあ。", "真好啊。");
        SENTENCES.put("おつかれさま。", "辛苦了。");
        SENTENCES.put("へえ。", "诶。");
        SENTENCES.put("うん。", "嗯。");
        SENTENCES.put("そうなんだ。", "是这样啊。");
        SENTENCES.put("その人とはよく会うの？", "你们常常见面吗？");
        SENTENCES.put("それはいつから続けてるの？", "这个坚持多久了？");
        SENTENCES.put("そっちは最近どう？", "你那边最近怎么样？");
        SENTENCES.put("そのとき何してたの？", "那时候你在做什么？");
        SENTENCES.put("それはよくやるの？", "你经常这样吗？");
        SENTENCES.put("もう少し詳しく教えて？", "能再多说一点吗？");
        SENTENCES.put("今日はどんな一日だった？", "今天过得怎么样？");
        SENTENCES.put("何を食べたの？", "吃了什么？");
        SENTENCES.put("どこにいたの？", "你当时在哪儿？");
        SENTENCES.put("今日は誰といたの？", "今天和谁在一起？");
        SENTENCES.put("今日は何してた？", "今天在做什么？");
        SENTENCES.put("仕事や勉強は忙しい？", "工作学习忙吗？");

        // ---------- 日语词表 ----------
        String[][] ja = {
                {"気づいた", "注意到了"}, {"気づいて", "注意到"}, {"気づく", "注意到"},
                {"ありがとう", "谢谢"}, {"すみません", "不好意思"}, {"ごめん", "抱歉"},
                {"おはよう", "早上好"}, {"こんにちは", "你好"}, {"こんばんは", "晚上好"},
                {"はじめまして", "初次见面"}, {"よろしく", "请多关照"},
                {"今日", "今天"}, {"昨日", "昨天"}, {"明日", "明天"}, {"朝", "早上"}, {"昼", "中午"},
                {"夜", "晚上"}, {"週末", "周末"}, {"今週", "这周"}, {"来週", "下周"}, {"先週", "上周"},
                {"午前", "上午"}, {"午後", "下午"}, {"今", "现在"}, {"最近", "最近"}, {"時", "时候"},
                {"学校", "学校"}, {"会社", "公司"}, {"家", "家"}, {"駅", "车站"}, {"店", "店"},
                {"図書館", "图书馆"}, {"カフェ", "咖啡店"}, {"公園", "公园"}, {"病院", "医院"}, {"空港", "机场"},
                {"友達", "朋友"}, {"家族", "家人"}, {"母", "妈妈"}, {"父", "爸爸"}, {"兄", "哥哥"},
                {"姉", "姐姐"}, {"弟", "弟弟"}, {"妹", "妹妹"}, {"先生", "老师"}, {"同僚", "同事"},
                {"一人", "一个人"}, {"みんな", "大家"},
                {"ご飯", "饭"}, {"ラーメン", "拉面"}, {"寿司", "寿司"}, {"コーヒー", "咖啡"},
                {"お茶", "茶"}, {"ケーキ", "蛋糕"}, {"料理", "菜"}, {"昼ご飯", "午饭"}, {"朝ご飯", "早饭"},
                {"美味しい", "好吃"}, {"おいしい", "好吃"},
                {"楽しい", "开心"}, {"嬉しい", "高兴"}, {"疲れた", "累了"}, {"疲れ", "累"},
                {"大変", "辛苦"}, {"面白い", "有意思"}, {"寂しい", "寂寞"}, {"眠い", "困"},
                {"元気", "有精神"}, {"最高", "最棒"}, {"嫌", "讨厌"}, {"心配", "担心"}, {"緊張", "紧张"},
                {"毎日", "每天"}, {"いつも", "总是"}, {"よく", "经常"}, {"たまに", "偶尔"},
                {"時々", "有时"}, {"頻度", "频率"}, {"回", "次"},
                {"仕事", "工作"}, {"バイト", "兼职"}, {"会議", "会议"}, {"残業", "加班"},
                {"授業", "课"}, {"勉強", "学习"}, {"試験", "考试"}, {"レポート", "报告"},
                {"課題", "作业"}, {"締め切り", "截止日期"},
                {"忙しい", "忙"}, {"暇", "闲"}, {"天気", "天气"}, {"雨", "雨"}, {"雪", "雪"},
                {"好き", "喜欢"}, {"嫌い", "讨厌"}, {"したい", "想做"}, {"した", "做了"},
                {"行った", "去了"}, {"行く", "去"}, {"来た", "来了"}, {"食べた", "吃了"},
                {"飲んだ", "喝了"}, {"見た", "看了"}, {"聞いた", "听了"}, {"思う", "觉得"},
                {"わかる", "明白"}, {"知ってる", "知道"}, {"できる", "能做到"}, {"ない", "没有"},
                {"いいね", "不错"}, {"いいなあ", "真好啊"}, {"なるほど", "原来如此"},
                {"そうなんだ", "是这样啊"}, {"へえ", "诶"}, {"うん", "嗯"}, {"ええ", "嗯"},
                {"本当", "真的"}, {"たぶん", "大概"}, {"ちょっと", "有点"}, {"すごく", "非常"},
                {"とても", "非常"}, {"もう", "已经"}, {"まだ", "还"}, {"また", "又"},
                {"それ", "那个"}, {"これ", "这个"}, {"あれ", "那个"}, {"どこ", "哪里"},
                {"何", "什么"}, {"誰", "谁"}, {"いつ", "什么时候"}, {"どう", "怎么样"},
                {"どうして", "为什么"}, {"どんな", "什么样的"}, {"くらい", "左右"},
                {"おつかれさま", "辛苦了"}, {"おやすみ", "晚安"}, {"またね", "再见"},
                {"何してる", "在做什么"}, {"してる", "在做"}, {"会う", "见面"},
                {"その人", "那个人"}, {"こと", "事情"}, {"もの", "东西"}, {"ほう", "方面"},
                {"じゃあ", "那么"}, {"それで", "然后"}, {"でも", "但是"}, {"だから", "所以"},
                {"について", "关于"}, {"とき", "时候"}, {"ところ", "地方"}, {"感じ", "感觉"},
                {"一日", "一天"}, {"毎週", "每周"}, {"自分", "自己"}, {"一緒", "一起"}
        };
        for (String[] kv : ja) JA.put(kv[0], kv[1]);

        // ---------- 英语词表 ----------
        String[][] en = {
                {"finally", "终于"}, {"break", "休息"}, {"chilling", "放松"}, {"honestly", "说实话"},
                {"today", "今天"}, {"tomorrow", "明天"}, {"yesterday", "昨天"}, {"morning", "早上"},
                {"night", "晚上"}, {"weekend", "周末"}, {"week", "周"}, {"afternoon", "下午"},
                {"evening", "傍晚"}, {"tonight", "今晚"},
                {"school", "学校"}, {"office", "办公室"}, {"home", "家"}, {"station", "车站"},
                {"store", "商店"}, {"cafe", "咖啡馆"}, {"park", "公园"}, {"library", "图书馆"},
                {"gym", "健身房"}, {"city", "城市"}, {"dorm", "宿舍"},
                {"friend", "朋友"}, {"family", "家人"}, {"mom", "妈妈"}, {"dad", "爸爸"},
                {"brother", "哥哥"}, {"sister", "姐姐"}, {"teacher", "老师"}, {"classmate", "同学"},
                {"colleague", "同事"}, {"alone", "一个人"},
                {"food", "食物"}, {"coffee", "咖啡"}, {"tea", "茶"}, {"lunch", "午饭"},
                {"dinner", "晚饭"}, {"breakfast", "早饭"}, {"noodle", "面"}, {"ramen", "拉面"},
                {"cake", "蛋糕"}, {"cook", "做饭"},
                {"happy", "开心"}, {"tired", "累"}, {"excited", "兴奋"}, {"stressed", "压力大"},
                {"relaxed", "放松"}, {"sad", "难过"}, {"angry", "生气"}, {"nervous", "紧张"},
                {"proud", "自豪"}, {"fun", "好玩"}, {"exhausted", "累坏了"},
                {"work", "工作"}, {"job", "工作"}, {"class", "课"}, {"study", "学习"},
                {"exam", "考试"}, {"project", "项目"}, {"deadline", "截止日期"},
                {"meeting", "会议"}, {"homework", "作业"}, {"interview", "面试"},
                {"always", "总是"}, {"often", "经常"}, {"sometimes", "有时"}, {"rarely", "很少"},
                {"usually", "通常"}, {"everyday", "每天"},
                {"really", "真的"}, {"actually", "其实"}, {"maybe", "也许"}, {"pretty", "相当"},
                {"sound", "听起来"}, {"sounds", "听起来"}, {"nice", "不错"}, {"good", "好"},
                {"great", "很棒"}, {"cool", "酷"}, {"interesting", "有意思"}, {"busy", "忙"},
                {"tell", "告诉"}, {"more", "更多"}, {"about", "关于"}, {"that", "那个"},
                {"this", "这个"}, {"what", "什么"}, {"where", "哪里"}, {"when", "什么时候"},
                {"who", "谁"}, {"why", "为什么"}, {"how", "怎么样"}, {"your", "你的"},
                {"with", "和"}, {"often", "经常"}, {"long", "久"}, {"doing", "做"},
                {"made", "做的"}, {"yourself", "自己"}, {"hear", "听到"}, {"listening", "在听"}
        };
        for (String[] kv : en) EN.put(kv[0], kv[1]);
    }

    /** 是否支持这个目标语言（离线只翻成中文） */
    public static boolean supports(String targetCode) {
        return "zh".equalsIgnoreCase(targetCode);
    }

    /**
     * 句式映射：MockBrain 的追问是模板化的，把模板本身翻掉，
     * 再把中间的关键词用词表翻一遍，比逐词硬拼通顺得多。
     * {kw} 是占位符。
     */
    private static final String[][] PATTERNS = {
            {"^「(.+?)」って、いいね。?$", "「{kw}」啊，不错。"},
            {"^「(.+?)」か、わかるよ。?$", "「{kw}」啊，我懂。"},
            {"^「(.+?)」と一緒だったんだ。?$", "和「{kw}」一起啊。"},
            {"^「(.+?)」ね。?$", "「{kw}」啊。"},
            {"^「(.+?)」いいなあ。?$", "「{kw}」真好啊。"},
            {"^「(.+?)」か、おつかれさま。?$", "「{kw}」啊，辛苦了。"},
            {"^「(.+?)」のことか。?$", "是「{kw}」的事啊。"},
            {"^「(.+?)」なんだ。?$", "原来是「{kw}」啊。"},
            {"^「(.+?)」について、もう少し聞かせて？?$", "关于「{kw}」，再多说两句？"},
            {"^どんなときに(.+?)って感じたの？$", "什么时候会觉得{kw}？"},
            {"^(.+?)ってどんなところ？$", "{kw}是个什么样的地方？"},
            {"^(.+?)は自分で作ったの？$", "{kw}是自己做的吗？"},
            {"^(.+?)、huh\\.?$", "{kw}，是吗。"}
    };

    /**
     * 翻译一段文字到中文。
     * 一句话里常常是"反应句 + 追问句"拼起来的，先按句号切开，逐句翻更容易命中模板。
     * @return 译文；有半句翻不出就返回 null（前端会显示"离线模式暂不可译"）
     */
    public static String toChinese(String text, String sourceCode, String coachName) {
        if (text == null) return null;
        String src = text.trim();
        if (src.isEmpty()) return "";

        List<String> parts = splitSentences(src);
        if (parts.size() <= 1) return translateOne(src, sourceCode, coachName);
        String whole = matchSentence(src, coachName);
        if (whole != null) return whole;

        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            String one = translateOne(p, sourceCode, coachName);
            if (one == null) return null;
            sb.append(one);
        }
        return sb.toString();
    }

    /** 在整句表里查一次，命中返回译文，否则 null */
    private static String matchSentence(String src, String coachName) {
        String probe = src.replaceAll("[\\s。！？!?、,]+$", "");
        for (Map.Entry<String, String> e : SENTENCES.entrySet()) {
            String key = e.getKey().replace("{coach}", coachName == null ? "我" : coachName);
            String keyProbe = key.replaceAll("[\\s。！？!?、,]+$", "");
            if (probe.equals(keyProbe)) {
                return e.getValue().replace("{coach}", coachName == null ? "我" : coachName);
            }
        }
        return null;
    }

    /** 按中英日句末标点切句，标点跟着前一句走 */
    private static List<String> splitSentences(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        for (char c : s.toCharArray()) {
            buf.append(c);
            if ("。！？!?".indexOf(c) >= 0) {
                String t = buf.toString().trim();
                if (!t.isEmpty()) out.add(t);
                buf.setLength(0);
            }
        }
        String rest = buf.toString().trim();
        if (!rest.isEmpty()) out.add(rest);
        return out;
    }

    /** 单句翻译：整句表 -> 句式表 -> 词表 */
    private static String translateOne(String src, String sourceCode, String coachName) {
        String sentence = matchSentence(src, coachName);
        if (sentence != null) return sentence;

        boolean japanese = "ja".equalsIgnoreCase(sourceCode);
        for (String[] p : PATTERNS) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(p[0]).matcher(src);
            if (m.find() && m.groupCount() >= 1) {
                String kw = m.group(1);
                String kwZh = japanese ? scanJp(kw, new int[]{0, 0}) : scanLatin(kw, new int[]{0, 0});
                return p[1].replace("{kw}", kwZh == null || kwZh.isBlank() ? kw : kwZh);
            }
        }
        int[] stat = new int[]{0, 0};
        String out = japanese ? scanJp(src, stat) : scanLatin(src, stat);
        if (out == null || out.isBlank()) return null;
        if (stat[1] > 0 && stat[0] * 1.0 / stat[1] > 0.55) return null;
        return out;
    }

    /** 日文：最长匹配扫描，命中就换成中文，没命中的原样留着 */
    private static String scanJp(String s, int[] stat) {
        List<String> words = new ArrayList<>(JA.keySet());
        words.sort((a, b) -> b.length() - a.length());
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (isJpPunct(c)) { i++; continue; }
            boolean hit = false;
            for (String w : words) {
                if (s.startsWith(w, i)) {
                    out.append(JA.get(w));
                    stat[1] += w.length();
                    i += w.length();
                    hit = true;
                    break;
                }
            }
            if (!hit) {
                if (!isJpParticle(c)) {
                    out.append(c);
                    stat[0]++;
                    stat[1]++;
                }
                i++;
            }
        }
        return out.toString().trim();
    }

    /** 英文：按单词查表，介词冠词丢掉 */
    private static String scanLatin(String s, int[] stat) {
        String[] toks = s.split("[^A-Za-z']+");
        StringBuilder out = new StringBuilder();
        for (String t : toks) {
            if (t.isEmpty()) continue;
            String key = t.toLowerCase();
            if (EN.containsKey(key)) {
                out.append(EN.get(key));
                stat[1]++;
            } else if (!STOP.contains(key)) {
                out.append(key);
                stat[0]++;
                stat[1]++;
            }
        }
        return out.toString().trim();
    }

    private static final List<String> STOP = List.of(
            "the", "a", "an", "is", "am", "are", "was", "were", "be", "been", "to", "of", "in", "on",
            "at", "for", "and", "or", "but", "it", "its", "i", "you", "we", "they", "he", "she",
            "my", "me", "so", "do", "does", "did", "have", "has", "had", "just", "not", "as", "from");

    private static boolean isJpPunct(char c) {
        return "、。！？!?「」『』（）()…ー〜・,.".indexOf(c) >= 0;
    }

    private static boolean isJpParticle(char c) {
        return "はがをにでとものもへやからまでですますたるだねよかって".indexOf(c) >= 0;
    }
}
