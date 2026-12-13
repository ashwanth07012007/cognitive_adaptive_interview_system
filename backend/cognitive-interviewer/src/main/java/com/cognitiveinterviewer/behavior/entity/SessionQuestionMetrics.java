
package com.cognitiveinterviewer.behavior.entity;

import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "session_question_metrics")
public class SessionQuestionMetrics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "session_question_id",
            nullable = false,
            unique = true
    )
    private SessionQuestion sessionQuestion;

    @Column(nullable = false)
    private long activeTimeMs = 0;

    @Column(nullable = false)
    private long totalEditCount = 0;

    @Column(nullable = false)
    private long backspaceCount = 0;

    @Column(nullable = false)
    private long pauseCount = 0;

    @Column(nullable = false)
    private long longestPauseMs = 0;

    @Column(nullable = false)
    private long hintRequestCount = 0;

    private LocalDateTime updatedAt;

    // Decaying recent-activity measurements
    @Column(nullable = false, columnDefinition = "double precision default 0")
    private double recentEditActivity = 0;

    @Column(nullable = false, columnDefinition = "double precision default 0")
    private double recentBackspaceActivity = 0;

    @Column(nullable = false, columnDefinition = "double precision default 0")
    private double recentPauseActivity = 0;

    @Column(nullable = false, columnDefinition = "double precision default 0")
    private double recentActiveTimeMs = 0;

    private LocalDateTime lastActivitySnapshotAt;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int unsuccessfulAttemptCount = 0;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int acceptedAttemptCount = 0;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int bestPassedTestCases = 0;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int lastAttemptPassedTestCases = 0;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int lastAttemptTotalTestCases = 0;
    
    @Column(nullable = false)
    private long inactivityMs = 0;

    @PrePersist
    @PreUpdate
    protected void updateTimestamp() {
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

    public long getActiveTimeMs() {
        return activeTimeMs;
    }

    public void setActiveTimeMs(long activeTimeMs) {
        this.activeTimeMs = activeTimeMs;
    }

    public long getTotalEditCount() {
        return totalEditCount;
    }

    public void setTotalEditCount(long totalEditCount) {
        this.totalEditCount = totalEditCount;
    }

    public long getBackspaceCount() {
        return backspaceCount;
    }

    public void setBackspaceCount(long backspaceCount) {
        this.backspaceCount = backspaceCount;
    }

    public long getPauseCount() {
        return pauseCount;
    }

    public void setPauseCount(long pauseCount) {
        this.pauseCount = pauseCount;
    }

    public long getLongestPauseMs() {
        return longestPauseMs;
    }

    public void setLongestPauseMs(long longestPauseMs) {
        this.longestPauseMs = longestPauseMs;
    }

    public long getHintRequestCount() {
        return hintRequestCount;
    }

    public void setHintRequestCount(long hintRequestCount) {
        this.hintRequestCount = hintRequestCount;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public double getRecentEditActivity() {
        return recentEditActivity;
    }

    public void setRecentEditActivity(double recentEditActivity) {
        this.recentEditActivity = recentEditActivity;
    }

    public double getRecentBackspaceActivity() {
        return recentBackspaceActivity;
    }

    public void setRecentBackspaceActivity(double recentBackspaceActivity) {
        this.recentBackspaceActivity = recentBackspaceActivity;
    }

    public double getRecentPauseActivity() {
        return recentPauseActivity;
    }

    public void setRecentPauseActivity(double recentPauseActivity) {
        this.recentPauseActivity = recentPauseActivity;
    }

    public double getRecentActiveTimeMs() {
        return recentActiveTimeMs;
    }

    public void setRecentActiveTimeMs(double recentActiveTimeMs) {
        this.recentActiveTimeMs = recentActiveTimeMs;
    }

    public LocalDateTime getLastActivitySnapshotAt() {
        return lastActivitySnapshotAt;
    }

    public void setLastActivitySnapshotAt(LocalDateTime lastActivitySnapshotAt) {
        this.lastActivitySnapshotAt = lastActivitySnapshotAt;
    }

    public int getUnsuccessfulAttemptCount() { return unsuccessfulAttemptCount; }
    public void setUnsuccessfulAttemptCount(int unsuccessfulAttemptCount) { this.unsuccessfulAttemptCount = unsuccessfulAttemptCount; }
    public int getAcceptedAttemptCount() { return acceptedAttemptCount; }
    public void setAcceptedAttemptCount(int acceptedAttemptCount) { this.acceptedAttemptCount = acceptedAttemptCount; }
    public int getBestPassedTestCases() { return bestPassedTestCases; }
    public void setBestPassedTestCases(int bestPassedTestCases) { this.bestPassedTestCases = bestPassedTestCases; }
    public int getLastAttemptPassedTestCases() { return lastAttemptPassedTestCases; }
    public void setLastAttemptPassedTestCases(int lastAttemptPassedTestCases) { this.lastAttemptPassedTestCases = lastAttemptPassedTestCases; }
    public int getLastAttemptTotalTestCases() { return lastAttemptTotalTestCases; }
    public void setLastAttemptTotalTestCases(int lastAttemptTotalTestCases) { this.lastAttemptTotalTestCases = lastAttemptTotalTestCases; }
    public long getInactivityMs() { return inactivityMs; }
    public void setInactivityMs(long inactivityMs) { this.inactivityMs = inactivityMs; }
}