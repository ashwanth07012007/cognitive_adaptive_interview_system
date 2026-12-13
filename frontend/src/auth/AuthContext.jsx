
import {
    createContext,
    useContext,
    useEffect,
    useState
} from "react";

import api from "../api/api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {

    const [token, setToken] = useState(
        () => localStorage.getItem("accessToken")
    );
    const [role, setRole] = useState(
        () => localStorage.getItem("accessRole")
    );

    const isAuthenticated = Boolean(token);

    const login = async (credentials) => {
        const response = await api.post(
            "/auth/login",
            credentials
        );

        const receivedToken = response.data.token;

        localStorage.setItem("accessToken", receivedToken);
        localStorage.setItem("accessRole", response.data.role);
        setToken(receivedToken);
        setRole(response.data.role);

        return response.data;
    };

    const register = async (details) => {
        const response = await api.post("/auth/register", details);
        return response.data;
    };

    const logout = () => {
        localStorage.removeItem("accessToken");
        localStorage.removeItem("accessRole");
        setToken(null);
        setRole(null);
    };

    useEffect(() => {
        const handleUnauthorized = () => {
            logout();
        };

        window.addEventListener(
            "auth:unauthorized",
            handleUnauthorized
        );

        return () => {
            window.removeEventListener(
                "auth:unauthorized",
                handleUnauthorized
            );
        };
    }, []);

    return (
        <AuthContext.Provider
            value={{
                token,
                role,
                isAuthenticated,
                login,
                register,
                logout
            }}
        >
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    return useContext(AuthContext);
}
