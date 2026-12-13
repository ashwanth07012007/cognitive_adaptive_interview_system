
package com.cognitiveinterviewer.behavior.repository;

import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SessionQuestionMetricsRepository
        extends JpaRepository<SessionQuestionMetrics, Long> {

    Optional<SessionQuestionMetrics>
    findBySessionQuestion_Id(Long sessionQuestionId);
}