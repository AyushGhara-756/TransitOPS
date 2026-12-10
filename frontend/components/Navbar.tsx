"use client";

import { useEffect, useState } from "react";
import {
    BarChart3,
    Fuel,
    LayoutDashboard,
    Route,
    Settings,
    Truck,
    Users,
    Wrench,
    LogOut,
    X,
} from "lucide-react";
import {
    NavigationMenuItem,
    NavigationMenu,
    NavigationMenuList,
} from "./ui/navigation-menu";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn, toBackendRole } from "@/lib/utils";
import { useAuth } from "@/context/auth-context";
import { useMobileNav } from "@/context/mobile-nav-context";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import type { RbacMatrixRow } from "@/lib/types";

type Module = "fleet" | "drivers" | "trips" | "fuelExpenses" | "analytics";

interface NavItem {
    label: string;
    href: string;
    icon: typeof LayoutDashboard;
    module?: Module;
    fleetManagerOnly?: boolean;
}

const ALL_NAV_ITEMS: NavItem[] = [
    { label: "Dashboard", href: "/dashboard", icon: LayoutDashboard },
    { label: "Fleet", href: "/fleet", icon: Truck, module: "fleet" },
    { label: "Drivers", href: "/drivers", icon: Users, module: "drivers" },
    { label: "Trips", href: "/trips", icon: Route, module: "trips" },
    { label: "Maintenance", href: "/maintenance", icon: Wrench, module: "fleet" },
    { label: "Fuel & Expenses", href: "/fuel-expenses", icon: Fuel, module: "fuelExpenses" },
    { label: "Analytics", href: "/analytics", icon: BarChart3, module: "analytics" },
    { label: "Settings", href: "/settings", icon: Settings, fleetManagerOnly: true, module: "analytics" },
];

const FALLBACK_VISIBILITY: Record<string, Set<Module>> = {
    FLEET_MANAGER: new Set(["fleet", "drivers", "trips", "fuelExpenses", "analytics"]),
    DISPATCHER: new Set(["fleet", "drivers", "trips", "fuelExpenses"]),
    SAFETY_OFFICER: new Set(["drivers", "trips"]),
    FINANCIAL_ANALYST: new Set(["fleet", "drivers", "trips", "fuelExpenses", "analytics"]),
};

export default function Navbar() {
    const pathname = usePathname();
    const { user, logout } = useAuth();
    const { isOpen, close } = useMobileNav();
    const [rbacMatrix, setRbacMatrix] = useState<RbacMatrixRow[] | null>(null);

    useEffect(() => {
        if (!user) return;
        let cancelled = false;
        apiFetch<RbacMatrixRow[]>(API_ENDPOINTS.settings.rbacMatrix)
            .then((rows) => {
                if (!cancelled && Array.isArray(rows)) setRbacMatrix(rows);
            })
            .catch(() => {});
        return () => {
            cancelled = true;
        };
    }, [user]);

    const userRoleKey = user ? toBackendRole(user.role) : null;
    const roleRow = rbacMatrix?.find((row) => toBackendRole(row.role) === userRoleKey);

    const visibleModules: Set<Module> = (() => {
        if (!userRoleKey) return new Set();
        if (roleRow) {
            const set = new Set<Module>();
            const modules: Module[] = ["fleet", "drivers", "trips", "fuelExpenses", "analytics"];
            for (const m of modules) {
                if (roleRow[m] !== "none") set.add(m);
            }
            return set;
        }
        return FALLBACK_VISIBILITY[userRoleKey] ?? new Set();
    })();

    const navItems = ALL_NAV_ITEMS.filter((item) => {
        if (item.fleetManagerOnly && userRoleKey === "FLEET_MANAGER") return true;
        if (!item.module) return true;
        return visibleModules.has(item.module);
    });

    const nav = (
        <div className="flex h-full flex-col justify-between py-4">
            <div>
                <div className="flex items-center justify-between px-4 pb-6">
                    <Link href={"/dashboard"} className="text-lg text-white" onClick={close}>
                        TransitOps
                    </Link>
                    <button
                        onClick={close}
                        className="flex h-8 w-8 items-center justify-center rounded-md text-neutral-400 hover:bg-neutral-800 hover:text-neutral-100 lg:hidden"
                    >
                        <X className="h-5 w-5" />
                    </button>
                </div>
                <NavigationMenu>
                    <NavigationMenuList className="flex flex-col">
                        {navItems.map(({ label, href, icon: Icon }) => {
                            const isActive = pathname === href;
                            return (
                                <NavigationMenuItem key={href} className="w-full">
                                    <Link
                                        href={href}
                                        onClick={close}
                                        className={`flex items-center gap-2.5 rounded-md px-3 py-2 text-sm transition-colors ${isActive
                                            ? "bg-orange-500/10 text-orange-400"
                                            : "text-neutral-400 hover:bg-neutral-800 hover:text-neutral-100"
                                            }`}
                                    >
                                        <Icon className="h-4 w-4" />
                                        {label}
                                    </Link>
                                </NavigationMenuItem>
                            );
                        })}
                    </NavigationMenuList>
                </NavigationMenu>
                <div className="px-4 pt-4 text-xs text-neutral-600">
                    TransitOps &copy; 2026
                </div>
            </div>
            {user && (
                <div className="px-4">
                    <button
                        onClick={logout}
                        className="flex w-full items-center gap-2 rounded-md px-3 py-2 text-sm text-neutral-400 transition-colors hover:bg-neutral-800 hover:text-neutral-100"
                    >
                        <LogOut className="h-4 w-4" />
                        Logout
                    </button>
                </div>
            )}
        </div>
    );

    return (
        <>
            {/* Desktop sidebar */}
            <div className="hidden h-screen w-56 flex-shrink-0 border-r border-neutral-800 bg-neutral-950 lg:flex lg:flex-col">
                {nav}
            </div>

            {/* Mobile drawer */}
            <div
                className={cn(
                    "fixed inset-y-0 left-0 z-50 w-56 border-r border-neutral-800 bg-neutral-950 shadow-xl transition-transform duration-300 lg:hidden",
                    isOpen ? "translate-x-0" : "-translate-x-full"
                )}
            >
                {nav}
            </div>

            {/* Mobile backdrop */}
            {isOpen && (
                <div
                    className="fixed inset-0 z-40 bg-black/50 lg:hidden"
                    onClick={close}
                />
            )}
        </>
    );
}
