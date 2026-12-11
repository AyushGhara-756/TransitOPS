"use client";

import { useState } from "react";
import { useAuth } from "@/context/auth-context";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Building2, Truck, Users } from "lucide-react";
import Link from "next/link";

const companySignupSchema = z
  .object({
    companyName: z.string().trim().min(2, "Company name is required"),
    name: z.string().trim().min(1, "Admin name is required"),
    email: z.string().email("Invalid email address"),
    password: z.string().min(6, "Password must be at least 6 characters"),
    confirmPassword: z.string().min(1, "Please confirm your password"),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: "Passwords do not match",
    path: ["confirmPassword"],
  });

const joinSignupSchema = z
  .object({
    companyCode: z.string().trim().min(3, "Company code is required"),
    name: z.string().trim().min(1, "Name is required"),
    email: z.string().email("Invalid email address"),
    password: z.string().min(6, "Password must be at least 6 characters"),
    confirmPassword: z.string().min(1, "Please confirm your password"),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: "Passwords do not match",
    path: ["confirmPassword"],
  });

type CompanySignupForm = z.infer<typeof companySignupSchema>;
type JoinSignupForm = z.infer<typeof joinSignupSchema>;

export default function SignupPage() {
  const { registerCompany, register: registerUser } = useAuth();
  const [mode, setMode] = useState<"company" | "join">("company");
  const [error, setError] = useState<string | null>(null);

  const companyForm = useForm<CompanySignupForm>({
    resolver: zodResolver(companySignupSchema),
  });

  const joinForm = useForm<JoinSignupForm>({
    resolver: zodResolver(joinSignupSchema),
  });

  async function onSubmitCompany(data: CompanySignupForm) {
    setError(null);
    try {
      await registerCompany(data.companyName, data.name, data.email, data.password);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Company registration failed");
    }
  }

  async function onSubmitJoin(data: JoinSignupForm) {
    setError(null);
    try {
      await registerUser(data.name, data.email, data.password, data.companyCode);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Signup failed");
    }
  }

  return (
    <div className="flex min-h-screen">
      <div className="hidden w-1/2 flex-col justify-between bg-neutral-50 p-12 dark:bg-neutral-900 lg:flex">
        <div>
          <Link href="/" className="flex items-center gap-2">
            <Truck className="h-6 w-6 text-orange-500" />
            <h1 className="text-xl font-semibold text-foreground">TransitOps</h1>
          </Link>
          <p className="mt-2 text-sm text-muted-foreground">
            Multi-Company Smart Transport Operations Platform
          </p>
        </div>
        <div className="space-y-4">
          <h2 className="text-lg font-medium text-foreground">Isolated Company Workspaces</h2>
          <p className="text-sm text-muted-foreground">
            Each company operates in its own isolated tenant workspace with a dedicated Fleet
            Manager Admin, team RBAC roles, vehicles, drivers, trips, and analytics.
          </p>
        </div>
        <p className="text-xs text-muted-foreground">TransitOps &copy; 2026 &middot; RBAC enabled</p>
      </div>

      <div className="flex w-full items-center justify-center p-8 lg:w-1/2">
        <div className="w-full max-w-sm space-y-6">
          <div className="space-y-2">
            <h2 className="text-2xl font-semibold text-foreground">
              {mode === "company" ? "Register your company" : "Join an existing company"}
            </h2>
            <p className="text-sm text-muted-foreground">
              {mode === "company"
                ? "Creates an isolated workspace and a Fleet Manager Admin account"
                : "Enter your company code to join as a Dispatcher"}
            </p>
          </div>

          <div className="grid grid-cols-2 gap-2 rounded-lg border border-border bg-muted/40 p-1">
            <button
              type="button"
              onClick={() => {
                setMode("company");
                setError(null);
              }}
              className={`flex items-center justify-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition ${
                mode === "company"
                  ? "bg-background text-foreground shadow-sm"
                  : "text-muted-foreground hover:text-foreground"
              }`}
            >
              <Building2 className="h-3.5 w-3.5" />
              New Company
            </button>
            <button
              type="button"
              onClick={() => {
                setMode("join");
                setError(null);
              }}
              className={`flex items-center justify-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition ${
                mode === "join"
                  ? "bg-background text-foreground shadow-sm"
                  : "text-muted-foreground hover:text-foreground"
              }`}
            >
              <Users className="h-3.5 w-3.5" />
              Join Company
            </button>
          </div>

          {error && (
            <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
              {error}
            </div>
          )}

          {mode === "company" ? (
            <form onSubmit={companyForm.handleSubmit(onSubmitCompany)} className="space-y-4">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Company Name</label>
                <Input placeholder="Acme Logistics" {...companyForm.register("companyName")} />
                {companyForm.formState.errors.companyName && (
                  <p className="text-xs text-red-500">
                    {companyForm.formState.errors.companyName.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Admin Name</label>
                <Input placeholder="Your full name" {...companyForm.register("name")} />
                {companyForm.formState.errors.name && (
                  <p className="text-xs text-red-500">
                    {companyForm.formState.errors.name.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Admin Email</label>
                <Input
                  type="email"
                  placeholder="admin@company.com"
                  {...companyForm.register("email")}
                />
                {companyForm.formState.errors.email && (
                  <p className="text-xs text-red-500">
                    {companyForm.formState.errors.email.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Password</label>
                <Input
                  type="password"
                  placeholder="Min 6 characters"
                  {...companyForm.register("password")}
                />
                {companyForm.formState.errors.password && (
                  <p className="text-xs text-red-500">
                    {companyForm.formState.errors.password.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Confirm Password</label>
                <Input
                  type="password"
                  placeholder="Re-enter password"
                  {...companyForm.register("confirmPassword")}
                />
                {companyForm.formState.errors.confirmPassword && (
                  <p className="text-xs text-red-500">
                    {companyForm.formState.errors.confirmPassword.message}
                  </p>
                )}
              </div>

              <Button
                type="submit"
                className="w-full"
                disabled={companyForm.formState.isSubmitting}
              >
                {companyForm.formState.isSubmitting
                  ? "Creating Workspace..."
                  : "Register Company"}
              </Button>
            </form>
          ) : (
            <form onSubmit={joinForm.handleSubmit(onSubmitJoin)} className="space-y-4">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Company Code</label>
                <Input placeholder="COMP-XXXXXXXX" {...joinForm.register("companyCode")} />
                {joinForm.formState.errors.companyCode && (
                  <p className="text-xs text-red-500">
                    {joinForm.formState.errors.companyCode.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Name</label>
                <Input placeholder="Your name" {...joinForm.register("name")} />
                {joinForm.formState.errors.name && (
                  <p className="text-xs text-red-500">{joinForm.formState.errors.name.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Email</label>
                <Input type="email" placeholder="you@company.com" {...joinForm.register("email")} />
                {joinForm.formState.errors.email && (
                  <p className="text-xs text-red-500">{joinForm.formState.errors.email.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Password</label>
                <Input
                  type="password"
                  placeholder="Min 6 characters"
                  {...joinForm.register("password")}
                />
                {joinForm.formState.errors.password && (
                  <p className="text-xs text-red-500">
                    {joinForm.formState.errors.password.message}
                  </p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Confirm Password</label>
                <Input
                  type="password"
                  placeholder="Re-enter password"
                  {...joinForm.register("confirmPassword")}
                />
                {joinForm.formState.errors.confirmPassword && (
                  <p className="text-xs text-red-500">
                    {joinForm.formState.errors.confirmPassword.message}
                  </p>
                )}
              </div>

              <Button type="submit" className="w-full" disabled={joinForm.formState.isSubmitting}>
                {joinForm.formState.isSubmitting ? "Joining..." : "Join Company"}
              </Button>
            </form>
          )}

          <p className="text-center text-sm text-muted-foreground">
            Already have an account?{" "}
            <Link href="/login" className="text-orange-500 hover:underline">
              Sign in
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
