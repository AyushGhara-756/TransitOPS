import {
  clearTokens,
  extractTokensFromHeaders,
  getAccessToken,
  getRefreshToken,
  setTokens,
} from "./token";

// The only place in the frontend that reads the backend base URL.
// Set NEXT_PUBLIC_BACKEND_URL in the environment (e.g. frontend/.env).
const BASE_URL = (process.env.NEXT_PUBLIC_BACKEND_URL ?? "").trim();

if (!BASE_URL) {
  // Fails loudly in dev instead of silently hitting a relative path.
  console.warn("NEXT_PUBLIC_BACKEND_URL is not set — API calls will fail.");
}

/**
 * Single source of truth for every backend endpoint used by the frontend.
 * Change the backend host by setting NEXT_PUBLIC_BACKEND_URL in the env only.
 * Change a route by editing it here only; screens import from this object.
 */
export const API_ENDPOINTS = {
  auth: {
    login: "/auth/login",
    register: "/auth/register",
    registerCompany: "/auth/register-company",
    me: "/auth/me",
    logout: "/auth/logout",
    refresh: "/auth/refresh",
    forgotPassword: "/auth/forgot-password",
    resetPassword: "/auth/reset-password",
  },
  company: {
    profile: "/company",
    users: "/company/users",
    userRole: (id: string | number) => `/company/users/${id}/role`,
    userById: (id: string | number) => `/company/users/${id}`,
  },
  dashboard: {
    summary: "/dashboard/summary",
  },
  vehicles: {
    list: "/vehicles",
    byId: (id: string | number) => `/vehicles/${id}`,
    types: "/vehicles/types",
    available: "/vehicles/available",
    statusBreakdown: "/vehicles/status-breakdown",
    retire: (id: string | number) => `/vehicles/${id}/retire`,
    costs: (id: string | number) => `/vehicles/${id}/costs`,
    documents: (id: string | number) => `/vehicles/${id}/documents`,
    downloadDocument: (documentId: string | number) => `/vehicles/documents/${documentId}/download`,
    deleteDocument: (documentId: string | number) => `/vehicles/documents/${documentId}`,
    addCsv: "/vehicles/add-csv",
  },
  drivers: {
    list: "/drivers",
    byId: (id: string | number) => `/drivers/${id}`,
    available: "/drivers/available",
    statusSummary: "/drivers/status-summary",
    expiringLicenses: "/drivers/expiring-licenses",
    licenseReminders: "/drivers/license-reminders",
    addCsv: "/drivers/add-csv",
  },
  depots: "/depots",
  trips: {
    list: "/trips",
    byId: (id: string | number) => `/trips/${id}`,
    live: "/trips/live",
    recent: "/trips/recent",
    dispatch: (tripId: string | number) => `/trips/${tripId}/dispatch`,
    complete: (tripId: string | number) => `/trips/${tripId}/complete`,
    cancel: (tripId: string | number) => `/trips/${tripId}/cancel`,
    bulkTrip: "/trips/bulk-trip",
  },
  maintenance: {
    list: "/maintenance",
    byId: (id: string | number) => `/maintenance/${id}`,
    serviceTypes: "/maintenance/service-types",
    close: (recordId: string | number) => `/maintenance/${recordId}/close`,
  },
  fuelLogs: {
    list: "/fuel-logs",
    byId: (id: string | number) => `/fuel-logs/${id}`,
  },
  expenses: {
    list: "/expenses",
    byId: (id: string | number) => `/expenses/${id}`,
    summary: "/expenses/summary",
  },
  analytics: {
    kpis: "/analytics/kpis",
    monthlyRevenue: "/analytics/monthly-revenue",
    topCostliestVehicles: "/analytics/top-costliest-vehicles",
  },
  reports: {
    export: "/reports/export",
  },
  regions: "/regions",
  search: "/search",
  settings: {
    general: "/settings",
    rbacMatrix: "/settings/rbac-matrix",
  },
  tracking: {
    locations: "/tracking/locations",
    active: "/tracking/active",
    byVehicle: (vehicleId: string | number) => `/tracking/vehicles/${vehicleId}`,
    byTrip: (tripId: string | number) => `/tracking/trips/${tripId}`,
    tripHistory: (tripId: string | number) => `/tracking/trips/${tripId}/history`,
  },
} as const;

export function getWebSocketUrl(): string {
  const base = BASE_URL || (typeof window !== "undefined" ? window.location.origin : "http://localhost:8080");
  return `${base.replace(/^http/, "ws").replace(/\/+$/, "")}/ws`;
}

