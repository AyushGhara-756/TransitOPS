package in.th.transitops.dto;

public record GeoContextDto(
        String city,
        String region,
        String nearbyLandmark,
        String origin,
        String destination
) {
}
