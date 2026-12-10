package in.th.transitops.dto;

import in.th.transitops.entity.Expense;
import in.th.transitops.enums.ExpenseType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseResponse(
        long id,
        Long vehicleId,
        String vehicleName,
        Long tripId,
        Long maintenanceLogId,
        ExpenseType type,
        BigDecimal amount,
        LocalDate date,
        String description
) {
    public static ExpenseResponse fromEntity(Expense expense) {
        String vehicleName = expense.getVehicle() == null
                ? null
                : expense.getVehicle().getRegId() + " · " + expense.getVehicle().getModel();
        return new ExpenseResponse(
                expense.getId(),
                expense.getVehicle() == null ? null : expense.getVehicle().getId(),
                vehicleName,
                expense.getTrip() == null ? null : expense.getTrip().getId(),
                expense.getMaintenanceLog() == null ? null : expense.getMaintenanceLog().getId(),
                expense.getType(),
                expense.getAmount(),
                expense.getDate(),
                expense.getDescription()
        );
    }
}