export interface ApiOptions extends RequestInit {
  params?: Record<string, string | number | boolean | undefined>;
  signal?: AbortSignal;
}

export interface ApiResponse<T> {
  data: T;
  headers: Headers;
  status: number;
  ok: boolean;
}

function buildUrl(
  endpoint: string,
  params?: Record<string, string | number | boolean | undefined>
): string {
  const url = new URL(`${BASE_URL}${endpoint.startsWith("/") ? endpoint : `/${endpoint}`}`);
  if (params) {
    Object.entries(params).forEach(([key, value]) => {
      if (value !== undefined && value !== "") url.searchParams.set(key, String(value));
    });
  }
  return url.toString();
}

let refreshPromise: Promise<string | null> | null = null;

async function tryRefreshAccessToken(): Promise<string | null> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return null;

  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        const res = await fetch(buildUrl(API_ENDPOINTS.auth.refresh), {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ refreshToken }),
        });
        if (!res.ok) {
          clearTokens();
          return null;
        }
        const extracted = extractTokensFromHeaders(res.headers);
        const body = (await res.json().catch(() => null)) as {
          accessToken?: string;
          refreshToken?: string;
        } | null;
        const nextAccess = extracted.accessToken || body?.accessToken || null;
        const nextRefresh = extracted.refreshToken || body?.refreshToken || refreshToken;
        if (nextAccess) {
          setTokens(nextAccess, nextRefresh);
          return nextAccess;
        }
        clearTokens();
        return null;
      } catch {
        return null;
      } finally {
        refreshPromise = null;
      }
    })();
  }

  return refreshPromise;
}

function buildErrorMessage(endpoint: string, status: number, rawBody: string): string {
  if (rawBody) {
    try {
      const parsed = JSON.parse(rawBody) as {
        message?: string;
        errors?: Record<string, string>;
      };
      if (parsed.errors && Object.keys(parsed.errors).length > 0) {
        const details = Object.entries(parsed.errors)
          .map(([k, v]) => `${k}: ${v}`)
          .join(", ");
        return `${status}: ${details}`;
      }
      if (parsed.message) {
        return `${status}: ${parsed.message}`;
      }
    } catch {
      // Fallback to raw text
    }
  }
  return `API ${endpoint} failed: ${status} ${rawBody}`.trim();
}

async function rawFetchWithAuthRetry(
  endpoint: string,
  options: ApiOptions = {}
): Promise<Response> {
  const { params, ...init } = options;
  const targetUrl = buildUrl(endpoint, params);

  const execute = (tokenOverride?: string | null) => {
    const headers: Record<string, string> = {
      ...(init.headers as Record<string, string>),
    };
    const isFormData = typeof FormData !== "undefined" && init.body instanceof FormData;
    if (!isFormData && !headers["Content-Type"]) {
      headers["Content-Type"] = "application/json";
    }
    const token = tokenOverride !== undefined ? tokenOverride : getAccessToken();
    if (token) {
      headers["Authorization"] = `Bearer ${token}`;
    }
    return fetch(targetUrl, {
      ...init,
      headers,
    });
  };

  let res = await execute();

  const isAuthEndpoint =
    endpoint.startsWith("/auth/login") ||
    endpoint.startsWith("/auth/register") ||
    endpoint.startsWith("/auth/refresh");

  if (res.status === 401 && !isAuthEndpoint && getRefreshToken()) {
    const nextToken = await tryRefreshAccessToken();
    if (nextToken) {
      res = await execute(nextToken);
    }
  }

  if (!res.ok) {
    const body = await res.text().catch(() => "");
    throw new Error(buildErrorMessage(endpoint, res.status, body));
  }

  return res;
}

export async function apiFetch<T>(
  endpoint: string,
  options: ApiOptions = {}
): Promise<T> {
  const result = await apiFetchWithResponse<T>(endpoint, options);
  return result.data;
}

export async function apiFetchWithResponse<T>(
  endpoint: string,
  options: ApiOptions = {}
): Promise<ApiResponse<T>> {
  const res = await rawFetchWithAuthRetry(endpoint, options);

  // Handle empty responses (e.g. 204 on DELETE)
  const text = await res.text();
  const data = (text ? JSON.parse(text) : undefined) as T;

  return {
    data,
    headers: res.headers,
    status: res.status,
    ok: res.ok,
  };
}

export async function apiDownload(
  endpoint: string,
  params?: Record<string, string | number | boolean | undefined>
): Promise<Blob> {
  const res = await rawFetchWithAuthRetry(endpoint, { params });
  return res.blob();
}
