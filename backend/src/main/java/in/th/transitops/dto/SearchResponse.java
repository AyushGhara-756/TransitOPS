package in.th.transitops.dto;

import java.util.List;

public record SearchResponse(
        List<VehicleResponse> vehicles,
        List<DriverResponse> drivers,
        List<TripResponse> trips
) {
}
