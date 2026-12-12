package com.speakmate.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 会话实体：一次口语练习 = 一条 chat_session 记录。
 *
 * 注解说明：
 * @Entity     告诉 JPA 这个类对应一张表
 * @Table      指定表名与索引
 * @Id         主键
 * @GeneratedValue(strategy = IDENTITY) 使用数据库自增（MySQL 的 AUTO_INCREMENT）
 * @Column     列定义，nullable/length 会参与 DDL 生成
 */
@Entity
@Table(name = "chat_session", indexes = @Index(name = "idx_session_user", columnList = "user_name"))
public class ChatSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_name", nullable = false, length = 32)
    private String userName;
    @Column(name = "lang", nullable = false, length = 8)
    private String lang = "en";
    @Column(name = "scene", nullable = false, length = 32)
    private String scene = "daily";

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt = LocalDateTime.now();

    /** JPA 规范要求无参构造器，否则反射实例化会失败 */
    public ChatSession() {
    }

    public ChatSession(String userName, String lang, String scene) {
        this.userName = userName;
        this.lang = lang;
        this.scene = scene;
        this.startedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getLang() { return lang == null ? "en" : lang; }
    public void setLang(String lang) { this.lang = lang; }
    public String getScene() { return scene; }
    public void setScene(String scene) { this.scene = scene; }
    public LocalDateTime getStartedAt() { return startedAt; }
}
