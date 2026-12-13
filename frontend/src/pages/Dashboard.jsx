import { useEffect, useMemo, useState } from "react";
import { ArrowRight, CalendarDays, CheckCircle2, Clock3, Target } from "lucide-react";
import { useNavigate } from "react-router-dom";
import api from "../api/api";
import { useAuth } from "../auth/AuthContext";
import Sidebar from "../components/dashboard/Sidebar";
import Topbar from "../components/dashboard/Topbar";
import "../styles/dashboard.css";

export default function Dashboard() {
    const navigate = useNavigate();
    const { role } = useAuth();
    const [sessions, setSessions] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        if (role === "ADMIN") {
            navigate("/admin", { replace: true });
            return;
        }
        api.get("/interviews")
            .then((response) => setSessions(response.data))
            .catch((err) => setError(err.response?.data?.message || "Unable to load your interviews."))
            .finally(() => setLoading(false));
    }, [role, navigate]);

    const counts = useMemo(() => ({
        assigned: sessions.length,
        scheduled: sessions.filter((item) => item.status === "SCHEDULED" || item.status === "CREATED").length,
        active: sessions.filter((item) => item.status === "IN_PROGRESS").length,
        completed: sessions.filter((item) => item.status === "COMPLETED" || item.status === "TIMED_OUT").length
    }), [sessions]);

    const upcoming = [...sessions]
        .filter((item) => item.status === "CREATED" || item.status === "SCHEDULED")
        .sort((a, b) => new Date(a.availableAt || a.createdAt) - new Date(b.availableAt || b.createdAt))[0];

    const recent = [...sessions]
        .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
        .slice(0, 5);

    const openSession = (session) => {
        navigate(`/interview/${session.id}`);
    };

    const formatDate = (value) => value
        ? new Date(value).toLocaleString([], { dateStyle: "medium", timeStyle: "short" })
        : "Available immediately";

    return (
        <div className="dashboard-layout">
            <Sidebar />
            <main className="dashboard-main">
                <Topbar />
                <section className="dashboard-content">
                    <div className="dashboard-welcome">
                        <div>
                            <h1>Your Interview Overview</h1>
                            <p>View assigned interviews and your recent performance.</p>
                        </div>
                    </div>

                    {error && <div className="dashboard-error">{error}</div>}

                    <div className="stats-grid">
                        <div className="stat-card"><div className="stat-card-top"><span>Assigned</span><div className="stat-icon"><Target size={20}/></div></div><h2>{loading ? "…" : counts.assigned}</h2><p>All assigned interviews</p></div>
                        <div className="stat-card"><div className="stat-card-top"><span>Scheduled</span><div className="stat-icon"><CalendarDays size={20}/></div></div><h2>{loading ? "…" : counts.scheduled}</h2><p>Ready or upcoming</p></div>
                        <div className="stat-card"><div className="stat-card-top"><span>In progress</span><div className="stat-icon"><Clock3 size={20}/></div></div><h2>{loading ? "…" : counts.active}</h2><p>Currently active</p></div>
                        <div className="stat-card"><div className="stat-card-top"><span>Completed</span><div className="stat-icon"><CheckCircle2 size={20}/></div></div><h2>{loading ? "…" : counts.completed}</h2><p>Reports available</p></div>
                    </div>

                    <div className="dashboard-panels">
                        <section className="dashboard-panel">
                            <div className="panel-heading"><div><h3>Upcoming Interview</h3><p>Your next assigned session</p></div></div>
                            {loading ? <div className="empty-state">Loading...</div> : !upcoming ? (
                                <div className="empty-state"><CalendarDays size={28}/><h3>No upcoming interviews</h3><p>Your administrator will assign sessions here.</p></div>
                            ) : (
                                <button className="upcoming-card" onClick={() => openSession(upcoming)}>
                                    <div><span>Scheduled</span><h3>{upcoming.title || "Interview"}</h3><p>{formatDate(upcoming.availableAt)}</p></div>
                                    <div className="upcoming-action"><span>{upcoming.status.replace("_", " ")}</span><ArrowRight size={18}/></div>
                                </button>
                            )}
                        </section>

                        <section className="dashboard-panel">
                            <div className="panel-heading"><div><h3>Recent Interviews</h3><p>Your latest assignments</p></div><button className="text-button" onClick={() => navigate("/history")}>View all <ArrowRight size={15}/></button></div>
                            {loading ? <div className="empty-state">Loading...</div> : recent.length === 0 ? (
                                <div className="empty-state">No interview activity yet.</div>
                            ) : (
                                <div className="recent-interviews-list">
                                    {recent.map((session) => (
                                        <button key={session.id} className="recent-interview-item" onClick={() => openSession(session)}>
                                            <div className="recent-interview-icon"><Target size={18}/></div>
                                            <div className="recent-interview-info"><strong>{session.title || "Interview"}</strong><span>{formatDate(session.availableAt || session.createdAt)}</span></div>
                                            <span className={`recent-status ${session.status.toLowerCase()}`}>{session.status.replace("_", " ")}</span>
                                            <ArrowRight size={16}/>
                                        </button>
                                    ))}
                                </div>
                            )}
                        </section>
                    </div>
                </section>
            </main>
        </div>
    );
}
