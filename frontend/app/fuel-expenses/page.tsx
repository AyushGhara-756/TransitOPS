"use client";

import { useCallback, useEffect, useState } from "react";
import { TopBar } from "@/components/topbar";
import { StatusBadge } from "@/components/status-badge";
import { LoadingSpinner } from "@/components/LoadingSpinner";
import { Pagination } from "@/components/Pagination";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { formatEnumLabel, toBackendRole } from "@/lib/utils";
import type { Expense, ExpenseType, FuelLog, PagedResponse, Trip, Vehicle } from "@/lib/types";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { fuelLogSchema, expenseSchema } from "@/lib/validations";
import { ArrowUp, ArrowDown, Trash2 } from "lucide-react";

interface FuelLogForm {
  vehicleId: string;
  date: string;
  liters: string;
  cost: string;
  odometer: string;
}

interface ExpenseForm {
  vehicleId: string;
  tripId: string;
  type: ExpenseType;
  amount: string;
  date: string;
  description: string;
}

const emptyFuelLog: FuelLogForm = {
  vehicleId: "",
  date: "",
  liters: "",
  cost: "",
  odometer: "",
};

const emptyExpense: ExpenseForm = {
  vehicleId: "",
  tripId: "",
  type: "TOLL",
  amount: "",
  date: "",
  description: "",
};

