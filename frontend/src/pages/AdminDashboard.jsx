import { useEffect, useState } from "react";
import {
    CalendarPlus,
    CheckCircle2,
    Clock3,
    Code2,
    LoaderCircle,
    Plus,
    Sparkles,
    Users,
    XCircle
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import api from "../api/api";
import Sidebar from "../components/dashboard/Sidebar";
import "../styles/dashboard.css";
import "../styles/admin.css";

export default function AdminDashboard() {
    const navigate = useNavigate();
    const [sessions, setSessions] = useState([]);
    const [candidates, setCandidates] = useState([]);
    const [questions, setQuestions] = useState([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [generating, setGenerating] = useState(false);
    const [error, setError] = useState("");
    const [title, setTitle] = useState("");
    const [description, setDescription] = useState("");
    const [durationMinutes, setDurationMinutes] = useState(60);
    const [availableAt, setAvailableAt] = useState("");
    const [scheduledEndAt, setScheduledEndAt] = useState("");
    const [candidateIds, setCandidateIds] = useState([]);
    const [questionIds, setQuestionIds] = useState([]);
    const [questionCategoryFilter, setQuestionCategoryFilter] = useState("ALL");
    const [questionDifficultyFilter, setQuestionDifficultyFilter] = useState("ALL");
    const [analytics, setAnalytics] = useState(null);
    const [attendanceFilter, setAttendanceFilter] = useState("ALL");
    const [searchFilter, setSearchFilter] = useState("");
    const [generation, setGeneration] = useState({ category: "DSA", difficulty: "MEDIUM" });

    const load = async () => {
        try {
            setLoading(true);
            setError("");
            const [sessionResponse, candidateResponse, questionResponse] = await Promise.all([
                api.get("/interviews/admin"),
                api.get("/admin/candidates"),
                api.get("/questions")
            ]);
            const analyticsResponse = await api.get("/admin/analytics");
            setSessions(sessionResponse.data);
            setCandidates(candidateResponse.data);
            setQuestions(questionResponse.data);
            setAnalytics(analyticsResponse.data);
        } catch (err) {
            setError(err.response?.data?.message || "Unable to load admin data.");
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => { load(); }, []);

    const toggle = (value, list, setList) => {
        setList(list.includes(value) ? list.filter((item) => item !== value) : [...list, value]);
    };

    const createSession = async (event) => {
        event.preventDefault();
        const publish = event.nativeEvent.submitter?.value !== "false";
        if (!title.trim() || candidateIds.length === 0 || questionIds.length === 0) {
            setError("Add a title, at least one candidate, and at least one question.");
            return;
        }
        try {
            setSaving(true);
            await api.post("/interviews", {
                title: title.trim(),
                description: description.trim(),
                durationMinutes: Number(durationMinutes),
                candidateIds,
                questionIds,
                availableAt: availableAt || null,
                scheduledEndAt: scheduledEndAt || null,
                publish
            });
            setTitle("");
            setDescription("");
            setCandidateIds([]);
            setQuestionIds([]);
            await load();
        } catch (err) {
            setError(err.response?.data?.message || "Unable to create the interview.");
        } finally {
            setSaving(false);
        }
    };

    const cancelSession = async (id) => {
        if (!window.confirm("Cancel this interview?")) return;
        try {
            await api.patch(`/interviews/${id}/cancel`);
            await load();
        } catch (err) {
            setError(err.response?.data?.message || "Unable to cancel the interview.");
        }
    };

    const editSession = async (session) => {
        const titleValue = window.prompt("Interview title", session.title || "");
        if (titleValue === null) return;
        const durationValue = window.prompt("Duration in minutes", String(session.durationMinutes || 60));
        if (durationValue === null) return;
        const descriptionValue = window.prompt("Interview description", session.description || "");
        if (descriptionValue === null) return;
        const publish = session.published
            || window.confirm("Publish this interview? Select Cancel to keep it as a draft.");
        try {
            await api.patch(`/interviews/${session.id}`, {
                title: titleValue,
                description: descriptionValue,
                durationMinutes: Number(durationValue),
                availableAt: session.availableAt,
                scheduledEndAt: session.scheduledEndAt,
                publish
            });
            await load();
        } catch (err) {
            setError(err.response?.data?.message || "Unable to update the interview.");
        }
    };

    const generateQuestion = async () => {
        try {
            setGenerating(true);
            setError("");
            await api.post("/admin/questions/generate", {
                category: generation.category,
                difficulty: generation.difficulty,
                timeLimitMinutes: 30
            });
            await load();
        } catch (err) {
            if (err.response?.status === 403) {
                setError(
                    "This signed-in account does not have administrator access. Sign in with an account whose backend role is ADMIN."
                );
            } else {
                setError(err.response?.data?.message || "Ollama question generation failed.");
            }
        } finally {
            setGenerating(false);
        }
    };

    const formatDate = (value) => value
        ? new Date(value).toLocaleString([], { dateStyle: "medium", timeStyle: "short" })
        : "No schedule";

    return (
        <div className="dashboard-layout">
            <Sidebar />
            <main className="dashboard-main">
                <section className="dashboard-content admin-content">
                    <div className="dashboard-welcome">
                        <div><h1>Admin Interview Center</h1><p>Create, schedule, and monitor candidate interviews.</p></div>
                        <button className="primary-button" onClick={() => document.getElementById("create-interview")?.scrollIntoView()}>
                            <Plus size={17} /> Create Interview
                        </button>
                    </div>

                    {analytics && (
                        <section className="admin-panel attendance-summary">
                            <div className="panel-heading"><div><h3>Attendance & Performance</h3><p>Real-time candidate outcomes</p></div></div>
                            <div className="attendance-cards">
                                <div><span>Assigned</span><strong>{analytics.totalAssignedCandidates}</strong></div>
                                <div><span>Attended</span><strong>{analytics.attendedCandidates}</strong></div>
                                <div><span>Completed</span><strong>{analytics.completedCandidates}</strong></div>
                                <div><span>Timed out</span><strong>{analytics.timedOutCandidates}</strong></div>
                                <div><span>Never attended</span><strong>{analytics.neverAttendedCandidates}</strong></div>
                            </div>
                            <div className="score-cards">
                                <div><span>Behavior average</span><strong>{analytics.averageBehaviorScore}%</strong></div>
                                <div><span>Code average</span><strong>{analytics.averageCodeScore}%</strong></div>
                                <div><span>Combined average</span><strong>{analytics.averageCombinedScore}%</strong></div>
                            </div>

                            <div className="attendance-toolbar">
                                <input
                                    type="search"
                                    value={searchFilter}
                                    onChange={(event) => setSearchFilter(event.target.value)}
                                    placeholder="Search candidate or interview"
                                />
                                <select value={attendanceFilter} onChange={(event) => setAttendanceFilter(event.target.value)}>
                                    <option value="ALL">All statuses</option>
                                    <option value="Attended">Attended</option>
                                    <option value="Never attended">Never attended</option>
                                    <option value="COMPLETED">Completed</option>
                                    <option value="IN_PROGRESS">In progress</option>
                                    <option value="TIMED_OUT">Timed out</option>
                                    <option value="CANCELLED">Cancelled</option>
                                </select>
                            </div>

                            <div className="attendance-table">
                                <div className="attendance-table-head">
                                    <span>Candidate</span>
                                    <span>Interview</span>
                                    <span>Attendance</span>
                                    <span>Status</span>
                                    <span>Behavior</span>
                                    <span>Code</span>
                                    <span>Combined</span>
                                    <span>Action</span>
                                </div>
                                {analytics.attendance
                                    .filter((row) => attendanceFilter === "ALL"
                                        || row.attendanceStatus === attendanceFilter
                                        || row.interviewStatus === attendanceFilter)
                                    .filter((row) => {
                                        const query = searchFilter.trim().toLowerCase();
                                        return !query
                                            || row.candidateName.toLowerCase().includes(query)
                                            || row.candidateEmail.toLowerCase().includes(query)
                                            || row.interviewTitle.toLowerCase().includes(query);
                                    })
                                    .map((row) => (
                                        <div className="attendance-table-row" key={row.sessionId}>
                                            <div><strong>{row.candidateName}</strong><span>{row.candidateEmail}</span></div>
                                            <strong>{row.interviewTitle}</strong>
                                            <span>{row.attendanceStatus}</span>
                                            <span className={`attendance-status ${row.interviewStatus.toLowerCase()}`}>{row.interviewStatus.replaceAll("_", " ")}</span>
                                            <strong>{row.behavioralScore == null ? "—" : `${row.behavioralScore}%`}</strong>
                                            <strong>{row.codeScore == null ? "—" : `${row.codeScore}%`}</strong>
                                            <strong>{row.combinedScore == null ? "—" : `${row.combinedScore}%`}</strong>
                                            <div>
                                                {(row.interviewStatus === "COMPLETED" || row.interviewStatus === "TIMED_OUT")
                                                    ? <button onClick={() => navigate(`/report/${row.sessionId}?admin=1`)}>View report</button>
                                                    : <span>Unavailable</span>}
                                            </div>
                                        </div>
                                    ))}
                            </div>
                        </section>
                    )}

                    {error && <div className="dashboard-error">{error}</div>}

                    <div className="stats-grid">
                        <div className="admin-stat"><Users size={20} /><span>Registered candidates</span><strong>{candidates.length}</strong></div>
                        <div className="admin-stat"><CalendarPlus size={20} /><span>All interviews</span><strong>{sessions.length}</strong></div>
                        <div className="admin-stat"><Code2 size={20} /><span>Question library</span><strong>{questions.length}</strong></div>
                        <div className="admin-stat"><Clock3 size={20} /><span>In progress</span><strong>{analytics?.inProgressCandidates ?? sessions.filter((s) => s.status === "IN_PROGRESS").length}</strong></div>
                    </div>

                    <div className="admin-grid">
                        <section className="admin-panel" id="create-interview">
                            <div className="panel-heading"><div><h3>Create Interview</h3><p>Assign candidates and questions</p></div></div>
                            <form className="admin-form" onSubmit={createSession}>
                                <label>Interview title<input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Frontend Engineering Assessment" /></label>
                                <label>Description<textarea value={description} onChange={(e) => setDescription(e.target.value)} maxLength={2000} rows={3} placeholder="What should candidates expect from this interview?" /></label>
                                <div className="admin-form-row">
                                    <label>Duration<input type="number" min="5" max="300" value={durationMinutes} onChange={(e) => setDurationMinutes(e.target.value)} /></label>
                                    <label>Available at<input type="datetime-local" value={availableAt} onChange={(e) => setAvailableAt(e.target.value)} /></label>
                                </div>
                                <label>Availability end<input type="datetime-local" value={scheduledEndAt} onChange={(e) => setScheduledEndAt(e.target.value)} /></label>

                                <fieldset>
                                    <legend>Candidates</legend>
                                    <div className="selection-list">
                                        {candidates.map((candidate) => (
                                            <button type="button" key={candidate.id} className={candidateIds.includes(candidate.id) ? "selected" : ""} onClick={() => toggle(candidate.id, candidateIds, setCandidateIds)}>
                                                {candidate.name}
                                            </button>
                                        ))}
                                        {candidates.length === 0 && <span>No registered candidates.</span>}
                                    </div>
                                </fieldset>

                                <fieldset>
                                    <legend>Questions ({questionIds.length} selected, maximum 10)</legend>
                                    <div className="generate-controls">
                                        <select value={questionCategoryFilter} onChange={(e) => setQuestionCategoryFilter(e.target.value)} aria-label="Filter questions by category">
                                            <option value="ALL">All categories</option><option value="DSA">DSA</option><option value="SQL">SQL</option>
                                        </select>
                                        <select value={questionDifficultyFilter} onChange={(e) => setQuestionDifficultyFilter(e.target.value)} aria-label="Filter questions by difficulty">
                                            <option value="ALL">All difficulties</option><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option>
                                        </select>
                                    </div>
                                    <div className="selection-list questions">
                                        {questions.filter((question) =>
                                            (questionCategoryFilter === "ALL" || question.category === questionCategoryFilter)
                                            && (questionDifficultyFilter === "ALL" || question.difficulty === questionDifficultyFilter)
                                        ).map((question) => (
                                            <button type="button" key={question.id} className={questionIds.includes(question.id) ? "selected" : ""} onClick={() => {
                                                if (!questionIds.includes(question.id) && questionIds.length >= 10) {
                                                    setError("An interview can contain at most 10 questions.");
                                                    return;
                                                }
                                                setError("");
                                                toggle(question.id, questionIds, setQuestionIds);
                                            }}>
                                                <b>{question.title}</b><span>{question.category} · {question.difficulty}</span>
                                            </button>
                                        ))}
                                    </div>
                                </fieldset>
                                <div className="admin-form-actions">
                                    <button className="secondary-button" disabled={saving} type="submit" value="false">Save as draft</button>
                                    <button className="primary-button" disabled={saving} type="submit" value="true">{saving ? <LoaderCircle className="spin" size={17}/> : <CalendarPlus size={17}/>} Publish interview</button>
                                </div>
                            </form>
                        </section>

                        <aside className="admin-side">
                            <section className="admin-panel">
                                <div className="panel-heading"><div><h3>AI Question Generation</h3><p>Validated Ollama output</p></div><Sparkles size={18}/></div>
                                <div className="generate-controls">
                                    <select value={generation.category} onChange={(e) => setGeneration({ ...generation, category: e.target.value })}>
                                        <option>DSA</option>
                                    </select>
                                    <select value={generation.difficulty} onChange={(e) => setGeneration({ ...generation, difficulty: e.target.value })}>
                                        <option>EASY</option><option>MEDIUM</option><option>HARD</option>
                                    </select>
                                </div>
                                <button className="secondary-button" disabled={generating} onClick={generateQuestion}>{generating ? <LoaderCircle className="spin" size={16}/> : <Sparkles size={16}/>} Generate Question</button>
                            </section>
                        </aside>
                    </div>

                    <section className="admin-panel session-management">
                        <div className="panel-heading"><div><h3>Interview Sessions</h3><p>Schedule, progress, cancellation, and reports</p></div></div>
                        {loading ? <div className="empty-state">Loading interviews...</div> : sessions.length === 0 ? <div className="empty-state">No interviews created yet.</div> : (
                            <div className="admin-session-table">
                                {sessions.map((session) => (
                                    <article key={session.id}>
                                        <div className="session-name"><CheckCircle2 size={16}/><div><strong>{session.title || "Untitled Interview"}</strong><span>{session.candidateName}</span></div></div>
                                        <span>{session.questions?.length || 0} questions</span>
                                        <span>{formatDate(session.availableAt)}</span>
                                        <b className={`history-status ${session.status.toLowerCase()}`}>{session.status.replaceAll("_", " ")}</b>
                                        <div className="session-actions">
                                            {(session.status === "COMPLETED" || session.status === "TIMED_OUT") && <button onClick={() => navigate(`/report/${session.id}?admin=1`)}>View report</button>}
                                            {["CREATED", "SCHEDULED"].includes(session.status) && (
                                                <>
                                                    <button onClick={() => editSession(session)}>Edit</button>
                                                    <button className="danger" onClick={() => cancelSession(session.id)}><XCircle size={14}/> Cancel</button>
                                                </>
                                            )}
                                        </div>
                                    </article>
                                ))}
                            </div>
                        )}
                    </section>
                </section>
            </main>
        </div>
    );
}
