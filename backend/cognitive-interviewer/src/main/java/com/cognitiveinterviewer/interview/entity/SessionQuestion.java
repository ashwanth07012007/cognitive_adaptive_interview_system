package com.cognitiveinterviewer.interview.entity;

import com.cognitiveinterviewer.question.entity.Question;
import jakarta.persistence.*;

@Entity
@Table(
        name = "session_questions",
        uniqueConstraints = {
                @UniqueConstraint(
                        columnNames = {"session_id", "question_id"}
                ),
                @UniqueConstraint(
                        columnNames = {"session_id", "sequence_order"}
                )
        }
)
public class SessionQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private InterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    public SessionQuestion() {
    }

    public SessionQuestion(Question question, Integer sequenceOrder) {
        this.question = question;
        this.sequenceOrder = sequenceOrder;
    }

    public Long getId() {
        return id;
    }

    public InterviewSession getSession() {
        return session;
    }

    public void setSession(InterviewSession session) {
        this.session = session;
    }

    public Question getQuestion() {
        return question;
    }

    public Integer getSequenceOrder() {
        return sequenceOrder;
    }
}