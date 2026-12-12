package com.speakmate.domain;

/**
 * 支持陪练的语种。
 *
 * 每一行把"一个语言"需要的四样东西捆在一起，避免在 Service 里到处写 if-else：
 *   code        前后端约定的语种代码（存库、拼 URL 都用它）
 *   cnName      中文名，界面上给中国用户看
 *   nativeName  该语言自己的写法，界面副标题用
 *   ttsLang     浏览器 speechSynthesis 的语言标签（读出来用）
 *   asrLang     浏览器 SpeechRecognition 的语言标签（听写用）
 *   coachName   AI 陪练在这个语种下的名字，换语言就换人设
 */
public enum Language {

    EN("en", "英语", "English", "en-US", "en-US", "Emma"),
    JA("ja", "日语", "日本語", "ja-JP", "ja-JP", "アキ"),
    KO("ko", "韩语", "한국어", "ko-KR", "ko-KR", "민지"),
    FR("fr", "法语", "Français", "fr-FR", "fr-FR", "Camille"),
    DE("de", "德语", "Deutsch", "de-DE", "de-DE", "Lukas"),
    ES("es", "西班牙语", "Español", "es-ES", "es-ES", "Lucía"),
    ZH("zh", "中文", "中文", "zh-CN", "zh-CN", "小雨");

    private final String code;
    private final String cnName;
    private final String nativeName;
    private final String ttsLang;
    private final String asrLang;
    private final String coachName;

    Language(String code, String cnName, String nativeName,
             String ttsLang, String asrLang, String coachName) {
        this.code = code;
        this.cnName = cnName;
        this.nativeName = nativeName;
        this.ttsLang = ttsLang;
        this.asrLang = asrLang;
        this.coachName = coachName;
    }

    /** 找不到就回退英语：老数据没有 lang 字段，不能因为一个 null 就 500 */
    public static Language of(String code) {
        if (code == null) return EN;
        for (Language l : values()) {
            if (l.code.equalsIgnoreCase(code)) return l;
        }
        return EN;
    }

    public String getCode() { return code; }
    public String getCnName() { return cnName; }
    public String getNativeName() { return nativeName; }
    public String getTtsLang() { return ttsLang; }
    public String getAsrLang() { return asrLang; }
    public String getCoachName() { return coachName; }
}
