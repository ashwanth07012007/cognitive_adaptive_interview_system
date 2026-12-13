package com.cognitiveinterviewer.question.repository;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByActiveTrue();

    List<Question> findByActiveTrueAndCategory(Category category);

    List<Question> findByActiveTrueAndDifficulty(Difficulty difficulty);

    List<Question> findByActiveTrueAndCategoryAndDifficulty(
            Category category,
            Difficulty difficulty
    );
}