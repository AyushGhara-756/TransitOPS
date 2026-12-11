"use client";

import {
  createContext,
  useContext,
  useEffect,
  useState,
  useCallback,
  type ReactNode,
} from "react";
import { useRouter, usePathname } from "next/navigation";
import { API_ENDPOINTS, apiFetch, apiFetchWithResponse } from "@/lib/api";
import type { SessionUser } from "@/lib/types";
import {
  getAccessToken,
  getRefreshToken,
  getStoredUser,
  setTokens,
  setStoredUser,
  clearTokens,
  extractTokensFromHeaders,
} from "@/lib/token";

interface AuthContextValue {
  user: SessionUser | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<SessionUser>;
  register: (
    name: string,
    email: string,
    password: string,
    companyCode: string
  ) => Promise<SessionUser>;
  registerCompany: (
    companyName: string,
    name: string,
    email: string,
    password: string
  ) => Promise<SessionUser>;
  refreshUser: () => Promise<SessionUser | null>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

const PUBLIC_ROUTES = ["/", "/login", "/signup", "/forgot-password", "/reset-password"];

export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const [user, setUser] = useState<SessionUser | null>(() => getStoredUser());
  const [loading, setLoading] = useState(!PUBLIC_ROUTES.includes(pathname));

  useEffect(() => {
    if (PUBLIC_ROUTES.includes(pathname)) {
      return;
    }
    const token = getAccessToken();

    if (!token) {
      Promise.resolve().then(() => {
        setUser(null);
        setLoading(false);
        router.replace("/login");
      });
      return;
    }

    let cancelled = false;
    apiFetch<SessionUser>(API_ENDPOINTS.auth.me)
      .then((data) => {
        if (!cancelled && data) {
          setUser(data);
          setStoredUser(data);
        }
      })
      .catch(() => {
        if (!cancelled) {
          clearTokens();
          setUser(null);
          router.replace("/login");
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [pathname, router]);

  const applyAuthResponse = useCallback(
    (res: { data: SessionUser; headers: Headers }) => {
      const { accessToken, refreshToken } = extractTokensFromHeaders(res.headers);
      if (accessToken) {
        setTokens(accessToken, refreshToken);
      } else if ((res.data as unknown as { token?: string })?.token) {
        setTokens((res.data as unknown as { token: string }).token, null);
      }
      const returnedUser = res.data;
      setStoredUser(returnedUser);
      setUser(returnedUser);
      router.replace("/dashboard");
      return returnedUser;
    },
    [router]
  );

  const login = useCallback(
    async (email: string, password: string): Promise<SessionUser> => {
      const res = await apiFetchWithResponse<SessionUser>(API_ENDPOINTS.auth.login, {
        method: "POST",
        body: JSON.stringify({
          email: email.trim(),
          password,
        }),
      });
      return applyAuthResponse(res);
    },
    [applyAuthResponse]
  );

  const registerUser = useCallback(
    async (
      name: string,
      email: string,
      password: string,
      companyCode: string
    ): Promise<SessionUser> => {
      const res = await apiFetchWithResponse<SessionUser>(API_ENDPOINTS.auth.register, {
        method: "POST",
        body: JSON.stringify({
          name: name.trim(),
          email: email.trim(),
          password,
          companyCode: companyCode.trim().toUpperCase(),
        }),
      });
      return applyAuthResponse(res);
    },
    [applyAuthResponse]
  );

  const registerCompany = useCallback(
    async (
      companyName: string,
      name: string,
      email: string,
      password: string
    ): Promise<SessionUser> => {
      const res = await apiFetchWithResponse<SessionUser>(
        API_ENDPOINTS.auth.registerCompany,
        {
          method: "POST",
          body: JSON.stringify({
            companyName: companyName.trim(),
            name: name.trim(),
            email: email.trim(),
            password,
          }),
        }
      );
      return applyAuthResponse(res);
    },
    [applyAuthResponse]
  );

  const refreshUser = useCallback(async (): Promise<SessionUser | null> => {
    try {
      const fresh = await apiFetch<SessionUser>(API_ENDPOINTS.auth.me);
      setUser(fresh);
      setStoredUser(fresh);
      return fresh;
    } catch {
      return null;
    }
  }, []);

  const logout = useCallback(async () => {
    const refreshToken = getRefreshToken();
    try {
      await apiFetch(API_ENDPOINTS.auth.logout, {
        method: "POST",
        headers: refreshToken ? { Refresh_Token: refreshToken } : undefined,
        body: refreshToken ? JSON.stringify({ refreshToken }) : undefined,
      }).catch(() => {});
    } finally {
      clearTokens();
      setUser(null);
      router.replace("/login");
    }
  }, [router]);

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        register: registerUser,
        registerCompany,
        refreshUser,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within an AuthProvider");
  return ctx;
}
