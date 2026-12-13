
package com.cognitiveinterviewer.behavior.repository;

import com.cognitiveinterviewer.behavior.entity.CandidateBehaviorBaseline;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CandidateBehaviorBaselineRepository
        extends JpaRepository<CandidateBehaviorBaseline, Long> {

    Optional<CandidateBehaviorBaseline>
    findByCandidate_IdAndCategoryAndDifficulty(
            Long candidateId,
            Category category,
            Difficulty difficulty
    );
}
