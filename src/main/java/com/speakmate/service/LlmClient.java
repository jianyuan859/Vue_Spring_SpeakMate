package com.speakmate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakmate.domain.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大模型客户端（OpenAI 兼容协议：/chat/completions）。
 *
 * 两种模式：
 *   - api：真的发请求，人设、记忆、翻译都靠提示词 + history
 *   - mock：没配 Key 时走 {@link MockBrain}，保证链路能跑通、也尽量像在听你说话
 */
@Service
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final LlmSettingsService settings;
    private final ObjectMapper mapper = new ObjectMapper();
    private final RestClient http;

    public LlmClient(LlmSettingsService settings) {
        this.settings = settings;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        f.setReadTimeout((int) Duration.ofSeconds(40).toMillis());
        this.http = RestClient.builder().requestFactory(f).build();
    }

    /**
     * 发一轮对话，返回模型输出的纯文本（约定为 JSON 字符串）。
     * 在线失败会自动降级到 MockBrain，不让用户看到一个 500。
     */
    public String chat(String systemPrompt, List<Map<String, String>> history,
                       String userInput, String langCode) {
        if (settings.realEnabled()) {
            try {
                return callRemote(systemPrompt, history, userInput);
            } catch (Exception e) {
                log.warn("调用在线模型失败，本轮降级为本地模拟：{}", e.toString());
            }
        }
        return mockReply(history, userInput, langCode);
    }

    /* ============================ 在线模型 ============================ */

    private String callRemote(String systemPrompt, List<Map<String, String>> history, String userInput) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        for (Map<String, String> h : history) {
            String role = h.getOrDefault("role", "user");
            if ("assistant".equals(role) || "user".equals(role)) messages.add(h);
        }
        messages.add(Map.of("role", "user", "content", userInput));
        return callRaw(messages, 400);
    }

    /** 最底层的请求：给定 messages 返回 content 文本 */
    private String callRaw(List<Map<String, String>> messages, int maxTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.getModel());
        body.put("messages", messages);
        body.put("temperature", settings.getTemperature());
        body.put("max_tokens", maxTokens);

        String url = settings.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        String raw = http.post()
                .uri(url)
                .header("Authorization", "Bearer " + settings.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root;
        try {
            root = mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("模型返回的不是合法 JSON：" + raw, e);
        }
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        if (content.isMissingNode()) {
            throw new IllegalStateException("响应里没有 choices[0].message.content：" + raw);
        }
        return content.asText();
    }

    /** 设置页的「测试连接」：发一句最短的请求，验证 Key / 地址 / 模型名是否可用 */
    public Map<String, Object> test() {
        Map<String, Object> out = new LinkedHashMap<>();
        if (!settings.realEnabled()) {
            out.put("ok", false);
            out.put("message", "当前是本地模拟模式（mode=mock 或没填 Key），不需要测。填 Key 并把模式改成 api 再测。");
            return out;
        }
        long t0 = System.currentTimeMillis();
        try {
            String txt = callRemote("You are a ping tester. Reply with OK only.",
                    List.of(), "ping");
            out.put("ok", true);
            out.put("message", "连接成功：" + txt);
            out.put("ms", System.currentTimeMillis() - t0);
        } catch (Exception e) {
            out.put("ok", false);
            out.put("message", "连接失败：" + e.getMessage());
            out.put("ms", System.currentTimeMillis() - t0);
        }
        return out;
    }

    /**
     * 批量翻译（字幕用）：一次把整段对话的所有句子交出去，返回与输入等长的译文数组。
     * 提示词强制"只输出 JSON 数组"，避免模型加解释；解析失败会剥掉 ``` 包裹再试一次。
     */
    public List<String> translate(List<String> texts, String targetName) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content",
                "You are a professional subtitle translator. Translate every item into " + targetName + ".\n"
                        + "Rules: keep names and numbers as-is; keep the tone casual and spoken; "
                        + "do not merge or split items; output ONLY a JSON array of strings with the same length, "
                        + "no markdown, no explanation."));
        StringBuilder sb = new StringBuilder("Translate these lines:\n");
        for (String t : texts) sb.append("- ").append(t.replace("\n", " ")).append('\n');
        messages.add(Map.of("role", "user", "content", sb.toString()));

        String raw = callRaw(messages, Math.min(2000, 200 + texts.size() * 120));
        String json = raw.trim();
        int start = json.indexOf('['), end = json.lastIndexOf(']');
        if (start >= 0 && end > start) json = json.substring(start, end + 1);
        try {
            JsonNode arr = mapper.readTree(json);
            List<String> out = new ArrayList<>();
            for (JsonNode n : arr) out.add(n.asText());
            if (out.size() != texts.size()) {
                throw new IllegalStateException("译文条数不匹配：要 " + texts.size() + " 条，返回 " + out.size());
            }
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("译文解析失败：" + e.getMessage() + " 原始返回：" + raw, e);
        }
    }

    /* ============================ 本地模拟 ============================ */

    /** 离线回复：交给 MockBrain 抓关键词、归类、引用你的话反问 */
    private String mockReply(List<Map<String, String>> history, String userInput, String langCode) {
        Language lang = Language.of(langCode);
        MockBrain.Read read = MockBrain.read(lang, userInput);
        int turns = history.size() / 2;
        String reply = MockBrain.reply(lang, read, turns);
        int[] s = MockBrain.scores(read);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("reply", reply);
        out.put("grammar", s[0]);
        out.put("fluency", s[1]);
        out.put("vocabulary", s[2]);
        out.put("comment", MockBrain.comment(read));
        try {
            return mapper.writeValueAsString(out);
        } catch (Exception e) {
            return "{\"reply\":\"OK\",\"grammar\":6,\"fluency\":6,\"vocabulary\":6,\"comment\":\"\"}";
        }
    }
}
