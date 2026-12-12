package com.speakmate.repo;

import com.speakmate.domain.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepo extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findBySessionIdOrderByIdAsc(Long sessionId);
    List<ChatMessage> findTop10BySessionIdOrderByIdDesc(Long sessionId);
    void deleteBySessionId(Long sessionId);
}
