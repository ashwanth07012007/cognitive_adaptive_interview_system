
import {
    LayoutDashboard,
    CalendarDays,
    History,
    BrainCircuit,
    LogOut,
    BarChart3,
    Settings,
    Users,
    ClipboardCheck
} from "lucide-react";

import { NavLink } from "react-router-dom";
import { useAuth } from "../../auth/AuthContext";

export default function Sidebar() {
    const { logout, role } = useAuth();
    const candidateLinks = [
        { name: "Overview", path: "/dashboard", icon: LayoutDashboard },
        { name: "My Interviews", path: "/history", icon: CalendarDays },
        { name: "My Performance", path: "/performance", icon: BarChart3 },
        { name: "Profile", path: "/profile", icon: Settings }
    ];
    const adminLinks = [
        { name: "Admin Overview", path: "/admin", icon: LayoutDashboard },
        { name: "Interview Management", path: "/admin/interviews", icon: CalendarDays },
        { name: "Candidates", path: "/admin/candidates", icon: Users },
        { name: "Attendance", path: "/admin/attendance", icon: ClipboardCheck },
        { name: "Performance Reports", path: "/admin/reports", icon: BarChart3 },
        { name: "Settings", path: "/profile", icon: Settings }
    ];
    const links = role === "ADMIN" ? adminLinks : candidateLinks;

    return (
        <aside className="dashboard-sidebar">

            <div className="sidebar-brand">
                <BrainCircuit size={27} />
                <span>Cognitive AI</span>
            </div>

            <div className="sidebar-section-label">
                WORKSPACE
            </div>

            <nav className="sidebar-nav">
                {links.map((link) => {
                    const Icon = link.icon;

                    return (
                        <NavLink
                            key={link.path}
                            to={link.path}
                            end={link.path === "/dashboard"}
                            className={({ isActive }) =>
                                `sidebar-link ${isActive ? "active" : ""}`
                            }
                        >
                            <Icon size={19} />
                            <span>{link.name}</span>
                        </NavLink>
                    );
                })}
            </nav>

            <div className="sidebar-bottom">
                <button onClick={logout} className="sidebar-logout">
                    <LogOut size={18} />
                    Logout
                </button>
            </div>

        </aside>
    );
}
