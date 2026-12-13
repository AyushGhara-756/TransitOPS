export type BackendVehicleStatus = "AVAILABLE" | "ON_TRIP" | "IN_SHOP" | "RETIRED";
export type DisplayVehicleStatus = "Available" | "On Trip" | "In Shop" | "Retired";
export type VehicleStatus = BackendVehicleStatus | DisplayVehicleStatus;

export type BackendDriverStatus = "AVAILABLE" | "ON_TRIP" | "OFF_DUTY" | "SUSPENDED";
export type DisplayDriverStatus = "Available" | "On Trip" | "Off Duty" | "Suspended";
export type DriverStatus = BackendDriverStatus | DisplayDriverStatus;

export type LicenseCategory = "LMV" | "LMV_TR" | "TRANS" | "HMV" | "HGMV" | "MGV";

export type BackendTripLifecycle = "DRAFT" | "DISPATCHED" | "COMPLETED" | "CANCELLED";
export type DisplayTripStatus = "Draft" | "Dispatched" | "Completed" | "Cancelled";
export type TripStatus = BackendTripLifecycle | DisplayTripStatus;

export type BackendMaintenanceStatus = "SCHEDULED" | "IN_SHOP" | "COMPLETED";
export type DisplayMaintenanceStatus = "In Shop" | "Completed" | "Scheduled";
export type MaintenanceStatus = BackendMaintenanceStatus | DisplayMaintenanceStatus;

export type ServiceType =
  | "OIL_CHANGE"
  | "TYRE_ROTATION"
  | "BRAKE_SERVICE"
  | "ENGINE_SERVICE"
  | "GENERAL_INSPECTION"
  | "OTHER";

export type ExpenseType = "TOLL" | "OTHER" | "MAINTENANCE";

export interface PagedResponse<T> {
  content: T[];
  page: {
    size: number;
    number: number;
    totalElements: number;
    totalPages: number;
  };
}

export interface Vehicle {
  id: number;
  regId: string;
  model: string;
  type: string;
  maxLoad: number;
  odometer: number;
  acquisitionCost: number;
  status: VehicleStatus;
  region?: string | null;
}

export interface VehicleCost {
  vehicleId: number;
  regId: string;
  model: string;
  fuelCost: number;
  maintenanceCost: number;
  totalOperationalCost: number;
}

export interface VehicleDocument {
  id: number;
  vehicleId: number;
  fileName: string;
  contentType: string;
  fileSize: number;
  uploadedAt: string;
}

export interface Driver {
  id: number;
  name: string;
  licenseNo: string;
  category: LicenseCategory;
  expiry: string;
  contact: number;
  safetyScore: number;
  status: DriverStatus;
  tripCompletionPct?: number;
}

export interface DriverStatusSummary {
  available: number;
  on_trip: number;
  off_duty: number;
  suspended: number;
}

export interface Trip {
  id: number;
  source: string;
  destination: string;
  vehicleId: number;
  vehicleName?: string | null;
  driverId: number;
  driverName?: string | null;
  weight: number;
  plannedDistance: number;
  lifecycle: TripStatus;
  finalOdometer?: number | null;
  fuelConsumed?: number | null;
  revenue?: number | null;
  dispatchedAt?: string | null;
  completedAt?: string | null;
  eta?: string | null;
  originLat?: number | null;
  originLon?: number | null;
  destinationLat?: number | null;
  destinationLon?: number | null;
}

export type VehicleTrackingStatus = "MOVING" | "HALTED" | "LOCATION_STALE";

export type JourneyProgressStatus =
  | "DEPARTED"
  | "IN_TRANSIT"
  | "HALFWAY"
  | "APPROACHING_DESTINATION"
  | "ARRIVED";

export interface RoutePoint {
  lat: number;
  lon: number;
}

export interface GeoContext {
  city?: string | null;
  region?: string | null;
  nearbyLandmark?: string | null;
  origin?: string | null;
  destination?: string | null;
}

