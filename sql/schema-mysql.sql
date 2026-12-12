-- ============================================================
-- schema-mysql.sql —— MySQL 8.0 建库建表脚本
-- 用法：mysql -u root -p < schema-mysql.sql
-- 说明：H2 demo 模式由 JPA 自动建表（ddl-auto=update），
--       这份脚本是切 MySQL 时用的，字段与实体类一一对应。
-- ============================================================

CREATE DATABASE IF NOT EXISTS speakmate
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE speakmate;

-- 会话：一个用户的一轮陪练
CREATE TABLE IF NOT EXISTS chat_session (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_name   VARCHAR(32)  NOT NULL COMMENT '用户名，demo 阶段不做登录',
    scene       VARCHAR(32)  NOT NULL DEFAULT 'daily' COMMENT '场景：daily/interview/travel',
    started_at  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY idx_session_user (user_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='口语练习会话';

-- 消息：一轮问答存两条（user / assistant）
CREATE TABLE IF NOT EXISTS chat_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    session_id  BIGINT       NOT NULL,
    role        VARCHAR(16)  NOT NULL COMMENT 'user / assistant',
    content     TEXT         NOT NULL,
    created_at  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY idx_message_session (session_id),
    CONSTRAINT fk_message_session FOREIGN KEY (session_id) REFERENCES chat_session (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对话消息';

-- 评分：每轮回答的语法/流利度/词汇评分
CREATE TABLE IF NOT EXISTS score_record (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    session_id   BIGINT       NOT NULL,
    grammar      INT          NOT NULL COMMENT '语法 0-10',
    fluency      INT          NOT NULL COMMENT '流利度 0-10',
    vocabulary   INT          NOT NULL COMMENT '词汇 0-10',
    comment      VARCHAR(512) DEFAULT NULL COMMENT 'AI 给的一句点评',
    created_at   DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY idx_score_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评分记录';
