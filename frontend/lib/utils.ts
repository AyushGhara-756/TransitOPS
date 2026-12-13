import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";
import type { BackendRole } from "./types";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export function formatRole(role?: string | null): string {
  if (!role) return "";
  switch (role) {
    case "FLEET_MANAGER":
      return "Fleet Manager";
    case "DISPATCHER":
      return "Dispatcher";
    case "SAFETY_OFFICER":
      return "Safety Officer";
    case "FINANCIAL_ANALYST":
      return "Financial Analyst";
    default:
      return role;
  }
}

export function toBackendRole(role?: string | null): BackendRole {
  switch (role) {
    case "Fleet Manager":
    case "FLEET_MANAGER":
      return "FLEET_MANAGER";
    case "Dispatcher":
    case "DISPATCHER":
      return "DISPATCHER";
    case "Safety Officer":
    case "SAFETY_OFFICER":
      return "SAFETY_OFFICER";
    case "Financial Analyst":
    case "FINANCIAL_ANALYST":
      return "FINANCIAL_ANALYST";
    default:
      return "DISPATCHER";
  }
}

const STATUS_DISPLAY_MAP: Record<string, string> = {
  AVAILABLE: "Available",
  ON_TRIP: "On Trip",
  IN_SHOP: "In Shop",
  RETIRED: "Retired",
  OFF_DUTY: "Off Duty",
  SUSPENDED: "Suspended",
  DRAFT: "Draft",
  DISPATCHED: "Dispatched",
  COMPLETED: "Completed",
  CANCELLED: "Cancelled",
  SCHEDULED: "Scheduled",
  MOVING: "Moving",
  HALTED: "Halted",
  LOCATION_STALE: "Location Stale",
  DEPARTED: "Departed",
  IN_TRANSIT: "In Transit",
  HALFWAY: "Halfway",
  APPROACHING_DESTINATION: "Approaching Destination",
  ARRIVED: "Arrived",
};

export function formatStatus(status?: string | null): string {
  if (!status) return "";
  return STATUS_DISPLAY_MAP[status] ?? status;
}

export function formatEnumLabel(value?: string | null): string {
  if (!value) return "";
  if (STATUS_DISPLAY_MAP[value]) return STATUS_DISPLAY_MAP[value];
  return value
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}

export function formatEta(eta?: string | null): string {
  if (!eta) return "--";
  const parsed = new Date(eta);
  if (Number.isNaN(parsed.getTime())) return eta;
  return parsed.toLocaleString(undefined, {
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}
