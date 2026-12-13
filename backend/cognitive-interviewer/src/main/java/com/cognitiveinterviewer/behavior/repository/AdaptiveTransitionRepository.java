package com.cognitiveinterviewer.behavior.repository;

import com.cognitiveinterviewer.behavior.entity.AdaptiveTransition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdaptiveTransitionRepository extends JpaRepository<AdaptiveTransition, Long> {
    List<AdaptiveTransition> findBySessionQuestion_Session_IdOrderByTransitionedAtAsc(Long sessionId);
}