export default function FuelExpensesPage() {
  const { user } = useAuth();
  const roleKey = user ? toBackendRole(user.role) : null;
  const canEdit = roleKey === "FLEET_MANAGER" || roleKey === "FINANCIAL_ANALYST";

  const [fuelLogs, setFuelLogs] = useState<FuelLog[]>([]);
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [trips, setTrips] = useState<Trip[]>([]);
  const [totalOperationalCost, setTotalOperationalCost] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [fuelDialogOpen, setFuelDialogOpen] = useState(false);
  const [expenseDialogOpen, setExpenseDialogOpen] = useState(false);
  const [fuelSortBy, setFuelSortBy] = useState("");
  const [fuelSortOrder, setFuelSortOrder] = useState("asc");
  const [expenseSortBy, setExpenseSortBy] = useState("");
  const [expenseSortOrder, setExpenseSortOrder] = useState("asc");
  const [fuelPage, setFuelPage] = useState(1);
  const [expensePage, setExpensePage] = useState(1);
  const pageSize = 10;

  const fuelForm = useForm<FuelLogForm>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(fuelLogSchema) as any,
    defaultValues: emptyFuelLog,
  });

  const expenseForm = useForm<ExpenseForm>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(expenseSchema) as any,
    defaultValues: emptyExpense,
  });

  const fetchAll = useCallback(() => {
    setFuelPage(1);
    setExpensePage(1);
    setLoading(true);
    setError(null);
    Promise.all([
      apiFetch<FuelLog[]>(API_ENDPOINTS.fuelLogs.list, {
        params: {
          search: search || undefined,
          sort_by: fuelSortBy || undefined,
          sort_order: fuelSortOrder,
        },
      }),
      apiFetch<Expense[]>(API_ENDPOINTS.expenses.list, {
        params: {
          search: search || undefined,
          sort_by: expenseSortBy || undefined,
          sort_order: expenseSortOrder,
        },
      }),
      apiFetch<{ totalOperationalCost: number }>(API_ENDPOINTS.expenses.summary),
    ])
      .then(([fuel, exp, summary]) => {
        setFuelLogs(fuel);
        setExpenses(exp);
        setTotalOperationalCost(summary.totalOperationalCost);
      })
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load fuel & expenses"))
      .finally(() => setLoading(false));
  }, [search, fuelSortBy, fuelSortOrder, expenseSortBy, expenseSortOrder]);

  useEffect(() => {
    fetchAll();
  }, [fetchAll]);

  useEffect(() => {
    apiFetch<PagedResponse<Vehicle>>(API_ENDPOINTS.vehicles.list, { params: { size: 100 } })
      .then((res) => setVehicles(res.content ?? []))
      .catch(() => {});
    apiFetch<PagedResponse<Trip>>(API_ENDPOINTS.trips.list, { params: { size: 100 } })
      .then((res) => setTrips(res.content ?? []))
      .catch(() => {});
  }, []);

  function handleFuelSort(column: string) {
    if (fuelSortBy === column) {
      setFuelSortOrder((prev) => (prev === "asc" ? "desc" : "asc"));
    } else {
      setFuelSortBy(column);
      setFuelSortOrder("asc");
    }
    setFuelPage(1);
  }

  function handleExpenseSort(column: string) {
    if (expenseSortBy === column) {
      setExpenseSortOrder((prev) => (prev === "asc" ? "desc" : "asc"));
    } else {
      setExpenseSortBy(column);
      setExpenseSortOrder("asc");
    }
    setExpensePage(1);
  }

  function SortIcon({
    column,
    sortBy,
    sortOrder,
  }: {
    column: string;
    sortBy: string;
    sortOrder: string;
  }) {
    if (sortBy !== column) return null;
    return sortOrder === "asc" ? (
      <ArrowUp className="inline h-3 w-3" />
    ) : (
      <ArrowDown className="inline h-3 w-3" />
    );
  }

  async function handleLogFuel(data: FuelLogForm) {
    try {
      await apiFetch(API_ENDPOINTS.fuelLogs.list, {
        method: "POST",
        body: JSON.stringify({
          vehicleId: Number(data.vehicleId),
          date: data.date,
          liters: Number(data.liters),
          cost: Number(data.cost),
          odometer: data.odometer ? Number(data.odometer) : undefined,
        }),
      });
      fuelForm.reset(emptyFuelLog);
      setFuelDialogOpen(false);
      fetchAll();
    } catch (err) {
      fuelForm.setError("root", {
        message: err instanceof Error ? err.message : "Could not log fuel",
      });
    }
  }

  async function handleAddExpense(data: ExpenseForm) {
    try {
      await apiFetch(API_ENDPOINTS.expenses.list, {
        method: "POST",
        body: JSON.stringify({
          vehicleId: data.vehicleId ? Number(data.vehicleId) : undefined,
          tripId: data.tripId ? Number(data.tripId) : undefined,
          type: data.type,
          amount: Number(data.amount),
          date: data.date,
          description: data.description?.trim() || undefined,
        }),
      });
      expenseForm.reset(emptyExpense);
      setExpenseDialogOpen(false);
      fetchAll();
    } catch (err) {
      expenseForm.setError("root", {
        message: err instanceof Error ? err.message : "Could not add expense",
      });
    }
  }

  async function handleDeleteFuelLog(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.fuelLogs.byId(id), { method: "DELETE" });
      fetchAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete fuel log");
    }
  }

  async function handleDeleteExpense(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.expenses.byId(id), { method: "DELETE" });
      fetchAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete expense");
    }
  }

  return (
    <div>
      <TopBar onSearch={setSearch} searchPlaceholder="Search fuel & expenses..." />

      <div className="p-6 space-y-6">
        {totalOperationalCost !== null && (
          <div className="rounded-md border border-orange-500/20 bg-orange-500/5 px-4 py-3">
            <p className="text-sm text-muted-foreground">Total Operational Cost (Fuel + Maintenance)</p>
            <p className="text-2xl font-bold text-foreground">
              ₹{Number(totalOperationalCost).toLocaleString()}
            </p>
          </div>
        )}

        {canEdit && (
          <div className="flex justify-end gap-2">
            <Dialog open={fuelDialogOpen} onOpenChange={setFuelDialogOpen}>
              <DialogTrigger render={<Button />}>+ Log Fuel</DialogTrigger>
              <DialogContent>
                <DialogHeader>
                  <DialogTitle>Log Fuel</DialogTitle>
                </DialogHeader>
                <form onSubmit={fuelForm.handleSubmit(handleLogFuel)} className="space-y-3">
                  {fuelForm.formState.errors.root && (
                    <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                      {fuelForm.formState.errors.root.message}
                    </div>
                  )}
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Vehicle</label>
                    <Select
                      value={fuelForm.watch("vehicleId")}
                      onValueChange={(v) => fuelForm.setValue("vehicleId", v ?? "")}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue placeholder="Select vehicle" />
                      </SelectTrigger>
                      <SelectContent>
                        {vehicles.map((v) => (
                          <SelectItem key={v.id} value={String(v.id)}>
                            {v.regId} · {v.model}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    {fuelForm.formState.errors.vehicleId && (
                      <p className="text-xs text-red-500">
                        {fuelForm.formState.errors.vehicleId.message}
                      </p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Date</label>
                    <Input type="date" {...fuelForm.register("date")} />
                    {fuelForm.formState.errors.date && (
                      <p className="text-xs text-red-500">
                        {fuelForm.formState.errors.date.message}
                      </p>
                    )}
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Liters</label>
                      <Input type="number" step="0.01" {...fuelForm.register("liters")} />
                      {fuelForm.formState.errors.liters && (
                        <p className="text-xs text-red-500">
                          {fuelForm.formState.errors.liters.message}
                        </p>
                      )}
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Cost (₹)</label>
                      <Input type="number" step="0.01" {...fuelForm.register("cost")} />
                      {fuelForm.formState.errors.cost && (
                        <p className="text-xs text-red-500">
                          {fuelForm.formState.errors.cost.message}
                        </p>
                      )}
                    </div>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Odometer (optional)</label>
                    <Input type="number" step="0.01" {...fuelForm.register("odometer")} />
                    {fuelForm.formState.errors.odometer && (
                      <p className="text-xs text-red-500">
                        {fuelForm.formState.errors.odometer.message}
                      </p>
                    )}
                  </div>
                  <Button type="submit" className="w-full" disabled={fuelForm.formState.isSubmitting}>
                    Save
                  </Button>
                </form>
              </DialogContent>
            </Dialog>

            <Dialog open={expenseDialogOpen} onOpenChange={setExpenseDialogOpen}>
              <DialogTrigger render={<Button variant="outline" />}>+ Add Expense</DialogTrigger>
              <DialogContent>
                <DialogHeader>
                  <DialogTitle>Add Expense</DialogTitle>
                </DialogHeader>
                <form onSubmit={expenseForm.handleSubmit(handleAddExpense)} className="space-y-3">
                  {expenseForm.formState.errors.root && (
                    <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                      {expenseForm.formState.errors.root.message}
                    </div>
                  )}
                  <div className="grid grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Type</label>
                      <Select
                        value={expenseForm.watch("type")}
                        onValueChange={(v) =>
                          expenseForm.setValue("type", (v ?? "TOLL") as ExpenseType)
                        }
                      >
                        <SelectTrigger className="w-full">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="TOLL">Toll</SelectItem>
                          <SelectItem value="OTHER">Other</SelectItem>
                          <SelectItem value="MAINTENANCE">Maintenance</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Date</label>
                      <Input type="date" {...expenseForm.register("date")} />
                      {expenseForm.formState.errors.date && (
                        <p className="text-xs text-red-500">
                          {expenseForm.formState.errors.date.message}
                        </p>
                      )}
                    </div>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Vehicle (optional)</label>
                    <Select
                      value={expenseForm.watch("vehicleId")}
                      onValueChange={(v) => expenseForm.setValue("vehicleId", v ?? "")}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue placeholder="Select vehicle" />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="">None</SelectItem>
                        {vehicles.map((v) => (
                          <SelectItem key={v.id} value={String(v.id)}>
                            {v.regId} · {v.model}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Trip (optional)</label>
                    <Select
                      value={expenseForm.watch("tripId")}
                      onValueChange={(v) => expenseForm.setValue("tripId", v ?? "")}
                    >
                      <SelectTrigger className="w-full">
                        <SelectValue placeholder="Select trip" />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="">None</SelectItem>
                        {trips.map((t) => (
                          <SelectItem key={t.id} value={String(t.id)}>
                            #{t.id} · {t.source} → {t.destination}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Amount (₹)</label>
                    <Input type="number" step="0.01" {...expenseForm.register("amount")} />
                    {expenseForm.formState.errors.amount && (
                      <p className="text-xs text-red-500">
                        {expenseForm.formState.errors.amount.message}
                      </p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Description (optional)</label>
                    <Input placeholder="Highway toll / parking / misc" {...expenseForm.register("description")} />
                  </div>
                  <Button type="submit" className="w-full" disabled={expenseForm.formState.isSubmitting}>
                    Save
                  </Button>
                </form>
              </DialogContent>
            </Dialog>
          </div>
        )}

        {error && (
          <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
            {error}
          </div>
        )}

        {/* Fuel logs (desktop) */}
        <div className="hidden rounded-md border border-border bg-card md:block">
          <div className="border-b border-border px-4 py-3">
            <h3 className="text-sm font-medium text-foreground">Fuel Logs</h3>
          </div>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Vehicle</TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleFuelSort("date")}
                  onKeyDown={(e) => e.key === "Enter" && handleFuelSort("date")}
                >
                  Date <SortIcon column="date" sortBy={fuelSortBy} sortOrder={fuelSortOrder} />
                </TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleFuelSort("liters")}
                  onKeyDown={(e) => e.key === "Enter" && handleFuelSort("liters")}
                >
                  Liters <SortIcon column="liters" sortBy={fuelSortBy} sortOrder={fuelSortOrder} />
                </TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleFuelSort("cost")}
                  onKeyDown={(e) => e.key === "Enter" && handleFuelSort("cost")}
                >
                  Cost <SortIcon column="cost" sortBy={fuelSortBy} sortOrder={fuelSortOrder} />
                </TableHead>
                <TableHead>Odometer</TableHead>
                {canEdit && <TableHead>Action</TableHead>}
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 6 : 5}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : fuelLogs.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 6 : 5} className="text-center text-muted-foreground">
                    No fuel logs found
                  </TableCell>
                </TableRow>
              ) : (
                fuelLogs.slice((fuelPage - 1) * pageSize, fuelPage * pageSize).map((f) => (
                  <TableRow key={f.id}>
                    <TableCell>{f.vehicleName}</TableCell>
                    <TableCell>{f.date}</TableCell>
                    <TableCell>{f.liters} L</TableCell>
                    <TableCell>₹{Number(f.cost).toLocaleString()}</TableCell>
                    <TableCell>{f.odometer != null ? Number(f.odometer).toLocaleString() : "—"}</TableCell>
                    {canEdit && (
                      <TableCell>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleDeleteFuelLog(f.id)}
                          title="Delete"
                        >
                          <Trash2 className="h-4 w-4 text-red-500" />
                        </Button>
                      </TableCell>
                    )}
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
          <Pagination
            currentPage={fuelPage}
            totalPages={Math.max(1, Math.ceil(fuelLogs.length / pageSize))}
            onPageChange={setFuelPage}
          />
        </div>

        {/* Fuel logs (mobile) */}
        <div className="space-y-3 md:hidden">
          <h3 className="text-sm font-medium text-foreground">Fuel Logs</h3>
          {loading ? (
            Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-20 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : fuelLogs.length === 0 ? (
            <p className="py-4 text-center text-sm text-muted-foreground">No fuel logs found</p>
          ) : (
            fuelLogs.slice((fuelPage - 1) * pageSize, fuelPage * pageSize).map((f) => (
              <div key={f.id} className="rounded-md border border-border bg-card p-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-foreground">{f.vehicleName}</span>
                  <span className="text-xs text-muted-foreground">{f.date}</span>
                </div>
                <div className="mt-1 flex items-center justify-between text-xs text-muted-foreground">
                  <span>{f.liters} L</span>
                  <span>₹{Number(f.cost).toLocaleString()}</span>
                </div>
              </div>
            ))
          )}
          <Pagination
            currentPage={fuelPage}
            totalPages={Math.max(1, Math.ceil(fuelLogs.length / pageSize))}
            onPageChange={setFuelPage}
          />
        </div>

        {/* Other expenses (desktop) */}
        <div className="hidden rounded-md border border-border bg-card md:block">
          <div className="border-b border-border px-4 py-3">
            <h3 className="text-sm font-medium text-foreground">Other Expenses (Toll / Misc)</h3>
          </div>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleExpenseSort("date")}
                  onKeyDown={(e) => e.key === "Enter" && handleExpenseSort("date")}
                >
                  Date <SortIcon column="date" sortBy={expenseSortBy} sortOrder={expenseSortOrder} />
                </TableHead>
                <TableHead>Type</TableHead>
                <TableHead>Vehicle</TableHead>
                <TableHead>Trip</TableHead>
                <TableHead>Description</TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleExpenseSort("amount")}
                  onKeyDown={(e) => e.key === "Enter" && handleExpenseSort("amount")}
                >
                  Amount <SortIcon column="amount" sortBy={expenseSortBy} sortOrder={expenseSortOrder} />
                </TableHead>
                {canEdit && <TableHead>Action</TableHead>}
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 7 : 6}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : expenses.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 7 : 6} className="text-center text-muted-foreground">
                    No expenses found
                  </TableCell>
                </TableRow>
              ) : (
                expenses.slice((expensePage - 1) * pageSize, expensePage * pageSize).map((e) => (
                  <TableRow key={e.id}>
                    <TableCell>{e.date}</TableCell>
                    <TableCell>
                      <StatusBadge status={formatEnumLabel(e.type)} />
                    </TableCell>
                    <TableCell>{e.vehicleName ?? "—"}</TableCell>
                    <TableCell>{e.tripId != null ? `#${e.tripId}` : "—"}</TableCell>
                    <TableCell>{e.description || "—"}</TableCell>
                    <TableCell>₹{Number(e.amount).toLocaleString()}</TableCell>
                    {canEdit && (
                      <TableCell>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleDeleteExpense(e.id)}
                          title="Delete"
                        >
                          <Trash2 className="h-4 w-4 text-red-500" />
                        </Button>
                      </TableCell>
                    )}
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
          <Pagination
            currentPage={expensePage}
            totalPages={Math.max(1, Math.ceil(expenses.length / pageSize))}
            onPageChange={setExpensePage}
          />
        </div>

        {/* Other expenses (mobile) */}
        <div className="space-y-3 md:hidden">
          <h3 className="text-sm font-medium text-foreground">Other Expenses (Toll / Misc)</h3>
          {loading ? (
            Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-28 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : expenses.length === 0 ? (
            <p className="py-4 text-center text-sm text-muted-foreground">No expenses found</p>
          ) : (
            expenses.slice((expensePage - 1) * pageSize, expensePage * pageSize).map((e) => (
              <div key={e.id} className="rounded-md border border-border bg-card p-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-foreground">
                    {formatEnumLabel(e.type)} · {e.date}
                  </span>
                  <span className="text-sm font-medium text-foreground">
                    ₹{Number(e.amount).toLocaleString()}
                  </span>
                </div>
                <p className="mt-1 text-xs text-muted-foreground">
                  {e.vehicleName ?? "No vehicle"} {e.tripId != null ? `· Trip #${e.tripId}` : ""}
                </p>
                {e.description && (
                  <p className="mt-0.5 text-xs text-muted-foreground">{e.description}</p>
                )}
              </div>
            ))
          )}
          <Pagination
            currentPage={expensePage}
            totalPages={Math.max(1, Math.ceil(expenses.length / pageSize))}
            onPageChange={setExpensePage}
          />
        </div>
      </div>
    </div>
  );
}
