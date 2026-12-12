package com.speakmate.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 消息实体：一句用户发言或一句 AI 回复。
 * 设计上不建外键关联对象，只用 sessionId 存关联，避免双向关联带来的循环序列化问题。
 */
@Entity
@Table(name = "chat_message", indexes = @Index(name = "idx_message_session", columnList = "session_id"))
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;
    @Column(name = "role", nullable = false, length = 16)
    private String role;
    @Lob
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ChatMessage() {
    }

    public ChatMessage(Long sessionId, String role, String content) {
        this.sessionId = sessionId;
        this.role = role;
        this.content = content;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public String getRole() { return role; }
    public String getContent() { return content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
