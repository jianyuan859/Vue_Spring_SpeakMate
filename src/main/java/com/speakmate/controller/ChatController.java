package com.speakmate.controller;

import com.speakmate.domain.ChatSession;
import com.speakmate.dto.ChatReply;
import com.speakmate.dto.CreateSessionRequest;
import com.speakmate.dto.SendMessageRequest;
import com.speakmate.service.ChatService;
import com.speakmate.service.LlmClient;
import com.speakmate.service.LlmSettingsService;
import com.speakmate.service.RedisService;
import com.speakmate.service.TranslateService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST 控制器：前端通过 HTTP 调这里。
 * 新增：会话详情（字幕+评分总结）、个人汇总、大模型设置（运行时切换真模型）。
 */
@RestController
@RequestMapping("/api")
public class ChatController {

    private final ChatService chatService;
    private final RedisService redisService;
    private final LlmSettingsService llmSettings;
    private final LlmClient llmClient;
    private final TranslateService translateService;

    public ChatController(ChatService chatService, RedisService redisService,
                          LlmSettingsService llmSettings, LlmClient llmClient,
                          TranslateService translateService) {
        this.chatService = chatService;
        this.redisService = redisService;
        this.llmSettings = llmSettings;
        this.llmClient = llmClient;
        this.translateService = translateService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app", "speakmate");
        m.put("name", "语伴AI");
        m.put("status", "UP");
        m.put("redis", redisService.ping() ? "UP" : "DOWN(已降级)");
        m.put("llm", llmSettings.realEnabled() ? "api(" + llmSettings.getModel() + ")" : "mock");
        return m;
    }

    @GetMapping("/languages")
    public List<Map<String, Object>> languages() {
        return chatService.languages();
    }

    @PostMapping("/sessions")
    public Map<String, Object> create(@Valid @RequestBody CreateSessionRequest req) {
        ChatSession s = chatService.start(req);
        List<Map<String, Object>> history = chatService.history(s.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessionId", s.getId());
        m.put("userName", s.getUserName());
        m.put("lang", s.getLang());
        m.put("scene", s.getScene());
        m.put("greeting", history.isEmpty() ? "" : history.get(0).get("content"));
        return m;
    }

    @GetMapping("/sessions")
    public List<Map<String, Object>> sessions(@RequestParam(value = "userName", required = false) String userName) {
        return chatService.sessions(userName);
    }

    @GetMapping("/sessions/{id}")
    public Map<String, Object> sessionMeta(@PathVariable("id") Long id) {
        return chatService.sessionMeta(id);
    }
    @GetMapping("/sessions/{id}/detail")
    public Map<String, Object> detail(@PathVariable("id") Long id) {
        return chatService.detail(id);
    }

    @DeleteMapping("/sessions/{id}")
    public Map<String, Object> delete(@PathVariable("id") Long id) {
        chatService.delete(id);
        return Map.of("deleted", id);
    }

    @PostMapping("/sessions/{id}/messages")
    public ChatReply send(@PathVariable("id") Long id, @Valid @RequestBody SendMessageRequest req) {
        return chatService.send(id, req.content());
    }

    @GetMapping("/sessions/{id}/messages")
    public List<Map<String, Object>> history(@PathVariable("id") Long id) {
        return chatService.history(id);
    }

    @GetMapping("/sessions/{id}/scores")
    public List<Map<String, Object>> scores(@PathVariable("id") Long id) {
        return chatService.scores(id);
    }

    @GetMapping("/sessions/{id}/summary")
    public Map<String, Object> summary(@PathVariable("id") Long id) {
        return chatService.summary(id);
    }
    @GetMapping("/profile")
    public Map<String, Object> profile(@RequestParam(value = "userName", required = false) String userName) {
        return chatService.profile(userName);
    }

    /* ======================= 字幕翻译 ======================= */
    @PostMapping("/translate")
    public Map<String, Object> translate(@RequestBody Map<String, Object> body) {
        List<String> texts = new ArrayList<>();
        Object raw = body.get("texts");
        if (raw instanceof List<?> list) {
            for (Object o : list) texts.add(String.valueOf(o));
        }
        String target = String.valueOf(body.getOrDefault("target", "zh"));
        String source = String.valueOf(body.getOrDefault("source", "en"));
        String coachName = String.valueOf(body.getOrDefault("coachName", ""));
        return translateService.translate(texts, target, source, coachName);
    }

    /* ======================= 大模型设置 ======================= */

    @GetMapping("/settings/llm")
    public Map<String, Object> llmStatus() {
        return llmSettings.status();
    }

    @PostMapping("/settings/llm")
    public Map<String, Object> llmUpdate(@RequestBody Map<String, String> body) {
        llmSettings.update(body);
        return llmSettings.status();
    }

    @PostMapping("/settings/llm/test")
    public Map<String, Object> llmTest() {
        return llmClient.test();
    }
}
