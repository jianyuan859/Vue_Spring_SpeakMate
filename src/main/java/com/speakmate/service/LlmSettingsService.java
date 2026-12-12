package com.speakmate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.speakmate.config.LlmProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 大模型运行时配置：允许在「设置」页直接填 Key / 模型，不用改 yml 再重启。
 * 优先级：data/llm-config.json > application.yml。文件里不存明文以外的东西，demo 够用。
 */
@Service
public class LlmSettingsService {

    private static final Logger log = LoggerFactory.getLogger(LlmSettingsService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path FILE = Path.of("data", "llm-config.json");

    private final LlmProperties defaults;

    private volatile String mode;
    private volatile String apiKey;
    private volatile String baseUrl;
    private volatile String model;
    private volatile double temperature;

    public LlmSettingsService(LlmProperties defaults) {
        this.defaults = defaults;
        this.mode = defaults.getMode();
        this.apiKey = defaults.getApiKey();
        this.baseUrl = defaults.getBaseUrl();
        this.model = defaults.getModel();
        this.temperature = defaults.getTemperature();
    }
    @PostConstruct
    void load() {
        try {
            if (!Files.exists(FILE)) return;
            Map<?, ?> m = MAPPER.readValue(FILE.toFile(), Map.class);
            if (m.get("mode") != null) mode = String.valueOf(m.get("mode"));
            if (m.get("apiKey") != null) apiKey = String.valueOf(m.get("apiKey"));
            if (m.get("baseUrl") != null) baseUrl = String.valueOf(m.get("baseUrl"));
            if (m.get("model") != null) model = String.valueOf(m.get("model"));
            if (m.get("temperature") != null) temperature = Double.parseDouble(String.valueOf(m.get("temperature")));
            log.info("已载入运行时模型配置：mode={} model={}", mode, model);
        } catch (Exception e) {
            log.warn("读取 llm-config.json 失败，使用 yml 默认值：{}", e.toString());
        }
    }

    public synchronized void update(Map<String, String> in) {
        if (in.get("mode") != null && !in.get("mode").isBlank()) mode = in.get("mode").trim();
        if (in.get("apiKey") != null) apiKey = in.get("apiKey").trim();
        if (in.get("baseUrl") != null && !in.get("baseUrl").isBlank()) baseUrl = in.get("baseUrl").trim();
        if (in.get("model") != null && !in.get("model").isBlank()) model = in.get("model").trim();
        if (in.get("temperature") != null && !in.get("temperature").isBlank()) {
            try { temperature = Math.max(0, Math.min(1.5, Double.parseDouble(in.get("temperature")))); }
            catch (NumberFormatException ignored) { }
        }
        persist();
    }

    private void persist() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", mode);
        m.put("apiKey", apiKey);
        m.put("baseUrl", baseUrl);
        m.put("model", model);
        m.put("temperature", temperature);
        try {
            Files.createDirectories(FILE.getParent());
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(FILE.toFile(), m);
        } catch (Exception e) {
            log.warn("保存 llm-config.json 失败：{}", e.toString());
        }
    }

    /** 有 key 且模式不是 mock 才真调接口；没 key 自动退回本地模拟 */
    public boolean realEnabled() {
        return !"mock".equalsIgnoreCase(mode) && apiKey != null && !apiKey.isBlank();
    }

    public String getMode() { return mode; }
    public String getApiKey() { return apiKey; }
    public String getBaseUrl() { return baseUrl; }
    public String getModel() { return model; }
    public double getTemperature() { return temperature; }

    /** 给前端「设置」页看的脱敏状态 */
    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", mode);
        m.put("model", model);
        m.put("baseUrl", baseUrl);
        m.put("temperature", temperature);
        m.put("hasKey", apiKey != null && !apiKey.isBlank());
        m.put("keyTail", (apiKey == null || apiKey.length() < 6) ? "" : apiKey.substring(apiKey.length() - 4));
        m.put("realEnabled", realEnabled());
        m.put("note", realEnabled()
                ? "真模型已启用，回复由在线大模型生成"
                : "本地模拟会听你说了什么（关键词规则），但不是真模型；填 Key 切在线才是真朋友");
        return m;
    }
}
