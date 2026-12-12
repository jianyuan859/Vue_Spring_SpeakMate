package com.speakmate.service;

import com.speakmate.domain.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 字幕翻译服务。
 *
 * 优先级：在线模型（准） -> 离线词表（能看个大概）。
 * 前端会把整段对话一次性发过来，避免一句一个请求。
 */
@Service
public class TranslateService {

    private static final Logger log = LoggerFactory.getLogger(TranslateService.class);

    private final LlmClient llm;
    private final LlmSettingsService settings;

    public TranslateService(LlmClient llm, LlmSettingsService settings) {
        this.llm = llm;
        this.settings = settings;
    }

    /**
     * @param texts      待翻译的句子（按字幕顺序）
     * @param targetCode 目标语言代码，如 zh / en / ja
     * @param sourceCode 源语言代码（会话语种）
     * @param coachName  陪练名字，离线整句表里要把 {coach} 换掉
     */
    public Map<String, Object> translate(List<String> texts, String targetCode,
                                         String sourceCode, String coachName) {
        Language target = Language.of(targetCode);
        List<String> clean = new ArrayList<>();
        for (String t : texts) clean.add(t == null ? "" : t.trim());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("target", target.getCode());
        out.put("targetName", target.getCnName());
        if (settings.realEnabled()) {
            try {
                List<String> zh = llm.translate(clean, target.getCnName());
                out.put("translations", zh);
                out.put("engine", "api");
                out.put("note", "在线模型翻译");
                return out;
            } catch (Exception e) {
                log.warn("在线翻译失败，回落到离线词表：{}", e.toString());
            }
        }
        if (!OfflineTranslator.supports(target.getCode())) {
            out.put("translations", new ArrayList<>());
            out.put("engine", "offline");
            out.put("note", "离线模式只能翻成中文；在「设置 → 回复引擎」填入 API Key 后可翻译成任意语言。");
            return out;
        }

        List<String> result = new ArrayList<>();
        int miss = 0;
        for (String t : clean) {
            String r = OfflineTranslator.toChinese(t, sourceCode, coachName);
            if (r == null) miss++;
            result.add(r);
        }
        out.put("translations", result);
        out.put("engine", "offline");
        out.put("note", miss == 0
                ? "离线近似译文（逐词对照，语序不保证）；接入在线模型后为精准翻译。"
                : "有 " + miss + " 句离线词表没覆盖到；接入在线模型后可以全部翻译。");
        return out;
    }
}
