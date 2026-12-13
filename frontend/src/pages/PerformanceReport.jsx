import { useEffect, useState } from "react";
import { ArrowLeft, CheckCircle2, CircleAlert, Clock3, Code2, ListChecks, Target, TriangleAlert } from "lucide-react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import api from "../api/api";
import "../styles/report.css";

export default function PerformanceReport() {
    const { id } = useParams();
    const navigate = useNavigate();
    const [report, setReport] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [searchParams] = useSearchParams();
    const isAdmin = searchParams.get("admin") === "1";

    useEffect(() => {
        api.get(isAdmin ? `/interviews/${id}/admin-report` : `/interviews/${id}/report`)
            .then((response) => setReport(response.data))
            .catch((err) => setError(err.response?.data?.message || "Unable to load this performance report."))
            .finally(() => setLoading(false));
    }, [id, isAdmin]);

    if (loading) return <div className="report-state">Loading performance report...</div>;
    if (error) return (
        <div className="report-state">
            <TriangleAlert size={28} />
            <p>{error}</p>
            <button onClick={() => navigate("/dashboard")}>Back to Dashboard</button>
        </div>
    );

    return (
        <div className="report-page">
            <button className="report-back" onClick={() => navigate("/dashboard")}><ArrowLeft size={16} /> Dashboard</button>
            <header className="report-header">
                <div>
                    <span>Interview performance report</span>
                    <h1>Interview Performance</h1>
                    <p>{report.summary}</p>
                </div>
                <div className="report-score"><strong>{Math.round(report.combinedPercentage)}%</strong><span>Combined score</span></div>
            </header>

            <section className="report-metrics">
                <article><Target size={20} /><span>Behavior</span><strong>{report.overallBehaviorPercentage}%</strong></article>
                <article><Code2 size={20} /><span>Code</span><strong>{report.overallCodePercentage}%</strong></article>
                <article><Clock3 size={20} /><span>Avg. execution</span><strong>{report.averageExecutionTimeMs} ms</strong></article>
                <article><ListChecks size={20} /><span>Questions completed / accepted</span><strong>{report.questionsCompleted} / {report.questionsAccepted}</strong></article>
                <article><CircleAlert size={20} /><span>Execution errors / timeouts</span><strong>{report.executionErrors} / {report.timeouts}</strong></article>
                <article><CheckCircle2 size={20} /><span>Hints / attempts</span><strong>{report.totalHints} / {report.totalAttempts}</strong></article>
            </section>

            <div className="report-grid">
                <section className="report-panel">
                    <h2>Question results</h2>
                    {report.questions.length === 0 && <p>No question results were recorded.</p>}
                    {report.questions.map((question) => (
                        <article className="question-report" key={question.questionId}>
                            <div className="question-report-heading">
                                <div><span>Q{question.sequenceOrder}</span><h3>{question.title}</h3></div>
                                <strong>{Math.round(question.codePercentage)}%</strong>
                            </div>
                            <div className="question-report-stats">
                                <span>Tests: <b>{question.bestPassedTestCases}/{question.bestTotalTestCases}</b></span>
                                <span>Behavior: <b>{question.behaviorPercentage}%</b></span>
                                <span>Attempts: <b>{question.attemptCount}</b></span>
                                <span>Accepted attempts: <b>{question.acceptedAttempts}</b></span>
                                <span>Unsuccessful attempts: <b>{question.unsuccessfulAttempts}</b></span>
                                <span>Longest pause: <b>{question.longestPauseMs} ms</b></span>
                                <span>Hints: <b>{question.hintRequests}</b></span>
                                <span>Mode: <b>{question.currentAdaptiveMode}</b></span>
                            </div>
                            {question.attempts.map((attempt) => (
                                <div className="attempt-row" key={attempt.id}>
                                    <span className={`attempt-status ${attempt.status.toLowerCase()}`}>{attempt.status.replaceAll("_", " ")}</span>
                                    <span>{attempt.passedTestCases}/{attempt.totalTestCases} passed</span>
                                    <span>{attempt.executionTimeMs} ms</span>
                                    <time>{new Date(attempt.attemptedAt).toLocaleString()}</time>
                                </div>
                            ))}
                        </article>
                    ))}
                </section>

                <aside className="report-side">
                    <section className="report-panel">
                        <h2>Strengths</h2>
                        {report.strengths.map((item) => <p className="report-positive" key={item}><CheckCircle2 size={15} /> {item}</p>)}
                    </section>
                    <section className="report-panel">
                        <h2>Areas to improve</h2>
                        {report.areasForImprovement.map((item) => <p className="report-improve" key={item}><TriangleAlert size={15} /> {item}</p>)}
                    </section>
                    <section className="report-panel">
                        <h2>Adaptive transitions</h2>
                        <p className="coaching-activity">
                            Coaching or recovery transitions: <strong>{report.coachingTransitions}</strong>
                        </p>
                        {report.adaptiveTransitions.length === 0
                            ? <p>No mode transitions were recorded.</p>
                            : report.adaptiveTransitions.map((transition, index) => (
                                <div className="transition-row" key={index}>
                                    <span>Q{transition.sequenceOrder}</span>
                                    <b>{transition.fromMode}</b>
                                    <span>→</span>
                                    <b>{transition.toMode}</b>
                                    <small>{transition.struggleScore} struggle</small>
                                    <time>{new Date(transition.transitionedAt).toLocaleString()}</time>
                                </div>
                            ))}
                    </section>
                    <section className="report-panel formula-panel">
                        <h2>Scoring formula</h2>
                        <p>{report.scoringFormula}</p>
                    </section>
                </aside>
            </div>
        </div>
    );
}
