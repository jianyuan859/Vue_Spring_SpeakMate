package com.speakmate.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 评分实体：每次 AI 回复都带一组评分，存下来做"进步曲线"。
 */
@Entity
@Table(name = "score_record", indexes = @Index(name = "idx_score_session", columnList = "session_id"))
public class ScoreRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    private int grammar;
    private int fluency;
    private int vocabulary;

    @Column(name = "comment", length = 512)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ScoreRecord() {
    }

    public ScoreRecord(Long sessionId, int grammar, int fluency, int vocabulary, String comment) {
        this.sessionId = sessionId;
        this.grammar = grammar;
        this.fluency = fluency;
        this.vocabulary = vocabulary;
        this.comment = comment;
    }

    /** 总分 = 三项平均，用于前端进度条 */
    public int total() { return (grammar + fluency + vocabulary) / 3; }

    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public int getGrammar() { return grammar; }
    public int getFluency() { return fluency; }
    public int getVocabulary() { return vocabulary; }
    public String getComment() { return comment; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
