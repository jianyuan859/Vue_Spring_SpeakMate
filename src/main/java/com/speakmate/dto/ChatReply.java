package com.speakmate.dto;

/**
 * 一轮回复的返回体。
 * 用 record（Java 16+）代替手写 getter/setter，值对象最合适。
 * Jackson 会自动把 record 的组件名当成 JSON 字段名，前端拿到的就是
 * {"reply":"...","grammar":8,...}
 */
public record ChatReply(
        String reply,
        int grammar,
        int fluency,
        int vocabulary,
        int total,
        String comment
) {}
