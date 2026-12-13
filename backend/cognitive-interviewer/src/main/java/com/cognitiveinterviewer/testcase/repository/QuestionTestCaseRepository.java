
package com.cognitiveinterviewer.testcase.repository;

import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionTestCaseRepository
        extends JpaRepository<QuestionTestCase, Long> {

    List<QuestionTestCase> findByQuestion_IdOrderBySequenceOrderAsc(
            Long questionId
    );

    List<QuestionTestCase> findByQuestion_IdAndActiveTrueOrderBySequenceOrderAsc(
            Long questionId
    );

    List<QuestionTestCase> findByQuestion_IdAndActiveTrueAndVisibilityOrderBySequenceOrderAsc(
            Long questionId,
            TestCaseVisibility visibility
    );
}
