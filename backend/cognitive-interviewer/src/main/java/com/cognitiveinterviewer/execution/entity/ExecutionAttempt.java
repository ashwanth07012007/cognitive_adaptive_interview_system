package com.cognitiveinterviewer.execution.entity;

import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "execution_attempts")
public class ExecutionAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_question_id", nullable = false)
    private SessionQuestion sessionQuestion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ExecutionStatus status;

    @Column(nullable = false)
    private int passedTestCases;

    @Column(nullable = false)
    private int totalTestCases;

    @Column(nullable = false)
    private long executionTimeMs;

    @Column(nullable = false, updatable = false)
    private LocalDateTime attemptedAt;

    @PrePersist
    protected void onCreate() {
        attemptedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public SessionQuestion getSessionQuestion() { return sessionQuestion; }
    public void setSessionQuestion(SessionQuestion sessionQuestion) { this.sessionQuestion = sessionQuestion; }
    public ExecutionStatus getStatus() { return status; }
    public void setStatus(ExecutionStatus status) { this.status = status; }
    public int getPassedTestCases() { return passedTestCases; }
    public void setPassedTestCases(int passedTestCases) { this.passedTestCases = passedTestCases; }
    public int getTotalTestCases() { return totalTestCases; }
    public void setTotalTestCases(int totalTestCases) { this.totalTestCases = totalTestCases; }
    public long getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
    public LocalDateTime getAttemptedAt() { return attemptedAt; }
}
