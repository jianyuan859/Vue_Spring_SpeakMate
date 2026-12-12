package com.speakmate.repo;

import com.speakmate.domain.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository 层：Spring Data JPA 会自动生成实现类。
 * 只要方法名符合规范（findByXxx / countByXxx），就不需要写 SQL。
 */
public interface ChatSessionRepo extends JpaRepository<ChatSession, Long> {
    List<ChatSession> findByUserNameOrderByStartedAtDesc(String userName);
}
