
package com.cognitiveinterviewer.behavior.entity;

import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "session_question_adaptive_states",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_adaptive_state_session_question",
                        columnNames = {"session_question_id"}
                )
        }
)
public class SessionQuestionAdaptiveState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // One adaptive state for one question attempt.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "session_question_id",
            nullable = false,
            unique = true
    )
    private SessionQuestion sessionQuestion;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "current_mode",
            nullable = false,
            length = 30
    )
    private AdaptiveMode currentMode = AdaptiveMode.TESTING;

    @Column(name = "struggle_score", nullable = false)
    private int struggleScore = 0;

    @Column(name = "coaching_transition_count", nullable = false)
    private int coachingTransitionCount = 0;

    @Column(name = "last_transition_at")
    private LocalDateTime lastTransitionAt;

    @Column(name = "baseline_learned", nullable = false, columnDefinition = "boolean default false")
    private boolean baselineLearned = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // Protect against concurrent updates.
    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public SessionQuestion getSessionQuestion() {
        return sessionQuestion;
    }

    public void setSessionQuestion(SessionQuestion sessionQuestion) {
        this.sessionQuestion = sessionQuestion;
    }

    public AdaptiveMode getCurrentMode() {
        return currentMode;
    }

    public void setCurrentMode(AdaptiveMode currentMode) {
        this.currentMode = currentMode;
    }

    public int getStruggleScore() {
        return struggleScore;
    }

    public void setStruggleScore(int struggleScore) {
        this.struggleScore = struggleScore;
    }

    public int getCoachingTransitionCount() {
        return coachingTransitionCount;
    }

    public void setCoachingTransitionCount(int coachingTransitionCount) {
        this.coachingTransitionCount = coachingTransitionCount;
    }

    public LocalDateTime getLastTransitionAt() {
        return lastTransitionAt;
    }

    public void setLastTransitionAt(LocalDateTime lastTransitionAt) {
        this.lastTransitionAt = lastTransitionAt;
    }

    public boolean isBaselineLearned() {
        return baselineLearned;
    }

    public void setBaselineLearned(boolean baselineLearned) {
        this.baselineLearned = baselineLearned;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
