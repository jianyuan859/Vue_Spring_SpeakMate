package com.speakmate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 大模型配置（yml 里的默认值，运行时可被「设置」页覆盖，见 LlmSettingsService）。
 */
@Component
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    /** mock：本地模拟；api：任意 OpenAI 兼容接口（智谱 / DeepSeek / 硅基流动 / 百炼 都行） */
    private String mode = "mock";
    private String apiKey = "";
    private String baseUrl = "https://open.bigmodel.cn/api/paas/v4";
    private String model = "glm-4-flash";
    private int timeoutSeconds = 30;
    private double temperature = 0.8;

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
}
