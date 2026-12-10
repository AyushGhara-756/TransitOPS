package in.th.transitops.dto;

public record RbacMatrixRow(
        String role,
        String fleet,
        String drivers,
        String trips,
        String fuelExpenses,
        String analytics
) {
}
