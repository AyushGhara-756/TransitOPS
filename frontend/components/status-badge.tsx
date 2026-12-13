import { cn, formatStatus } from "@/lib/utils";

type StatusColor = "green" | "blue" | "orange" | "red" | "neutral";

const STATUS_COLOR_MAP: Record<string, StatusColor> = {
  AVAILABLE: "green",
  Available: "green",
  COMPLETED: "green",
  Completed: "green",
  ON_TRIP: "blue",
  "On Trip": "blue",
  DISPATCHED: "blue",
  Dispatched: "blue",
  DRAFT: "blue",
  Draft: "blue",
  IN_SHOP: "orange",
  "In Shop": "orange",
  SCHEDULED: "orange",
  Scheduled: "orange",
  OFF_DUTY: "neutral",
  "Off Duty": "neutral",
  RETIRED: "red",
  Retired: "red",
  SUSPENDED: "red",
  Suspended: "red",
  CANCELLED: "red",
  Cancelled: "red",
  MOVING: "green",
  Moving: "green",
  HALTED: "orange",
  Halted: "orange",
  LOCATION_STALE: "red",
  "Location Stale": "red",
  DEPARTED: "blue",
  Departed: "blue",
  IN_TRANSIT: "blue",
  "In Transit": "blue",
  HALFWAY: "blue",
  Halfway: "blue",
  APPROACHING_DESTINATION: "green",
  "Approaching Destination": "green",
  ARRIVED: "green",
  Arrived: "green",
};

const COLOR_CLASSES: Record<StatusColor, string> = {
  green: "bg-green-500/15 text-green-500 border-green-500/30",
  blue: "bg-blue-500/15 text-blue-500 border-blue-500/30",
  orange: "bg-orange-500/15 text-orange-500 border-orange-500/30",
  red: "bg-red-500/15 text-red-500 border-red-500/30",
  neutral: "bg-neutral-500/15 text-neutral-400 border-neutral-500/30",
};

export function StatusBadge({ status, className }: { status: string; className?: string }) {
  const label = formatStatus(status);
  const color = STATUS_COLOR_MAP[status] ?? STATUS_COLOR_MAP[label] ?? "neutral";
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-medium",
        COLOR_CLASSES[color],
        className
      )}
    >
      {label}
    </span>
  );
}
