
import { useCallback, useEffect, useRef, useState } from "react";
import api from "../api/api";
import { ArrowLeft, CheckCircle2, Clock3 } from "lucide-react";
import "../styles/interview-workspace.css";
import ProblemPanel from "../components/interview/ProblemPanel";
import InterviewHeader from "../components/interview/InterviewHeader";
import { useNavigate, useParams } from "react-router-dom";
import CodeEditor from "../components/interview/CodeEditor";

function InterviewWorkspace() {
    const { id } = useParams();
    const navigate = useNavigate();
    const [session, setSession] = useState(null);
    const [loading, setLoading] = useState(true);
    const [starting, setStarting] = useState(false);
    const [error, setError] = useState("");
    const [ending, setEnding] = useState(false);
    const [selectedQuestionId, setSelectedQuestionId] = useState(null);
    const [codeByQuestion, setCodeByQuestion] = useState({});
    const [questionProgress, setQuestionProgress] = useState({});
    const [adaptiveMode, setAdaptiveMode] = useState("TESTING");
    const adaptiveReadyRef = useRef(false);
    const [coachingHint, setCoachingHint] = useState(null);
    const [hintLoading, setHintLoading] = useState(false);
    const [hintError, setHintError] = useState("");
    const [hintLimitReached, setHintLimitReached] = useState(false);
    const [executionLoading, setExecutionLoading] = useState(false);
    const [executionResult, setExecutionResult] = useState(null);
    const [executionError, setExecutionError] = useState("");
    const [adaptiveScore, setAdaptiveScore] = useState(null);

    const selectedQuestion = session?.questions?.find(
        (question) => question.questionId === selectedQuestionId
    );
    const now = new Date();
    const availableAt = session?.availableAt ? new Date(session.availableAt) : null;
    const scheduledEndAt = session?.scheduledEndAt ? new Date(session.scheduledEndAt) : null;
    const startsInFuture = availableAt && now < availableAt;
    const availabilityExpired = scheduledEndAt && now > scheduledEndAt;
    const canStart = ["CREATED", "SCHEDULED"].includes(session?.status)
        && !startsInFuture
        && !availabilityExpired;


    const loadSession = async () => {
        try {
            setError("");
            const response = await api.get(`/interviews/${id}`);
            setSession(response.data);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load this interview session."
            );
        } finally {
            setLoading(false);
        }
    };

    const handleRunCode = async () => {
        window.dispatchEvent(new Event("interview:activity"));
        if (
            !session?.id ||
            !selectedQuestion?.sessionQuestionId
        ) {
            return;
        }

        const sourceCode = getQuestionCode(selectedQuestion, codeByQuestion);

        try {
            setExecutionLoading(true);
            setExecutionError("");
            setExecutionResult(null);

            const response = await api.post(
                `/interviews/${session.id}/questions/${selectedQuestion.sessionQuestionId}/execute`,
                {
                    sourceCode
                }
            );

            setExecutionResult(response.data);
            setQuestionProgress((previous) => ({
                ...previous,
                [selectedQuestion.questionId]: {
                    attempted: true,
                    accepted: response.data.status === "ACCEPTED"
                        || previous[selectedQuestion.questionId]?.accepted === true,
                    attemptCount: (previous[selectedQuestion.questionId]?.attemptCount ?? 0) + 1
                }
            }));
            try {
                const adaptiveResponse = await api.post(
                    `/interviews/${session.id}/questions/${selectedQuestion.sessionQuestionId}/adaptive-score`
                );
                setAdaptiveScore(adaptiveResponse.data);
                setAdaptiveMode(adaptiveResponse.data.currentMode);
            } catch (adaptiveError) {
                setError(
                    adaptiveError.response?.data?.message ||
                    "Unable to refresh adaptive interview status."
                );
            }

        } catch (err) {
            setExecutionError(
                err.response?.data?.message ||
                "Unable to execute your code."
            );
        } finally {
            setExecutionLoading(false);
        }
    };

    useEffect(() => {
        loadSession();
    }, [id]);

    useEffect(() => {
        if (session?.status !== "IN_PROGRESS" || !session.expiresAt) return;
        const timer = setInterval(() => {
            if (new Date(session.expiresAt).getTime() <= Date.now()) {
                loadSession();
            }
        }, 5000);
        return () => clearInterval(timer);
    }, [session?.status, session?.expiresAt, id]);

    useEffect(() => {
        setCoachingHint(null);
        setHintError("");
        setHintLoading(false);
        setHintLimitReached(false);
        setExecutionResult(null);
        setExecutionError("");
    }, [selectedQuestion?.sessionQuestionId]);

    useEffect(() => {
        if (session?.status !== "IN_PROGRESS") return;

        const handleBeforeUnload = (event) => {
            event.preventDefault();
            event.returnValue = "";
        };

        const handlePopState = () => {
            if (!window.confirm("Leave this active interview? Unsaved progress may be lost.")) {
                window.history.pushState(null, "", window.location.href);
            }
        };

        window.addEventListener("beforeunload", handleBeforeUnload);
        window.history.pushState(null, "", window.location.href);
        window.addEventListener("popstate", handlePopState);

        return () => {
            window.removeEventListener("beforeunload", handleBeforeUnload);
            window.removeEventListener("popstate", handlePopState);
        };
    }, [session?.status]);

    useEffect(() => {
        if (
            session?.status !== "IN_PROGRESS" ||
            !session.id ||
            !selectedQuestion?.sessionQuestionId
        ) {
            return;
        }

        let cancelled = false;

        adaptiveReadyRef.current = false;
        setAdaptiveMode("TESTING");

        const initializeAdaptiveState = async () => {
            try {
                const response = await api.post(
                    `/interviews/${session.id}/questions/${selectedQuestion.sessionQuestionId}/adaptive-state`
                );

                if (!cancelled) {
                    setAdaptiveMode(response.data.currentMode);
                    setAdaptiveScore(response.data);
                    adaptiveReadyRef.current = true;
                }
            } catch (err) {
                if (!cancelled) {
                    setError(
                        err.response?.data?.message ||
                        "Unable to initialize adaptive interview state."
                    );
                }
            }
        };

        initializeAdaptiveState();

        return () => {
            cancelled = true;
            adaptiveReadyRef.current = false;
        };
    }, [
        session?.id,
        session?.status,
        selectedQuestion?.sessionQuestionId
    ]);


    const handleMetricsFlushed = useCallback(async () => {
        if (
            !session?.id ||
            !selectedQuestion?.sessionQuestionId ||
            !adaptiveReadyRef.current
        ) {
            return;
        }

        try {
            const response = await api.post(
                `/interviews/${session.id}/questions/${selectedQuestion.sessionQuestionId}/adaptive-score`
            );

            setAdaptiveMode(response.data.currentMode);
            setAdaptiveScore(response.data);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to calculate adaptive score."
            );
        }
    }, [session?.id, selectedQuestion?.sessionQuestionId]);


    const handleRequestHint = async () => {
        window.dispatchEvent(new Event("interview:activity"));
        if (
            !session?.id ||
            !selectedQuestion?.sessionQuestionId ||
            adaptiveMode !== "COACHING"
        ) {
            return;
        }

        try {
            setHintLoading(true);
            setHintError("");

            const response = await api.post(
                `/interviews/${session.id}/questions/${selectedQuestion.sessionQuestionId}/hint`,
                { currentCode: getQuestionCode(selectedQuestion, codeByQuestion) }
            );

            setCoachingHint(response.data);
            setAdaptiveMode(response.data.currentMode);
            setHintError("");
            setHintLimitReached(response.data.hintLevel >= 3);
        } catch (err) {
            const message =
                err.response?.data?.message ||
                err.response?.data?.detail ||
                err.response?.data?.title ||
                "Unable to retrieve a coaching hint.";
            setHintError(message);
            setHintLimitReached(message.toLowerCase().includes("three available hints"));
        } finally {
            setHintLoading(false);
        }
    };

    useEffect(() => {
        if (session?.questions?.length > 0) {
            setSelectedQuestionId((currentId) => {
                const stillExists = session.questions.some(
                    (question) => question.questionId === currentId
                );

                return stillExists
                    ? currentId
                    : session.questions[0].questionId;
            });
        }
    }, [session]);

    const handleStartInterview = async () => {
        try {
            setStarting(true);
            setError("");

            await api.patch(`/interviews/${id}/start`);

            // Fetch the updated session status from the backend.
            await loadSession();
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to start the interview."
            );
        } finally {
            setStarting(false);
        }
    };

    const handleCodeChange = (questionId, newCode) => {
        setCodeByQuestion((previous) => ({
            ...previous,
            [questionId]: newCode
        }));
    };


    const handleEndInterview = async () => {
        const confirmed = window.confirm(
            "Are you sure you want to end this interview?"
        );

        if (!confirmed) return;

        try {
            setEnding(true);
            setError("");

            await api.patch(`/interviews/${id}/complete`);

            await loadSession();
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to complete the interview."
            );
        } finally {
            setEnding(false);
        }
    };

    if (loading) {
        return <div className="workspace-message">Loading interview...</div>;
    }

    if (error && !session) {
        return <div className="workspace-message error">{error}</div>;
    }

    if (!session) {
        return <div className="workspace-message">Session not found.</div>;
    }

    
    if (session.status === "COMPLETED" || session.status === "TIMED_OUT") {
        const timedOut = session.status === "TIMED_OUT";
        return (
            <div className={`completion-page ${timedOut ? "timed-out" : "completed"}`}>
                <div className={`completion-card ${timedOut ? "timed-out" : "completed"}`}>
                    <div className="completion-icon">
                        {timedOut ? <Clock3 size={34} /> : <CheckCircle2 size={36} />}
                    </div>

                    <span className="workspace-eyebrow">
                        COGNITIVE INTERVIEWER
                    </span>

                    <h1>{timedOut ? "Interview time expired" : "Interview completed"}</h1>
                    {session.title && <p className="completion-session-title">{session.title}</p>}

                    <p>
                        {timedOut
                            ? "Your available time has ended. Your saved work and attempts are included in the report."
                            : "This interview is complete. Your saved work and attempts are included in the report."}
                    </p>

                    <div className="completion-details">
                        <span className="completion-status">{session.status.replace("_", " ")}</span>
                        <strong>{session.questions.length} questions</strong>
                    </div>

                    <button
                        className="completion-dashboard-button"
                        onClick={() => navigate(`/report/${id}`, { replace: true })}
                    >
                        View Performance Report
                    </button>

                </div>
            </div>
        );
    }


    if (session.status === "CREATED" || session.status === "SCHEDULED") {
        const categories = [...new Set(session.questions.map((question) => question.category))];
        const difficulties = [...new Set(session.questions.map((question) => question.difficulty))];
        return (
            <div className="workspace-container">
                <button className="workspace-back-button" onClick={() => navigate("/history")}>
                    <ArrowLeft size={16} /> My Interviews
                </button>
                <div className="pre-interview-card">
                    <span className="workspace-eyebrow">
                        COGNITIVE INTERVIEWER
                    </span>

                    <h1>{session.title || "Interview details"}</h1>

                    <p>
                        {session.description || "Review your assigned interview details before starting."}
                        {" "}Your answers and behavioral activity are saved as you work.
                    </p>

                    <div className="session-details">
                        <div>
                            <span>Questions</span>
                            <strong>{session.questions.length}</strong>
                        </div>

                        <div>
                            <span>Duration</span>
                            <strong>{session.durationMinutes} minutes</strong>
                        </div>
                        <div>
                            <span>Scheduled</span>
                            <strong>{availableAt ? availableAt.toLocaleString() : "Available immediately"}</strong>
                        </div>
                        <div>
                            <span>Available until</span>
                            <strong>{scheduledEndAt ? scheduledEndAt.toLocaleString() : "No end time"}</strong>
                        </div>
                        <div>
                            <span>Categories</span>
                            <strong>{categories.join(", ") || "—"}</strong>
                        </div>
                        <div>
                            <span>Difficulty</span>
                            <strong>{difficulties.join(", ") || "—"}</strong>
                        </div>
                        <div>
                            <span>Interview status</span>
                            <strong>{session.status}</strong>
                        </div>
                    </div>

                    {startsInFuture && (
                        <p className="availability-notice">
                            This interview will be available from {availableAt.toLocaleString()}.
                        </p>
                    )}
                    {availabilityExpired && (
                        <p className="availability-notice expired">
                            The availability window for this interview has ended.
                        </p>
                    )}

                    <h3>Question overview</h3>

                    <div className="preview-question-list">
                        {session.questions.map((question) => (
                            <div
                                className="preview-question"
                                key={question.questionId}
                            >
                                <span className="question-order">
                                    {question.sequenceOrder}
                                </span>

                                <div>
                                    <strong>{question.title}</strong>
                                    <p>
                                        {question.category} ·{" "}
                                        {question.difficulty}
                                    </p>
                                </div>
                            </div>
                        ))}
                    </div>

                    {error && (
                        <p className="workspace-error">{error}</p>
                    )}

                    <button
                        className="start-interview-button"
                        onClick={handleStartInterview}
                        disabled={starting || !canStart}
                    >
                        {starting ? "Starting..." : startsInFuture
                            ? "Not available yet"
                            : availabilityExpired
                                ? "Availability ended"
                                : "Start Interview"}
                    </button>
                </div>
            </div>
        );
    }

    if (session.status === "CANCELLED") {
        return (
            <div className="completion-page">
                <div className="completion-card">
                    <span className="workspace-eyebrow">INTERVIEW STATUS</span>
                    <h1>Interview cancelled</h1>
                    <p>This interview is no longer available. Contact your administrator if you believe this is an error.</p>
                    <button className="completion-dashboard-button" onClick={() => navigate("/history")}>
                        Back to My Interviews
                    </button>
                </div>
            </div>
        );
    }

    
        
        if (session.status === "IN_PROGRESS") {
            return (
                <div className="workspace-container">

                    <InterviewHeader
                        startedAt={session.startedAt}
                        questions={session.questions}
                        selectedQuestionId={selectedQuestionId}
                        questionProgress={questionProgress}
                        onSelectQuestion={setSelectedQuestionId}
                        onEndInterview={handleEndInterview}
                        ending={ending}
                        expiresAt={session.expiresAt}
                        adaptiveMode={adaptiveMode}
                        adaptiveScore={adaptiveScore}
                    />

                    <div className="workspace-main-content">

                        <ProblemPanel
                            question={selectedQuestion}
                            adaptiveMode={adaptiveMode}
                            coachingHint={coachingHint}
                            hintLoading={hintLoading}
                            hintError={hintError}
                            hintLimitReached={hintLimitReached}
                            onRequestHint={handleRequestHint}
                        />

                        <CodeEditor
                            key={selectedQuestion?.sessionQuestionId}
                            language={
                                selectedQuestion?.category === "SQL"
                                    ? "sql"
                                    : "java"
                            }
                            code={
                                selectedQuestion
                                    ? getQuestionCode(selectedQuestion, codeByQuestion)
                                    : ""
                            }
                            onCodeChange={(newCode) => {
                                if (selectedQuestion) {
                                    handleCodeChange(
                                        selectedQuestion.questionId,
                                        newCode
                                    );
                                }
                            }}
                            sessionId={session.id}
                            sessionQuestionId={selectedQuestion?.sessionQuestionId}
                            onMetricsFlushed={handleMetricsFlushed}
                            onRunCode={handleRunCode}
                            executionLoading={executionLoading}
                            executionResult={executionResult}
                            executionError={executionError}
                            canExecute={true}
                        />

                    </div>

                    {error && (
                        <p className="workspace-error">{error}</p>
                    )}

                </div>
            );
        }



    return (
        <div className="workspace-message">
            <h2>Interview unavailable</h2>
            <p>This interview is in an unsupported state. Return to your interview list or contact your administrator.</p>
            <button className="workspace-back-button" onClick={() => navigate("/history")}>
                <ArrowLeft size={16} /> My Interviews
            </button>
        </div>
    );
}

function hasCode(value) {
    return typeof value === "string" && value.trim().length > 0;
}

function getInitialCode(question) {
    if (question.category === "SQL") {
        return "-- Write your SQL query here\n";
    }

    return `import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        // Read input here
    }
}
`;
}

function getQuestionCode(question, codeByQuestion) {
    const edited = codeByQuestion[question.questionId];
    if (hasCode(edited)) {
        return edited;
    }
    if (hasCode(question.starterCode)) {
        return question.starterCode;
    }
    return getInitialCode(question);
}

export default InterviewWorkspace;
