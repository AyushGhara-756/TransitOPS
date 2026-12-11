"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { ThemeToggle } from "@/components/ToggleTheme";
import { useAuth } from "@/context/auth-context";
import { formatRole } from "@/lib/utils";
import {
  Truck,
  ArrowRight,
  BarChart3,
  Users,
  Route,
  Wrench,
  Receipt,
  ShieldCheck,
  Building2,
  LogIn,
  CheckCircle2,
  Lock,
} from "lucide-react";

const features = [
  {
    icon: Truck,
    title: "Fleet Registry",
    description:
      "Master vehicle catalog with registration uniqueness per company, load capacities, odometer tracking, documents, and lifecycle status.",
  },
  {
    icon: Users,
    title: "Driver Compliance",
    description:
      "Track driver license numbers, categories, expiry reminders, safety scores, and trip completion rates in real time.",
  },
  {
    icon: Route,
    title: "Smart Dispatching",
    description:
      "Create and dispatch trips with automatic cargo-capacity checks, valid-license enforcement, and live status transitions.",
  },
  {
    icon: Wrench,
    title: "Maintenance Workflow",
    description:
      "Log scheduled or active service records. Vehicles in shop are automatically removed from the dispatch selection pool.",
  },
  {
    icon: Receipt,
    title: "Fuel & Expenses",
    description:
      "Record fuel logs, tolls, and maintenance expenses with automated total operational cost calculations per vehicle.",
  },
  {
    icon: BarChart3,
    title: "Analytics & CSV Export",
    description:
      "Track fuel efficiency, fleet utilization, monthly revenue, costliest vehicles, and ROI with server-side CSV reporting.",
  },
];

const roles = [
  {
    name: "Fleet Manager (Company Admin)",
    badge: "Full Access",
    description:
      "Registers the company workspace, manages team members and RBAC permissions, oversees vehicles, drivers, maintenance, and settings.",
  },
  {
    name: "Dispatcher",
    badge: "Operations",
    description:
      "Creates and dispatches trips, assigns available vehicles and eligible drivers, and manages live delivery lifecycles.",
  },
  {
    name: "Safety Officer",
    badge: "Compliance",
    description:
      "Maintains driver records, monitors license expiry alerts, audits safety scores, and flags suspended drivers.",
  },
  {
    name: "Financial Analyst",
    badge: "Finance",
    description:
      "Logs fuel and toll expenses, tracks operational cost summaries, reviews ROI analytics, and exports financial reports.",
  },
];

const onboardingSteps = [
  {
    step: "01",
    title: "Register Your Company",
    description:
      "Create an isolated company workspace with a unique company ID and an automatic Fleet Manager Admin account.",
  },
  {
    step: "02",
    title: "Add Your Team with RBAC",
    description:
      "Create users or invite staff using your company code, assigning Dispatcher, Safety Officer, or Financial Analyst roles.",
  },
  {
    step: "03",
    title: "Operate Independently",
    description:
      "Every vehicle, driver, trip, maintenance log, and financial report stays strictly isolated to your company.",
  },
];

