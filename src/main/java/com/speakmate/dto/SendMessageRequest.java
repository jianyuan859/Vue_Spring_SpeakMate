package com.speakmate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 请求体：发送一句话 */
public record SendMessageRequest(
        @NotBlank(message = "内容不能为空")
        @Size(max = 2000, message = "单条消息最长 2000 字符")
        String content
) {}
