package com.speakmate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 请求体：创建会话。
 * @NotBlank 拒绝 null/空串/纯空格；@Size 限制长度，配合 Controller 的 @Valid 生效。
 * 校验失败由全局异常处理转成 400 + 可读提示。
 */
public record CreateSessionRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 32, message = "用户名最长 32 个字符")
        String userName,
        @Size(max = 8)
        String lang,

        @Size(max = 32)
        String scene
) {}