export default function HomePage() {
  const router = useRouter();
  const { user } = useAuth();

  return (
    <div className="flex min-h-screen flex-col bg-background text-foreground">
      {/* ── Sticky Nav ── */}
      <header className="sticky top-0 z-50 border-b border-border bg-background/85 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-6">
          <Link href={user ? "/dashboard" : "/"} className="flex items-center gap-2">
            <Truck className="h-6 w-6 text-orange-500" />
            <span className="text-lg font-semibold tracking-tight">TransitOps</span>
          </Link>

          <nav className="hidden items-center gap-6 text-sm text-muted-foreground md:flex">
            <a href="#features" className="hover:text-foreground transition-colors">
              Modules
            </a>
            <a href="#roles" className="hover:text-foreground transition-colors">
              RBAC Roles
            </a>
            <a href="#onboarding" className="hover:text-foreground transition-colors">
              Multi-Company
            </a>
          </nav>

          <div className="flex items-center gap-2">
            <ThemeToggle className="text-muted-foreground hover:bg-muted hover:text-foreground" />
            {user ? (
              <div className="flex items-center gap-2">
                {user.companyName && (
                  <span className="hidden rounded-md border border-border bg-muted px-2.5 py-1 text-xs font-medium sm:inline">
                    {user.companyName} · {formatRole(user.role)}
                  </span>
                )}
                <Button onClick={() => router.push("/dashboard")} className="gap-1.5">
                  Open Dashboard <ArrowRight className="h-4 w-4" />
                </Button>
              </div>
            ) : (
              <>
                <Button variant="ghost" onClick={() => router.push("/login")} className="gap-1.5">
                  Sign in
                </Button>
                <Button onClick={() => router.push("/signup")} className="gap-1.5">
                  Register Company <ArrowRight className="h-4 w-4" />
                </Button>
              </>
            )}
          </div>
        </div>
      </header>

      {/* ── Hero ── */}
      <section className="px-6 py-16 md:py-24">
        <div className="mx-auto grid max-w-7xl items-center gap-12 lg:grid-cols-2">
          <div className="space-y-6">
            <div className="inline-flex items-center gap-2 rounded-full border border-orange-500/30 bg-orange-500/10 px-3 py-1 text-xs font-medium text-orange-500">
              <Building2 className="h-3.5 w-3.5" />
              Multi-Company Fleet Operations Platform
            </div>

            <h1 className="text-4xl font-bold tracking-tight sm:text-5xl lg:text-6xl">
              Run your entire transport operation in one{" "}
              <span className="text-orange-500">isolated workspace</span>.
            </h1>

            <p className="max-w-xl text-base leading-relaxed text-muted-foreground md:text-lg">
              TransitOps digitizes vehicle registries, driver compliance, smart dispatching,
              maintenance logs, and cost analytics — with complete company-level data isolation
              and role-based access control.
            </p>

            <div className="flex flex-wrap items-center gap-3 pt-2">
              {user ? (
                <Button size="lg" className="gap-2" onClick={() => router.push("/dashboard")}>
                  Go to Dashboard <ArrowRight className="h-4 w-4" />
                </Button>
              ) : (
                <>
                  <Button size="lg" className="gap-2" onClick={() => router.push("/signup")}>
                    Register Your Company <ArrowRight className="h-4 w-4" />
                  </Button>
                  <Button
                    variant="outline"
                    size="lg"
                    className="gap-2"
                    onClick={() => router.push("/login")}
                  >
                    <LogIn className="h-4 w-4" /> Sign In
                  </Button>
                </>
              )}
            </div>

            <div className="flex flex-wrap items-center gap-x-6 gap-y-2 pt-2 text-xs text-muted-foreground">
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-4 w-4 text-green-500" />
                Unique Company ID isolation
              </span>
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-4 w-4 text-green-500" />
                Admin + 4 RBAC roles included
              </span>
              <span className="flex items-center gap-1.5">
                <CheckCircle2 className="h-4 w-4 text-green-500" />
                Rule-enforced dispatch
              </span>
            </div>
          </div>

          {/* Illustrative Platform Preview Card */}
          <div className="rounded-2xl border border-border bg-card p-6 shadow-sm">
            <div className="flex items-center justify-between border-b border-border pb-4">
              <div className="flex items-center gap-2.5">
                <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-orange-500/10">
                  <Building2 className="h-4 w-4 text-orange-500" />
                </div>
                <div>
                  <p className="text-sm font-semibold">Tenant Workspace Preview</p>
                  <p className="text-xs text-muted-foreground">Scoped by Company ID &amp; RBAC</p>
                </div>
              </div>
              <span className="inline-flex items-center gap-1 rounded-md border border-green-500/30 bg-green-500/10 px-2 py-0.5 text-xs font-medium text-green-500">
                <Lock className="h-3 w-3" /> Isolated
              </span>
            </div>

            <div className="mt-5 grid grid-cols-3 gap-3">
              {[
                { label: "Fleet Lifecycle", value: "Available → Trip" },
                { label: "License Check", value: "Auto-Enforced" },
                { label: "Cost Tracking", value: "Fuel + Maint." },
              ].map((item) => (
                <div
                  key={item.label}
                  className="rounded-lg border border-border bg-background p-3"
                >
                  <p className="text-[11px] text-muted-foreground">{item.label}</p>
                  <p className="mt-1 text-xs font-semibold text-foreground">{item.value}</p>
                </div>
              ))}
            </div>

            <div className="mt-5 space-y-2.5">
              <p className="text-xs font-medium text-muted-foreground">Trip Lifecycle Pipeline</p>
              <div className="grid grid-cols-4 gap-2 text-center text-xs">
                {[
                  { label: "Draft", tone: "border-blue-500/30 bg-blue-500/10 text-blue-500" },
                  { label: "Dispatched", tone: "border-orange-500/30 bg-orange-500/10 text-orange-500" },
                  { label: "Completed", tone: "border-green-500/30 bg-green-500/10 text-green-500" },
                  { label: "Cancelled", tone: "border-red-500/30 bg-red-500/10 text-red-500" },
                ].map((stage) => (
                  <div key={stage.label} className={`rounded-md border px-2 py-2 font-medium ${stage.tone}`}>
                    {stage.label}
                  </div>
                ))}
              </div>
            </div>

            <div className="mt-5 rounded-lg border border-border bg-muted/40 p-3.5 text-xs text-muted-foreground">
              Company A and Company B operate side-by-side on one platform with separate registries,
              team users, settings, and analytics.
            </div>
          </div>
        </div>
      </section>

      {/* ── Features ── */}
      <section id="features" className="border-t border-border bg-card px-6 py-20">
        <div className="mx-auto max-w-7xl">
          <div className="mx-auto max-w-2xl text-center">
            <h2 className="text-3xl font-bold tracking-tight md:text-4xl">
              Everything required for modern fleet operations
            </h2>
            <p className="mt-3 text-muted-foreground">
              End-to-end workflows with server-side business rule enforcement across every module.
            </p>
          </div>
          <div className="mt-12 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {features.map((f) => {
              const Icon = f.icon;
              return (
                <div
                  key={f.title}
                  className="rounded-xl border border-border bg-background p-6 transition hover:border-orange-500/40"
                >
                  <div className="mb-4 flex h-10 w-10 items-center justify-center rounded-lg bg-orange-500/10">
                    <Icon className="h-5 w-5 text-orange-500" />
                  </div>
                  <h3 className="text-base font-semibold">{f.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-muted-foreground">
                    {f.description}
                  </p>
                </div>
              );
            })}
          </div>
        </div>
      </section>

      {/* ── RBAC Roles ── */}
      <section id="roles" className="border-t border-border px-6 py-20">
        <div className="mx-auto max-w-7xl">
          <div className="mx-auto max-w-2xl text-center">
            <h2 className="text-3xl font-bold tracking-tight md:text-4xl">
              Built-in Role-Based Access Control
            </h2>
            <p className="mt-3 text-muted-foreground">
              Every company starts with a Fleet Manager Admin and assigns least-privilege access per
              team member.
            </p>
          </div>
          <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {roles.map((r) => (
              <div key={r.name} className="rounded-xl border border-border bg-card p-5">
                <div className="flex items-center justify-between gap-2">
                  <ShieldCheck className="h-5 w-5 text-orange-500" />
                  <span className="rounded-md bg-orange-500/15 px-2 py-0.5 text-xs font-medium text-orange-500">
                    {r.badge}
                  </span>
                </div>
                <h3 className="mt-3 text-sm font-semibold">{r.name}</h3>
                <p className="mt-2 text-xs leading-relaxed text-muted-foreground">
                  {r.description}
                </p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── Multi-Company Onboarding ── */}
      <section id="onboarding" className="border-t border-border bg-card px-6 py-20">
        <div className="mx-auto max-w-6xl">
          <div className="mx-auto max-w-2xl text-center">
            <h2 className="text-3xl font-bold tracking-tight md:text-4xl">
              Launch your company workspace in minutes
            </h2>
            <p className="mt-3 text-muted-foreground">
              Three steps from company creation to dispatching your first vehicle.
            </p>
          </div>
          <div className="mt-12 grid gap-6 md:grid-cols-3">
            {onboardingSteps.map((item) => (
              <div key={item.step} className="rounded-xl border border-border bg-background p-6">
                <span className="font-mono text-xs font-semibold text-orange-500">
                  STEP {item.step}
                </span>
                <h3 className="mt-2 text-base font-semibold">{item.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-muted-foreground">
                  {item.description}
                </p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── CTA ── */}
      <section className="bg-neutral-950 px-6 py-20 dark:bg-neutral-900">
        <div className="mx-auto max-w-2xl text-center">
          <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-xl bg-orange-500/15">
            <Building2 className="h-6 w-6 text-orange-500" />
          </div>
          <h2 className="text-3xl font-bold text-white md:text-4xl">
            Ready to digitize your fleet operations?
          </h2>
          <p className="mt-3 text-neutral-400">
            Register your company workspace or sign in to continue managing your operations.
          </p>
          <div className="mt-8 flex flex-wrap justify-center gap-3">
            <Button
              size="lg"
              className="gap-1.5"
              onClick={() => router.push(user ? "/dashboard" : "/signup")}
            >
              {user ? "Open Dashboard" : "Register Your Company"} <ArrowRight className="h-4 w-4" />
            </Button>
            {!user && (
              <Button
                variant="outline"
                size="lg"
                className="border-neutral-700 text-white hover:bg-neutral-800"
                onClick={() => router.push("/login")}
              >
                Sign In
              </Button>
            )}
          </div>
        </div>
      </section>

      {/* ── Footer ── */}
      <footer className="border-t border-border px-6 py-6">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 text-xs text-muted-foreground sm:flex-row">
          <div className="flex items-center gap-2">
            <Truck className="h-3.5 w-3.5 text-orange-500" />
            TransitOps · Multi-Company Fleet Platform
          </div>
          <p>TransitOps &copy; 2026 &middot; RBAC &amp; Tenant Isolation Enabled</p>
        </div>
      </footer>
    </div>
  );
}
