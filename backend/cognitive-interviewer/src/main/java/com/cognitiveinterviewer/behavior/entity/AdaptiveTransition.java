package com.cognitiveinterviewer.behavior.entity;

import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "adaptive_transitions")
public class AdaptiveTransition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_question_id", nullable = false)
    private SessionQuestion sessionQuestion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AdaptiveMode fromMode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AdaptiveMode toMode;

    @Column(nullable = false)
    private int struggleScore;

    @Column(nullable = false, updatable = false)
    private LocalDateTime transitionedAt;

    @PrePersist
    protected void onCreate() {
        transitionedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public SessionQuestion getSessionQuestion() { return sessionQuestion; }
    public void setSessionQuestion(SessionQuestion sessionQuestion) { this.sessionQuestion = sessionQuestion; }
    public AdaptiveMode getFromMode() { return fromMode; }
    public void setFromMode(AdaptiveMode fromMode) { this.fromMode = fromMode; }
    public AdaptiveMode getToMode() { return toMode; }
    public void setToMode(AdaptiveMode toMode) { this.toMode = toMode; }
    public int getStruggleScore() { return struggleScore; }
    public void setStruggleScore(int struggleScore) { this.struggleScore = struggleScore; }
    public LocalDateTime getTransitionedAt() { return transitionedAt; }
}
