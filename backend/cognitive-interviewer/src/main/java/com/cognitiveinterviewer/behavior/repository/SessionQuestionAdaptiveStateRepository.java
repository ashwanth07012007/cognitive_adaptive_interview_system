
package com.cognitiveinterviewer.behavior.repository;

import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SessionQuestionAdaptiveStateRepository
        extends JpaRepository<SessionQuestionAdaptiveState, Long> {

    Optional<SessionQuestionAdaptiveState>
    findBySessionQuestion_Id(Long sessionQuestionId);
}
