package com.speakmate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakmate.domain.ChatMessage;
import com.speakmate.domain.ChatSession;
import com.speakmate.domain.Language;
import com.speakmate.domain.ScoreRecord;
import com.speakmate.dto.ChatReply;
import com.speakmate.dto.CreateSessionRequest;
import com.speakmate.repo.ChatMessageRepo;
import com.speakmate.repo.ChatSessionRepo;
import com.speakmate.repo.ScoreRecordRepo;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 业务核心：会话、对话、评分总结。
 * 一次 send()：校验会话 → 限流 → 用户消息落库 → 拉历史 → 调模型 → 解析 JSON → 回复与评分落库。
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ChatSessionRepo sessionRepo;
    private final ChatMessageRepo messageRepo;
    private final ScoreRecordRepo scoreRepo;
    private final LlmClient llm;
    private final RedisService redis;

    public ChatService(ChatSessionRepo sessionRepo, ChatMessageRepo messageRepo,
                       ScoreRecordRepo scoreRepo, LlmClient llm, RedisService redis) {
        this.sessionRepo = sessionRepo;
        this.messageRepo = messageRepo;
        this.scoreRepo = scoreRepo;
        this.llm = llm;
        this.redis = redis;
    }

    /* ============================ 提示词 ============================ */

    /**
     * 系统提示词 = 「外国朋友」人设 + 场景 + 输出格式。
     * 关键点：要求短句、口语、有反应、会反问、不逐句纠错，这样才像真人聊天而不是人机问答。
     */
    private String systemPrompt(ChatSession s) {
        Language lang = Language.of(s.getLang());
        String sceneHint = switch (s.getScene() == null ? "daily" : s.getScene()) {
            case "interview" -> "场景：你在一家科技公司做面试官，语气轻松像聊天，一次只问一个问题，听完会回应一下再问下一个。";
            case "travel" -> "场景：你是当地的年轻人，正在带朋友逛自己的城市，会推荐小店、路线，也会问对方想去哪。";
            case "food" -> "场景：你们在约饭，聊口味、餐厅、做饭，互相推荐。";
            default -> "场景：你们是刚认识的同龄朋友，随便闲聊今天发生的事。";
        };
        return "你叫 " + lang.getCoachName() + "，母语是" + lang.getCnName()
                + "（" + lang.getNativeName() + "），20 多岁，性格开朗、有点幽默。"
                + "现在你在跟一个正在学" + lang.getCnName() + "的朋友语音聊天。\n"
                + sceneHint + "\n\n"
                + "聊天的规矩：\n"
                + "1. 只用" + lang.getNativeName() + "说话，像真人发语音那样短：1~2 句、不超过 30 个词，不要书面腔。\n"
                + "2. 先对对方说的内容做出真实反应（惊讶/共情/笑/补一句自己的事），再问 1 个简单的问题把话递回去。\n"
                + "3. 不要复述对方的原句，不要每句都纠错，不要像老师一样讲课；对方说得磕巴也先接着聊。\n"
                + "4. 只有对方句子明显不通顺时，才在回复里自然地用一遍正确说法，不解释语法。\n"
                + "5. 记住前面聊过的内容，可以主动接着提（比如他刚说过在准备考试）。\n\n"
                + "输出必须是一个 JSON 对象，不要 markdown，字段：\n"
                + "reply（上面的口语回复，纯目标语言）、comment（一句中文小建议，20 字内）、"
                + "grammar / fluency / vocabulary（0-10 的整数，按这句话的水平给）。\n"
                + "示例：{\"reply\":\"Oh nice, a library person! What did you borrow?\","
                + "\"comment\":\"时态用得对，可以再加个时间状语。\",\"grammar\":8,\"fluency\":7,\"vocabulary\":7}";
    }

    /** 开场白：像朋友打来电话，而不是客服问候 */
    private String greeting(String langCode, String scene) {
        Language lang = Language.of(langCode);
        String sc = scene == null ? "daily" : scene;
        return switch (lang) {
            case EN -> switch (sc) {
                case "interview" -> "Hey, come on in! I'm Emma. So, tell me a bit about yourself — no pressure, just talk.";
                case "travel" -> "Hey! You made it. I was thinking we could grab coffee first, then walk around. Sound good?";
                case "food" -> "Hey! I'm starving. What are you in the mood for — something spicy or something cozy?";
                default -> "Hey, it's Emma! Finally a break. How's your day going?";
            };
            case JA -> switch (sc) {
                case "interview" -> "こんにちは、アキです。リラックスして大丈夫。まずは自己紹介から聞かせて。";
                case "travel" -> "来たね！まずコーヒーでも飲んでから、街をぶらぶらしない？";
                case "food" -> "お腹すいた！辛いのと和食、どっちがいい？";
                default -> "もしもし、アキだよ。やっと一息ついた。今日はどんな感じ？";
            };
            case KO -> switch (sc) {
                case "interview" -> "안녕하세요, 민지예요. 편하게 하세요. 먼저 자기소개부터 들려줄래요?";
                case "travel" -> "왔네! 커피 한 잔 하고 천천히 둘러볼까?";
                case "food" -> "배고파! 매운 거랑 따뜻한 국물, 뭐가 땡겨?";
                default -> "여보세요, 민지야. 드디어 좀 쉬네. 오늘 어땠어?";
            };
            case FR -> switch (sc) {
                case "interview" -> "Salut, entre ! Moi c'est Camille. Raconte-moi un peu qui tu es, sans stress.";
                case "travel" -> "Hey, tu es là ! On prend un café puis on se balade ?";
                case "food" -> "J'ai trop faim ! Tu préfères un truc épicé ou un plat bien réconfortant ?";
                default -> "Allô, c'est Camille ! Enfin une pause. Ta journée se passe comment ?";
            };
            case DE -> switch (sc) {
                case "interview" -> "Hi, komm rein! Ich bin Lukas. Erzähl mir kurz von dir, ganz entspannt.";
                case "travel" -> "Hey, du bist da! Erst einen Kaffee, dann laufen wir ein bisschen?";
                case "food" -> "Ich habe Riesenhunger! Scharf oder lieber etwas Herzhaftes?";
                default -> "Hallo, hier ist Lukas! Endlich Pause. Wie läuft dein Tag?";
            };
            case ES -> switch (sc) {
                case "interview" -> "¡Hola, pasa! Soy Lucía. Cuéntame un poco de ti, sin presión.";
                case "travel" -> "¡Has llegado! ¿Tomamos un café y luego paseamos?";
                case "food" -> "¡Tengo hambre! ¿Algo picante o algo calentito?";
                default -> "¡Hola, soy Lucía! Por fin un descanso. ¿Qué tal tu día?";
            };
            case ZH -> switch (sc) {
                case "interview" -> "你好，进来坐，我是小雨。别紧张，先随便介绍一下你自己就行。";
                case "travel" -> "你来啦！先喝杯咖啡，然后带你四处逛逛怎么样？";
                case "food" -> "我饿死了！你想吃辣的还是吃点热乎的？";
                default -> "喂，我是小雨。终于能歇会儿了，你今天过得怎么样？";
            };
        };
    }

    /* ============================ 会话 ============================ */

    @Transactional
    public ChatSession start(CreateSessionRequest req) {
        String lang = Language.of(req.lang()).getCode();
        ChatSession s = new ChatSession(req.userName().trim(), lang,
                req.scene() == null ? "daily" : req.scene());
        sessionRepo.save(s);
        String g = greeting(lang, s.getScene());
        messageRepo.save(new ChatMessage(s.getId(), "assistant", g));
        redis.cacheMessage(s.getId(), "assistant", g);
        return s;
    }

    /** 会话列表：给「我的」页用 */
    public List<Map<String, Object>> sessions(String userName) {
        List<ChatSession> list = (userName == null || userName.isBlank())
                ? sessionRepo.findAll()
                : sessionRepo.findByUserNameOrderByStartedAtDesc(userName);

        List<Map<String, Object>> out = new ArrayList<>();
        for (ChatSession s : list) {
            out.add(sessionRow(s));
        }
        return out;
    }

    private Map<String, Object> sessionRow(ChatSession s) {
        Language lang = Language.of(s.getLang());
        List<ChatMessage> msgs = messageRepo.findBySessionIdOrderByIdAsc(s.getId());
        List<ScoreRecord> scores = scoreRepo.findBySessionIdOrderByIdAsc(s.getId());

        int avg = avgTotal(scores);
        String last = msgs.isEmpty() ? "" : msgs.get(msgs.size() - 1).getContent();

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", s.getId());
        row.put("lang", lang.getCode());
        row.put("langName", lang.getCnName());
        row.put("coachName", lang.getCoachName());
        row.put("scene", s.getScene());
        row.put("startedAt", s.getStartedAt().toString());
        row.put("updatedAt", (msgs.isEmpty() ? s.getStartedAt() : msgs.get(msgs.size() - 1).getCreatedAt()).toString());
        row.put("messageCount", msgs.size());
        row.put("rounds", scores.size());
        row.put("avgScore", avg);
        row.put("minutes", minutesOf(msgs));
        row.put("lastMessage", last);
        return row;
    }

    private int avgTotal(List<ScoreRecord> scores) {
        return scores.isEmpty() ? 0
                : (int) Math.round(scores.stream().mapToInt(ScoreRecord::total).average().orElse(0));
    }

    private long minutesOf(List<ChatMessage> msgs) {
        if (msgs.size() < 2) return 0;
        LocalDateTime a = msgs.get(0).getCreatedAt();
        LocalDateTime b = msgs.get(msgs.size() - 1).getCreatedAt();
        if (a == null || b == null) return 0;
        return Math.max(1, Duration.between(a, b).toMinutes());
    }

    public Map<String, Object> sessionMeta(Long id) {
        ChatSession s = sessionRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("会话不存在：" + id));
        Language lang = Language.of(s.getLang());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("userName", s.getUserName());
        m.put("lang", lang.getCode());
        m.put("langName", lang.getCnName());
        m.put("nativeName", lang.getNativeName());
        m.put("coachName", lang.getCoachName());
        m.put("ttsLang", lang.getTtsLang());
        m.put("scene", s.getScene());
        m.put("startedAt", s.getStartedAt().toString());
        m.put("messageCount", messageRepo.findBySessionIdOrderByIdAsc(id).size());
        return m;
    }

    /** 会话详情：我的 → 某一段对话，一次拿全（元信息 + 双方字幕 + 逐轮评分 + 总结） */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("meta", sessionMeta(id));
        out.put("messages", history(id));
        out.put("scores", scores(id));
        out.put("summary", summary(id));
        return out;
    }

    /**
     * 一段对话的评分总结：各维度均分、最好/最差一轮、时长、短板建议。
     * 前端「我的」详情页顶部那张卡片就是它。
     */
    public Map<String, Object> summary(Long id) {
        List<ChatMessage> msgs = messageRepo.findBySessionIdOrderByIdAsc(id);
        List<ScoreRecord> scores = scoreRepo.findBySessionIdOrderByIdAsc(id);

        int rounds = scores.size();
        double g = scores.stream().mapToInt(r -> r.getGrammar()).average().orElse(0);
        double f = scores.stream().mapToInt(r -> r.getFluency()).average().orElse(0);
        double v = scores.stream().mapToInt(r -> r.getVocabulary()).average().orElse(0);
        int total = avgTotal(scores);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rounds", rounds);
        m.put("turns", msgs.size());
        m.put("minutes", minutesOf(msgs));
        m.put("avgTotal", total);
        m.put("avgGrammar", Math.round(g * 10) / 10.0);
        m.put("avgFluency", Math.round(f * 10) / 10.0);
        m.put("avgVocabulary", Math.round(v * 10) / 10.0);
        m.put("best", scores.stream().mapToInt(ScoreRecord::total).max().orElse(0));
        m.put("worst", scores.isEmpty() ? 0 : scores.stream().mapToInt(ScoreRecord::total).min().orElse(0));

        String weak = "综合";
        double min = Math.min(g, Math.min(f, v));
        if (rounds > 0) {
            if (min == g) weak = "语法";
            else if (min == f) weak = "流利度";
            else weak = "词汇";
        }
        m.put("weakest", weak);
        m.put("advice", advice(weak, rounds, total));
        m.put("level", level(total));
        return m;
    }

    private String level(int total) {
        if (total == 0) return "还没开始";
        if (total >= 8) return "很自然";
        if (total >= 7) return "顺畅";
        if (total >= 6) return "能沟通";
        return "刚起步";
    }

    private String advice(String weak, int rounds, int total) {
        if (rounds == 0) return "这一段还没聊够，先开口说三句再看评分。";
        if ("语法".equals(weak)) return "语法偏弱：多用「主+谓+宾+时间」的完整句，别只丢关键词。";
        if ("流利度".equals(weak)) return "流利度偏弱：先想好一句再开口，少用「嗯…那个…」填空。";
        if ("词汇".equals(weak)) return "词汇偏弱：同一件事试着换 2 个同义说法，别一直用 good / nice。";
        return total >= 8 ? "表现很自然，可以挑战更长的句子和更快的语速。"
                : "整体还行，多聊几轮，句子里加「因为 / 但是」会更像真人。";
    }

    /** 个人主页汇总：我的页面顶部资料卡 */
    public Map<String, Object> profile(String userName) {
        List<ChatSession> list = (userName == null || userName.isBlank())
                ? sessionRepo.findAll()
                : sessionRepo.findByUserNameOrderByStartedAtDesc(userName);

        int sessions = list.size();
        int rounds = 0, messages = 0, minutes = 0;
        List<Integer> totals = new ArrayList<>();
        Map<String, Integer> byLang = new LinkedHashMap<>();
        Map<String, Integer> byScene = new LinkedHashMap<>();

        for (ChatSession s : list) {
            List<ChatMessage> msgs = messageRepo.findBySessionIdOrderByIdAsc(s.getId());
            List<ScoreRecord> scores = scoreRepo.findBySessionIdOrderByIdAsc(s.getId());
            rounds += scores.size();
            messages += msgs.size();
            minutes += minutesOf(msgs);
            scores.forEach(r -> totals.add(r.total()));
            Language l = Language.of(s.getLang());
            byLang.merge(l.getCnName(), 1, Integer::sum);
            byScene.merge(s.getScene() == null ? "daily" : s.getScene(), 1, Integer::sum);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userName", userName);
        m.put("sessions", sessions);
        m.put("rounds", rounds);
        m.put("messages", messages);
        m.put("minutes", minutes);
        m.put("avgScore", totals.isEmpty() ? 0
                : (int) Math.round(totals.stream().mapToInt(Integer::intValue).average().orElse(0)));
        m.put("bestScore", totals.stream().mapToInt(Integer::intValue).max().orElse(0));
        m.put("byLang", byLang);
        m.put("byScene", byScene);
        return m;
    }

    @Transactional
    public void delete(Long id) {
        messageRepo.deleteBySessionId(id);
        scoreRepo.deleteBySessionId(id);
        sessionRepo.deleteById(id);
        log.info("会话 {} 已删除", id);
    }

    public List<Map<String, Object>> languages() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Language l : Language.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", l.getCode());
            m.put("cnName", l.getCnName());
            m.put("nativeName", l.getNativeName());
            m.put("coachName", l.getCoachName());
            m.put("ttsLang", l.getTtsLang());
            m.put("asrLang", l.getAsrLang());
            out.add(m);
        }
        return out;
    }

    /* ============================ 对话 ============================ */
    @Transactional
    public ChatReply send(Long sessionId, String content) {
        ChatSession session = sessionRepo.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("会话不存在：" + sessionId));

        if (!redis.tryAcquire(session.getUserName(), 60)) {
            throw new IllegalStateException("说话太快啦，每分钟最多 60 次，休息一下再继续。");
        }

        messageRepo.save(new ChatMessage(sessionId, "user", content));
        redis.cacheMessage(sessionId, "user", content);

        List<Map<String, String>> history = redis.recentMessages(sessionId);
        if (history.isEmpty()) {
            List<ChatMessage> last = messageRepo.findTop10BySessionIdOrderByIdDesc(sessionId);
            Collections.reverse(last);
            for (ChatMessage m : last) {
                history.add(Map.of("role", m.getRole(), "content", m.getContent()));
            }
        }
        if (!history.isEmpty()) history.remove(history.size() - 1);

        String raw = llm.chat(systemPrompt(session), history, content, session.getLang());
        ChatReply reply = parse(raw, content);

        messageRepo.save(new ChatMessage(sessionId, "assistant", reply.reply()));
        scoreRepo.save(new ScoreRecord(sessionId, reply.grammar(), reply.fluency(),
                reply.vocabulary(), reply.comment()));
        redis.cacheMessage(sessionId, "assistant", reply.reply());
        return reply;
    }

    /** 解析模型输出；模型偶尔包 ```json 围栏，解析失败也不能 500 */
    private ChatReply parse(String raw, String userInput) {
        String text = raw == null ? "" : raw.trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            try {
                JsonNode n = MAPPER.readTree(text.substring(start, end + 1));
                String replyText = n.path("reply").asText("Let's keep talking!");
                int g = clamp(n.path("grammar").asInt(7));
                int f = clamp(n.path("fluency").asInt(7));
                int v = clamp(n.path("vocabulary").asInt(7));
                return new ChatReply(replyText, g, f, v, (g + f + v) / 3,
                        n.path("comment").asText(""));
            } catch (Exception e) {
                log.warn("解析模型 JSON 失败：{}", e.toString());
            }
        }
        String plain = text.replace("```json", "").replace("```", "").trim();
        if (plain.isBlank()) plain = "...";
        return new ChatReply(plain, 7, 7, 7, 7, "模型返回格式异常，已使用兜底解析。");
    }

    private int clamp(int v) { return Math.max(0, Math.min(10, v)); }

    public List<Map<String, Object>> history(Long sessionId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ChatMessage m : messageRepo.findBySessionIdOrderByIdAsc(sessionId)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("role", m.getRole());
            row.put("content", m.getContent());
            row.put("createdAt", m.getCreatedAt() == null ? "" : m.getCreatedAt().toString());
            out.add(row);
        }
        return out;
    }

    public List<Map<String, Object>> scores(Long sessionId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ScoreRecord r : scoreRepo.findBySessionIdOrderByIdAsc(sessionId)) {
            out.add(Map.of("grammar", r.getGrammar(), "fluency", r.getFluency(),
                    "vocabulary", r.getVocabulary(), "total", r.total(),
                    "comment", r.getComment() == null ? "" : r.getComment()));
        }
        return out;
    }
}
