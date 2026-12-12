package com.speakmate.service;

import com.speakmate.domain.Language;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MockBrain —— 离线"陪练大脑"（没配 API Key 时顶住对话）
 *
 * 为什么要有它：纯随机模板会出现"你说 A、她问 B"的牛头不对马嘴。
 * 这里不假装懂语义，只做三件能显著提升"她在听"的事：
 *   1. 从你这句里挑一个实词当"锚点"（日本人/时间/地点/感受/频率…）
 *   2. 给锚点归类，决定用哪种追问，而不是随机抽一句
 *   3. 追问里把你说过的词原样还回来（"「気づいた」って、何に気づいたの？"）
 *
 * 真正的语义理解仍然要靠在线大模型，这里只是把"看起来没在听"降到最低。
 */
public final class MockBrain {

    private MockBrain() {}

    /** 话题分类：决定追问的句式 */
    public enum Topic { TIME, PLACE, PERSON, FOOD, FEELING, FREQUENCY, WORK, GENERAL }

    /** 对一句话的读法：抓到的话题、锚点词、是不是问句、长度指标 */
    public record Read(Topic topic, String keyword, boolean question, int chars, int words) {}

    private static final Pattern EN_WORD = Pattern.compile("[A-Za-z][A-Za-z'-]{2,}");
    private static final Pattern CJK_RUN = Pattern.compile("[\\u4e00-\\u9fff\\u3040-\\u309f\\u30a0-\\u30ff]{2,}");

    /* ============================ 词表 ============================ */

    private static final Map<Topic, List<String>> JA_WORDS = new LinkedHashMap<>();
    private static final Map<Topic, List<String>> EN_WORDS = new LinkedHashMap<>();
    private static final Map<Topic, List<String>> ZH_WORDS = new LinkedHashMap<>();

    static {
        JA_WORDS.put(Topic.TIME, List.of("今日", "昨日", "明日", "朝", "昼", "夜", "週末", "今週", "来週", "先週", "午前", "午後"));
        JA_WORDS.put(Topic.PLACE, List.of("学校", "会社", "家", "駅", "店", "図書館", "カフェ", "公園", "病院", "空港", "東京"));
        JA_WORDS.put(Topic.PERSON, List.of("友達", "家族", "母", "父", "兄", "姉", "弟", "妹", "彼女", "先生", "同僚", "一人"));
        JA_WORDS.put(Topic.FOOD, List.of("ご飯", "ラーメン", "寿司", "コーヒー", "お茶", "ケーキ", "料理", "昼ご飯", "朝ご飯", "美味しい"));
        JA_WORDS.put(Topic.FEELING, List.of("楽しい", "嬉しい", "疲れ", "大変", "面白い", "寂しい", "眠い", "元気", "最高", "嫌", "心配", "緊張"));
        JA_WORDS.put(Topic.FREQUENCY, List.of("毎日", "いつも", "よく", "たまに", "時々", "頻度", "回"));
        JA_WORDS.put(Topic.WORK, List.of("仕事", "バイト", "会議", "残業", "授業", "勉強", "試験", "レポート", "課題", "締め切り"));

        EN_WORDS.put(Topic.TIME, List.of("today", "tomorrow", "yesterday", "morning", "night", "weekend", "week", "afternoon", "evening", "tonight"));
        EN_WORDS.put(Topic.PLACE, List.of("school", "office", "home", "station", "store", "cafe", "park", "library", "gym", "city", "dorm", "airport", "train", "bus", "taxi", "hotel"));
        EN_WORDS.put(Topic.PERSON, List.of("friend", "family", "mom", "dad", "brother", "sister", "teacher", "classmate", "colleague", "alone"));
        EN_WORDS.put(Topic.FOOD, List.of("food", "coffee", "tea", "lunch", "dinner", "breakfast", "noodle", "ramen", "cake", "cook"));
        EN_WORDS.put(Topic.FEELING, List.of("happy", "tired", "excited", "stressed", "relaxed", "sad", "angry", "nervous", "proud", "fun", "exhausted"));
        EN_WORDS.put(Topic.FREQUENCY, List.of("everyday", "always", "often", "sometimes", "rarely", "weekly", "daily", "usually"));
        EN_WORDS.put(Topic.WORK, List.of("work", "job", "class", "study", "exam", "project", "deadline", "meeting", "homework", "interview"));

        ZH_WORDS.put(Topic.TIME, List.of("今天", "昨天", "明天", "早上", "中午", "晚上", "周末", "这周", "下周", "上周", "下午"));
        ZH_WORDS.put(Topic.PLACE, List.of("学校", "公司", "家里", "车站", "店", "图书馆", "咖啡", "公园", "医院", "机场"));
        ZH_WORDS.put(Topic.PERSON, List.of("朋友", "家人", "妈妈", "爸爸", "哥哥", "姐姐", "弟弟", "妹妹", "老师", "同事", "一个人"));
        ZH_WORDS.put(Topic.FOOD, List.of("饭", "拉面", "寿司", "咖啡", "茶", "蛋糕", "做饭", "午饭", "早饭", "好吃"));
        ZH_WORDS.put(Topic.FEELING, List.of("开心", "高兴", "累", "难受", "有意思", "无聊", "困", "紧张", "担心", "爽"));
        ZH_WORDS.put(Topic.FREQUENCY, List.of("每天", "总是", "经常", "偶尔", "有时", "频率", "次"));
        ZH_WORDS.put(Topic.WORK, List.of("工作", "兼职", "开会", "加班", "上课", "学习", "考试", "论文", "作业", "面试"));
    }

