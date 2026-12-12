package com.speakmate.repo;

import com.speakmate.domain.ScoreRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScoreRecordRepo extends JpaRepository<ScoreRecord, Long> {

    List<ScoreRecord> findBySessionIdOrderByIdAsc(Long sessionId);
    void deleteBySessionId(Long sessionId);
}
