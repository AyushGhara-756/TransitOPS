package in.th.transitops.dto;

public record ReminderResponse(
        int expiringDrivers,
        boolean emailSent,
        String message
) {
}