    /* ============================ 读一句 ============================ */

    /** 把用户这句话读成（话题 + 锚点词 + 是否问句 + 长度） */
    public static Read read(Language lang, String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return new Read(Topic.GENERAL, "", false, 0, 0);

        List<String> tokens = tokenize(text);
        boolean question = text.contains("?") || text.contains("？") || text.endsWith("か")
                || text.contains("の？") || text.contains("吗") || text.contains("呢")
                || startsWithWh(text);

        Map<Topic, List<String>> dict = switch (lang) {
            case JA -> JA_WORDS;
            case EN -> EN_WORDS;
            case ZH -> ZH_WORDS;
            default -> EN_WORDS;
        };
        Topic[] order = {Topic.FEELING, Topic.PERSON, Topic.PLACE, Topic.FOOD, Topic.WORK, Topic.TIME, Topic.FREQUENCY};
        for (Topic t : order) {
            for (String w : dict.getOrDefault(t, List.of())) {
                if (containsWord(lang, text, w)) {
                    return new Read(t, w, question, text.length(), tokens.size());
                }
            }
        }
        String anchor = longestRun(lang, text);
        return new Read(Topic.GENERAL, anchor, question, text.length(), tokens.size());
    }

    private static boolean startsWithWh(String t) {
        String s = t.toLowerCase();
        return s.startsWith("what") || s.startsWith("how") || s.startsWith("why") || s.startsWith("where")
                || s.startsWith("who") || s.startsWith("when") || s.startsWith("do you") || s.startsWith("are you");
    }

