
import { useEffect, useState } from "react";
import { CheckCircle2, Circle, Clock3 } from "lucide-react";

function formatElapsedTime(startedAt) {
    if (!startedAt) return "00:00:00";

    const elapsedSeconds = Math.max(
        0,
        Math.floor((Date.now() - new Date(startedAt).getTime()) / 1000)
    );

    const hours = Math.floor(elapsedSeconds / 3600);
    const minutes = Math.floor((elapsedSeconds % 3600) / 60);
    const seconds = elapsedSeconds % 60;

    return [hours, minutes, seconds]
        .map((value) => String(value).padStart(2, "0"))
        .join(":");
}

function formatRemaining(expiresAt) {
    if (!expiresAt) return null;
    const seconds = Math.max(0, Math.floor((new Date(expiresAt).getTime() - Date.now()) / 1000));
    const minutes = Math.floor(seconds / 60);
    const remainder = seconds % 60;
    return `${String(minutes).padStart(2, "0")}:${String(remainder).padStart(2, "0")}`;
}

function InterviewHeader({
    startedAt,
    questions,
    selectedQuestionId,
    questionProgress = {},
    onSelectQuestion,
    onEndInterview,
    ending,
    expiresAt,
    adaptiveMode = "TESTING",
    adaptiveScore
}) {
    const [elapsedTime, setElapsedTime] = useState(
        () => formatElapsedTime(startedAt)
    );
    const [remainingTime, setRemainingTime] = useState(() => formatRemaining(expiresAt));

    useEffect(() => {
        const updateTimer = () => {
            setElapsedTime(formatElapsedTime(startedAt));
            setRemainingTime(formatRemaining(expiresAt));
        };

        updateTimer();

        const interval = setInterval(updateTimer, 1000);

        return () => clearInterval(interval);
    }, [startedAt, expiresAt]);

    const selectedQuestion = questions.find(
        (question) => question.questionId === selectedQuestionId
    );

    return (
        <header className="interview-header">

            <div className="interview-header-top">
                <div>
                    <span className="workspace-eyebrow">
                        COGNITIVE INTERVIEWER
                    </span>

                    <h1>Interview Workspace</h1>

                </div>

                <div className="interview-header-actions">
                    <div className="interview-timer">
                        <Clock3 size={17} />
                        <span aria-label={`Elapsed time ${elapsedTime}`} title="Elapsed interview time">
                            {elapsedTime}
                        </span>
                    </div>
                    {remainingTime && (
                        <div className="interview-timer countdown" title="Remaining interview time">
                            <Clock3 size={17} />
                            <span>{remainingTime}</span>
                        </div>
                    )}

                    <span
                        className={`adaptive-mode-badge ${adaptiveMode.toLowerCase()}`}
                        aria-label={`Adaptive mode: ${adaptiveMode.replace("_", " ")}`}
                        title={adaptiveScore
                            ? `Current struggle score: ${adaptiveScore.struggleScore}/100`
                            : "Adaptive mode"}
                    >
                        {adaptiveMode.replace("_", " ")}
                    </span>

                    <span className="session-status">
                        IN PROGRESS
                    </span>

                    <button
                        className="end-interview-button"
                        onClick={onEndInterview}
                        disabled={ending}
                    >
                        {ending ? "Ending..." : "End Interview"}
                    </button>
                </div>
            </div>

            <div className="header-question-section">
                <div className="question-strip-heading">
                    <span>Session Questions</span>

                    <span>
                        {selectedQuestion?.sequenceOrder || 0}
                        {" / "}
                        {questions.length}
                    </span>
                </div>

                <div className="question-strip">
                    {questions.map((question) => {
                        const isSelected =
                            question.questionId === selectedQuestionId;

                        return (
                            <button
                                key={question.questionId}
                                className={`question-strip-item ${
                                    isSelected ? "active" : ""
                                }`}
                                aria-current={isSelected ? "page" : undefined}
                                aria-label={`Question ${question.sequenceOrder}: ${question.title}${questionProgress[question.questionId]?.accepted ? ", completed" : questionProgress[question.questionId]?.attempted ? ", attempted" : ""}`}
                                onClick={() =>
                                    onSelectQuestion(question.questionId)
                                }
                            >
                                <span className="question-tab-label">
                                    Q{question.sequenceOrder}
                                </span>

                                <small>{question.title}</small>
                                {questionProgress[question.questionId]?.accepted ? (
                                    <span className="question-tab-state completed" title="Accepted solution">
                                        <CheckCircle2 size={14} /> Solved
                                    </span>
                                ) : questionProgress[question.questionId]?.attempted ? (
                                    <span className="question-tab-state attempted" title="Attempt submitted">
                                        <Circle size={12} /> Tried
                                    </span>
                                ) : null}
                            </button>
                        );
                    })}
                </div>
            </div>

        </header>
    );
}

export default InterviewHeader;
