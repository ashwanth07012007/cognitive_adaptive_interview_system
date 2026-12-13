import { useEffect, useState } from "react";
import { ArrowLeft, ArrowRight, CalendarDays, LoaderCircle } from "lucide-react";
import { useNavigate } from "react-router-dom";
import api from "../api/api";
import Sidebar from "../components/dashboard/Sidebar";
import "../styles/report.css";
import "../styles/dashboard.css";

export default function InterviewHistory() {
    const navigate = useNavigate();
    const [sessions, setSessions] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        api.get("/interviews")
            .then((response) => setSessions(response.data))
            .catch((err) => setError(err.response?.data?.message || "Unable to load assigned interviews."))
            .finally(() => setLoading(false));
    }, []);

    const open = (session) => {
        navigate(`/interview/${session.id}`);
    };

    return (
        <div className="dashboard-layout">
            <Sidebar />
            <main className="dashboard-main">
                <div className="history-page">
                    <button className="report-back" onClick={() => navigate("/dashboard")}><ArrowLeft size={16}/> Overview</button>
                    <header className="history-header"><div><span>Assigned sessions</span><h1>My Interviews</h1></div></header>
                    {loading ? <div className="history-loading"><LoaderCircle className="spin"/> Loading interviews...</div>
                        : error ? <div className="history-empty">{error}</div>
                        : sessions.length === 0 ? <div className="history-empty"><CalendarDays size={28}/><p>No interviews have been assigned.</p></div>
                        : <div className="history-list">
                            {sessions.map((session) => (
                                <button key={session.id} onClick={() => open(session)}>
                                    <div className="history-icon"><CalendarDays size={19}/></div>
                                    <div><strong>{session.title || "Interview"}</strong><span>{session.availableAt ? new Date(session.availableAt).toLocaleString() : "Available when opened"}</span></div>
                                    <b className={`history-status ${session.status.toLowerCase()}`}>{session.status.replaceAll("_", " ")}</b>
                                    <ArrowRight size={17}/>
                                </button>
                            ))}
                        </div>}
                </div>
            </main>
        </div>
    );
}
