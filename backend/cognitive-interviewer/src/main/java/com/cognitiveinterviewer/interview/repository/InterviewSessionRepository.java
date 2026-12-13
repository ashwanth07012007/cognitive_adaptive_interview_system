package com.cognitiveinterviewer.interview.repository;

import com.cognitiveinterviewer.interview.entity.InterviewSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface InterviewSessionRepository
        extends JpaRepository<InterviewSession, Long> {

    @EntityGraph(attributePaths = {
            "sessionQuestions",
            "sessionQuestions.question"
    })
    List<InterviewSession> findByCandidate_EmailOrderByCreatedAtDesc(
            String email
    );

    @EntityGraph(attributePaths = {
            "sessionQuestions",
            "sessionQuestions.question"
    })
    List<InterviewSession> findByCandidate_EmailAndPublishedTrueOrderByCreatedAtDesc(
            String email
    );

    @EntityGraph(attributePaths = {
            "sessionQuestions",
            "sessionQuestions.question"
    })
    Optional<InterviewSession> findByIdAndCandidate_Email(
            Long id,
            String email
    );

    @EntityGraph(attributePaths = {
            "sessionQuestions",
            "sessionQuestions.question"
    })
    Optional<InterviewSession> findByIdAndCandidate_EmailAndPublishedTrue(
            Long id,
            String email
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s
            from InterviewSession s
            join s.candidate c
            where s.id = :id and c.email = :email and s.published = true
            """)
    Optional<InterviewSession> findByIdAndCandidateEmailForUpdate(
            @Param("id") Long id,
            @Param("email") String email
    );

    @EntityGraph(attributePaths = {
            "candidate",
            "sessionQuestions",
            "sessionQuestions.question"
    })
    List<InterviewSession> findAllByOrderByCreatedAtDesc();
}