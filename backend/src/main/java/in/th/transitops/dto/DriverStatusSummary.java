package in.th.transitops.dto;

public record DriverStatusSummary (
        long available,
        long on_trip,
        long off_duty,
        long suspended
){
}