    /** 中日文按"汉字/假名连续段"切；拉丁文按单词切 */
    private static List<String> tokenize(String text) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        Matcher cjk = CJK_RUN.matcher(text);
        while (cjk.find()) out.add(cjk.group());
        Matcher en = EN_WORD.matcher(text);
        while (en.find()) out.add(en.group());
        if (out.isEmpty()) out.add(text);
        return out;
    }

    private static boolean containsWord(Language lang, String text, String w) {
        if (lang == Language.EN || lang == Language.FR || lang == Language.DE || lang == Language.ES) {
            return Pattern.compile("\\b" + Pattern.quote(w) + "\\b", Pattern.CASE_INSENSITIVE).matcher(text).find();
        }
        return text.contains(w);
    }

    /** 最长的一段实词（≤8 字），用来做引用式追问 */
    private static String longestRun(Language lang, String text) {
        List<String> toks = tokenize(text);
        String best = "";
        for (String t : toks) {
            if (t.length() > best.length()) best = t;
        }
        if (best.length() > 8) best = best.substring(0, 8);
        return best;
    }

    /* ============================ 说一句 ============================ */

    /**
     * 生成回应：先对你说的话做反应，再顺着追问一句。
     * turns 只有前两轮才加反应句，之后更像熟人，直接追问。
     */
    public static String reply(Language lang, Read r, int turns) {
        String react = react(lang, r);
        String ask = ask(lang, r);
        if (turns < 2 || r.keyword().isEmpty()) return react + " " + ask;
        return (turns % 3 == 0) ? react + " " + ask : ask;
    }

    private static String react(Language lang, Read r) {
        String kw = r.keyword();
        boolean has = !kw.isEmpty();
        switch (lang) {
            case JA -> {
                if (r.question()) return "いい質問だね。私はのんびりしてたよ。";
                return switch (r.topic()) {
                    case FEELING -> has ? "「" + kw + "」か、わかるよ。" : "うん、そうなんだ。";
                    case PERSON -> has ? "「" + kw + "」と一緒だったんだ。" : "そうなんだ。";
                    case PLACE -> has ? "「" + kw + "」ね。" : "なるほどね。";
                    case FOOD -> has ? "「" + kw + "」いいなあ。" : "いいね。";
                    case WORK -> has ? "「" + kw + "」か、おつかれさま。" : "おつかれさま。";
                    case TIME -> has ? "「" + kw + "」のことか。" : "そうなんだ。";
                    case FREQUENCY -> has ? "「" + kw + "」なんだ。" : "へえ。";
                    default -> has ? "「" + kw + "」って、いいね。" : "うん、聞いてるよ。";
                };
            }
            case EN -> {
                if (r.question()) return "Ha, good question — I'd probably just take the train.";
                return switch (r.topic()) {
                    case FEELING -> has ? kw + "? I get that." : "Yeah, I hear you.";
                    case PERSON -> has ? "With " + kw + "?" : "Oh, nice.";
                    case PLACE -> has ? kw + ", right?" : "Mm-hm.";
                    case FOOD -> has ? kw + " sounds good." : "Nice.";
                    case WORK -> has ? kw + ", that's a lot." : "Sounds busy.";
                    case TIME -> has ? "Oh, " + kw + "." : "Okay.";
                    case FREQUENCY -> has ? kw + ", huh." : "Really?";
                    default -> has ? "Ah, " + kw + "." : "Mm, I'm listening.";
                };
            }
            case ZH -> {
                if (r.question()) return "这问题问得好，我其实就在家待着呢。";
                return switch (r.topic()) {
                    case FEELING -> has ? kw + "啊，我懂。" : "嗯，我懂你的意思。";
                    case PERSON -> has ? "和" + kw + "一起啊。" : "哦，这样。";
                    case PLACE -> has ? kw + "啊。" : "嗯嗯。";
                    case FOOD -> has ? kw + "听着不错。" : "不错啊。";
                    case WORK -> has ? kw + "啊，辛苦。" : "辛苦辛苦。";
                    case TIME -> has ? kw + "啊。" : "嗯。";
                    case FREQUENCY -> has ? kw + "啊。" : "哦？";
                    default -> has ? "「" + kw + "」啊，有点意思。" : "嗯，我在听。";
                };
            }
            default -> {
                String[] pool = {"Ah,", "Oh,", "Mm,"};
                return pool[Math.abs(kw.hashCode()) % pool.length];
            }
        }
    }

    private static String ask(Language lang, Read r) {
        String kw = r.keyword();
        boolean has = !kw.isEmpty();
        switch (lang) {
            case JA -> {
                if (r.question()) return "そっちは今日どう？";
                return switch (r.topic()) {
                    case FEELING -> has ? "どんなときに" + kw + "って感じたの？" : "今日はどんな一日だった？";
                    case PERSON -> has ? "その人とはよく会うの？" : "今日は誰といたの？";
                    case PLACE -> has ? kw + "ってどんなところ？" : "どこにいたの？";
                    case FOOD -> has ? kw + "は自分で作ったの？" : "何を食べたの？";
                    case WORK -> has ? "そっちは最近どう？" : "仕事や勉強は忙しい？";
                    case TIME -> has ? "そのとき何してたの？" : "今日は何してた？";
                    case FREQUENCY -> has ? "それはいつから続けてるの？" : "それはよくやるの？";
                    default -> has ? "「" + kw + "」について、もう少し聞かせて？" : "もう少し詳しく教えて？";
                };
            }
            case EN -> {
                if (r.question()) return "What about you, how would you do it?";
                return switch (r.topic()) {
                    case FEELING -> has ? "What made you feel " + kw + "?" : "How was your day overall?";
                    case PERSON -> has ? "Do you see them often?" : "Who were you with?";
                    case PLACE -> has ? "What's that place like?" : "Where were you?";
                    case FOOD -> has ? "Did you make the " + kw + " yourself?" : "What did you eat?";
                    case WORK -> has ? "How's it going there lately?" : "Work or study keeping you busy?";
                    case TIME -> has ? "What were you doing then?" : "What have you been up to today?";
                    case FREQUENCY -> has ? "How long have you been doing that?" : "Do you do that often?";
                    default -> has ? "Tell me more about " + kw + "." : "Tell me a bit more?";
                };
            }
            case ZH -> {
                if (r.question()) return "那你呢，今天过得怎么样？";
                return switch (r.topic()) {
                    case FEELING -> has ? "什么时候会觉得" + kw + "？" : "今天整体感觉怎么样？";
                    case PERSON -> has ? "你们常常见面吗？" : "今天和谁在一起？";
                    case PLACE -> has ? kw + "是个什么样的地方？" : "你当时在哪儿？";
                    case FOOD -> has ? kw + "是自己做的吗？" : "吃了点什么？";
                    case WORK -> has ? "最近那边忙不忙？" : "工作学习忙吗？";
                    case TIME -> has ? "那时候你在干嘛？" : "今天都做了些什么？";
                    case FREQUENCY -> has ? "这个习惯坚持多久了？" : "你经常这样吗？";
                    default -> has ? "关于「" + kw + "」，再多说两句？" : "能再多说一点吗？";
                };
            }
            case KO -> {
                return r.question() ? "너는 오늘 어땠어?" : (has ? "그거 좀 더 말해 줄래?" : "오늘 뭐 했어?");
            }
            case FR -> {
                return r.question() ? "Et toi, ta journée ?" : (has ? "Raconte-moi un peu plus ?" : "Tu as fait quoi aujourd'hui ?");
            }
            case DE -> {
                return r.question() ? "Und du, wie war dein Tag?" : (has ? "Erzähl mir mehr davon?" : "Was hast du heute gemacht?");
            }
            default -> {
                return r.question() ? "¿Y tú, qué tal tu día?" : (has ? "Cuéntame un poco más." : "¿Qué has hecho hoy?");
            }
        }
    }

    /* ============================ 打分 ============================ */

    /** 语法 / 流利 / 词汇三维度：按长度与用词丰富度估，够 demo 用 */
    public static int[] scores(Read r) {
        int c = r.chars();
        int w = r.words();
        int grammar = c < 6 ? 6 : (w >= 10 ? 8 : 7);
        int fluency = c < 6 ? 6 : Math.min(9, 6 + w / 3);
        int vocab = c < 6 ? 6 : Math.min(9, 6 + w / 4);
        return new int[]{grammar, fluency, vocab};
    }

    public static String comment(Read r) {
        if (r.chars() < 6) return "这句有点短，再补一个细节（什么时候、和谁、感觉如何），对话会更自然。";
        if (r.question()) return "主动反问很好，这样对话能一直续下去。";
        if (r.words() >= 10) return "句子够长，信息量也够，继续保持。";
        return "表达清楚，可以再加一句原因或感受。";
    }
}