export interface TrackingSnapshot {
  vehicleId: number;
  vehicleRegId?: string | null;
  vehicleModel?: string | null;
  tripId?: number | null;
  latitude: number;
  longitude: number;
  speed: number;
  heading?: number | null;
  ignitionStatus?: boolean | null;
  lastGpsTimestamp?: string | null;
  lastServerTimestamp?: string | null;
  trackingStatus: VehicleTrackingStatus;
  journeyProgressStatus: JourneyProgressStatus;
  remainingDistanceKm?: number | null;
  totalRouteDistanceKm?: number | null;
  eta?: string | null;
  routeFallback: boolean;
  stale: boolean;
  staleMessage?: string | null;
  originLat?: number | null;
  originLon?: number | null;
  destinationLat?: number | null;
  destinationLon?: number | null;
  routePolyline: RoutePoint[];
  geoContext?: GeoContext | null;
}

export interface TrackingHistoryPoint {
  id: number;
  vehicleId: number;
  tripId: number;
  latitude: number;
  longitude: number;
  speed: number;
  heading?: number | null;
  ignitionStatus?: boolean | null;
  trackingStatus: VehicleTrackingStatus;
  journeyProgressStatus: JourneyProgressStatus;
  remainingDistanceKm?: number | null;
  gpsTimestamp: string;
}

export interface MaintenanceRecord {
  id: number;
  vehicleId: number;
  vehicleName: string;
  serviceType: ServiceType | string;
  description?: string | null;
  cost: number;
  status: MaintenanceStatus;
  scheduledDate?: string | null;
  openedAt?: string | null;
  closedAt?: string | null;
}

export interface FuelLog {
  id: number;
  vehicleId: number;
  vehicleName: string;
  date: string;
  liters: number;
  cost: number;
  odometer?: number | null;
}

export interface Expense {
  id: number;
  vehicleId?: number | null;
  vehicleName?: string | null;
  tripId?: number | null;
  maintenanceLogId?: number | null;
  type: ExpenseType;
  amount: number;
  date: string;
  description?: string | null;
}

export interface DashboardSummary {
  activeVehicles: number;
  availableVehicles: number;
  vehiclesInMaintenance: number;
  activeTrips: number;
  pendingTrips: number;
  driversOnDuty: number;
  fleetUtilizationPct: number;
  vehicleStatusBreakdown: Record<string, number>;
}

export interface AnalyticsKPIs {
  fuelEfficiencyKmPerL: number;
  fleetUtilizationPct: number;
  operationalCost: number;
  vehicleRoiPct: number;
}

export interface MonthlyRevenuePoint {
  month: string;
  revenue: number;
}

export interface CostliestVehicle {
  vehicleName: string;
  cost: number;
}

export interface SearchResponse {
  vehicles: Vehicle[];
  drivers: Driver[];
  trips: Trip[];
}

export type BackendRole =
  | "FLEET_MANAGER"
  | "DISPATCHER"
  | "SAFETY_OFFICER"
  | "FINANCIAL_ANALYST";

export type DisplayRole =
  | "Fleet Manager"
  | "Dispatcher"
  | "Safety Officer"
  | "Financial Analyst";

export type Role = BackendRole | DisplayRole;

export interface SessionUser {
  id?: number | string;
  name: string;
  email: string;
  role: Role;
  companyId?: number;
  companyName?: string;
  companyCode?: string;
  password?: string | null;
}

export interface Company {
  id: number;
  companyCode: string;
  name: string;
  contactEmail?: string | null;
  createdAt: string;
}

export type User = SessionUser;

export type RbacPermission = "full" | "view" | "none";

export interface RbacMatrixRow {
  role: Role;
  fleet: RbacPermission;
  drivers: RbacPermission;
  trips: RbacPermission;
  fuelExpenses: RbacPermission;
  analytics: RbacPermission;
}
