import { z } from "zod";

export const loginSchema = z.object({
  email: z.string().email("Invalid email address"),
  password: z.string().min(1, "Password is required"),
});

export const vehicleSchema = z.object({
  regId: z
    .string()
    .trim()
    .min(1, "Registration ID is required")
    .regex(
      /^[A-Z]{2}-[0-9]{2}-[A-Z]{2}-[0-9]{4}$/,
      "Format must be XX-00-XX-0000 (e.g. KA-01-AB-1234)"
    ),
  model: z.string().trim().min(1, "Model is required"),
  type: z.string().trim().min(1, "Type is required"),
  maxLoad: z
    .string()
    .min(1, "Max load is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  odometer: z
    .string()
    .min(1, "Odometer is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  acquisitionCost: z
    .string()
    .min(1, "Acquisition cost is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  region: z.string().optional(),
});

export const driverSchema = z.object({
  name: z.string().trim().min(1, "Name is required"),
  licenseNo: z
    .string()
    .trim()
    .min(1, "License number is required")
    .regex(
      /^[A-Z]{2}[0-9]{2}[0-9]{4}[0-9]{7}$/,
      "Format must be 2 letters + 13 digits (e.g. KA0120231234567)"
    ),
  category: z.string().min(1, "Category is required"),
  expiry: z.string().min(1, "License expiry is required"),
  contact: z
    .string()
    .trim()
    .regex(/^[1-9][0-9]{9}$/, "Contact must be a valid 10-digit number"),
  safetyScore: z
    .string()
    .min(1, "Safety score is required")
    .refine(
      (v) => !Number.isNaN(Number(v)) && Number(v) >= 0 && Number(v) <= 100,
      "Must be between 0 and 100"
    ),
  status: z.string().optional(),
});

export const tripSchema = z.object({
  source: z.string().trim().min(1, "Source is required"),
  destination: z.string().trim().min(1, "Destination is required"),
  vehicleId: z.string().min(1, "Vehicle is required"),
  driverId: z.string().min(1, "Driver is required"),
  weight: z
    .string()
    .min(1, "Cargo weight is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) > 0, "Must be positive"),
  plannedDistance: z
    .string()
    .min(1, "Planned distance is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
});

export const maintenanceSchema = z.object({
  vehicleId: z.string().min(1, "Vehicle is required"),
  serviceType: z.string().min(1, "Service type is required"),
  description: z.string().optional(),
  cost: z
    .string()
    .min(1, "Cost is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  scheduledDate: z.string().optional(),
  status: z.string().min(1, "Status is required"),
});

export const fuelLogSchema = z.object({
  vehicleId: z.string().min(1, "Vehicle is required"),
  date: z.string().min(1, "Date is required"),
  liters: z
    .string()
    .min(1, "Liters is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) > 0, "Must be positive"),
  cost: z
    .string()
    .min(1, "Cost is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  odometer: z
    .string()
    .optional()
    .refine(
      (v) => !v || (!Number.isNaN(Number(v)) && Number(v) >= 0),
      "Must be 0 or greater"
    ),
});

export const expenseSchema = z.object({
  vehicleId: z.string().optional(),
  tripId: z.string().optional(),
  type: z.enum(["TOLL", "OTHER", "MAINTENANCE"]),
  amount: z
    .string()
    .min(1, "Amount is required")
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, "Must be 0 or greater"),
  date: z.string().min(1, "Date is required"),
  description: z.string().optional(),
});
