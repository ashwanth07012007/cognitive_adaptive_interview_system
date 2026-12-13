package com.cognitiveinterviewer.execution.repository;

import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExecutionAttemptRepository extends JpaRepository<ExecutionAttempt, Long> {
    List<ExecutionAttempt> findBySessionQuestion_IdOrderByAttemptedAtAsc(Long sessionQuestionId);

    List<ExecutionAttempt> findBySessionQuestion_Session_IdOrderByAttemptedAtAsc(Long sessionId);
}
