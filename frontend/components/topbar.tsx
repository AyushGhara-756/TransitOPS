"use client";

import { useRef, useState } from "react";
import { Menu, Search, X } from "lucide-react";
import Link from "next/link";
import { Input } from "./ui/input";
import { useAuth } from "@/context/auth-context";
import { useMobileNav } from "@/context/mobile-nav-context";
import { ThemeToggle } from "./ToggleTheme";
import { formatRole, formatStatus } from "@/lib/utils";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import type { SearchResponse } from "@/lib/types";

export function TopBar({
  onSearch,
  searchPlaceholder = "Search...",
}: {
  onSearch?: (query: string) => void;
  searchPlaceholder?: string;
}) {
  const { user } = useAuth();
  const { isOpen, toggle } = useMobileNav();
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [globalResults, setGlobalResults] = useState<SearchResponse | null>(null);
  const [queryText, setQueryText] = useState("");

  function handleChange(value: string) {
    setQueryText(value);
    if (timerRef.current) clearTimeout(timerRef.current);
    timerRef.current = setTimeout(() => {
      if (onSearch) {
        onSearch(value);
      } else {
        const trimmed = value.trim();
        if (!trimmed) {
          setGlobalResults(null);
          return;
        }
        apiFetch<SearchResponse>(API_ENDPOINTS.search, { params: { q: trimmed } })
          .then(setGlobalResults)
          .catch(() => setGlobalResults(null));
      }
    }, 300);
  }

  const hasResults =
    globalResults &&
    (globalResults.vehicles.length > 0 ||
      globalResults.drivers.length > 0 ||
      globalResults.trips.length > 0);

  return (
    <div className="flex items-center justify-between gap-3 border-b border-border px-4 py-3 sm:px-6">
      <div className="flex flex-1 items-center gap-3">
        {/* Hamburger button — visible on mobile only */}
        <button
          onClick={toggle}
          className="flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-md text-muted-foreground hover:bg-muted hover:text-foreground lg:hidden"
          aria-label={isOpen ? "Close navigation" : "Open navigation"}
        >
          {isOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>

        <div className="relative flex-1 sm:max-w-72">
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            value={queryText}
            placeholder={searchPlaceholder}
            className="w-full pl-8"
            onChange={(e) => handleChange(e.target.value)}
            onBlur={() => setTimeout(() => setGlobalResults(null), 150)}
          />
          {!onSearch && globalResults && queryText.trim() && (
            <div className="absolute left-0 right-0 top-10 z-50 max-h-80 overflow-y-auto rounded-md border border-border bg-card p-2 shadow-lg">
              {!hasResults ? (
                <p className="px-2 py-1.5 text-xs text-muted-foreground">No matching records</p>
              ) : (
                <div className="space-y-2 text-xs">
                  {globalResults.vehicles.length > 0 && (
                    <div>
                      <p className="px-2 py-1 font-medium text-muted-foreground">Vehicles</p>
                      {globalResults.vehicles.map((v) => (
                        <Link
                          key={`v-${v.id}`}
                          href="/fleet"
                          className="flex items-center justify-between rounded px-2 py-1 hover:bg-muted"
                        >
                          <span className="font-mono">{v.regId}</span>
                          <span className="text-muted-foreground">{v.model}</span>
                        </Link>
                      ))}
                    </div>
                  )}
                  {globalResults.drivers.length > 0 && (
                    <div>
                      <p className="px-2 py-1 font-medium text-muted-foreground">Drivers</p>
                      {globalResults.drivers.map((d) => (
                        <Link
                          key={`d-${d.id}`}
                          href="/drivers"
                          className="flex items-center justify-between rounded px-2 py-1 hover:bg-muted"
                        >
                          <span>{d.name}</span>
                          <span className="text-muted-foreground">{formatStatus(d.status)}</span>
                        </Link>
                      ))}
                    </div>
                  )}
                  {globalResults.trips.length > 0 && (
                    <div>
                      <p className="px-2 py-1 font-medium text-muted-foreground">Trips</p>
                      {globalResults.trips.map((t) => (
                        <Link
                          key={`t-${t.id}`}
                          href="/trips"
                          className="flex items-center justify-between rounded px-2 py-1 hover:bg-muted"
                        >
                          <span>
                            #{t.id} {t.source} → {t.destination}
                          </span>
                          <span className="text-muted-foreground">{formatStatus(t.lifecycle)}</span>
                        </Link>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      <div className="flex flex-shrink-0 items-center gap-2">
        <ThemeToggle className="text-muted-foreground hover:bg-muted hover:text-foreground" />
        {user ? (
          <>
            {user.companyName && (
              <span className="hidden rounded-md border border-border bg-muted px-2 py-0.5 text-xs font-medium text-foreground md:inline">
                {user.companyName}
              </span>
            )}
            <span className="hidden text-sm text-foreground sm:inline">{user.name}</span>
            <span className="rounded-md bg-orange-500/15 px-2 py-0.5 text-xs font-medium text-orange-500">
              {formatRole(user.role)}
            </span>
          </>
        ) : (
          <span className="text-sm text-muted-foreground">Loading session&hellip;</span>
        )}
      </div>
    </div>
  );
}
