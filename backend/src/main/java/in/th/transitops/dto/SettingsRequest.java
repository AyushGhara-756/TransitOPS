package in.th.transitops.dto;

public record SettingsRequest(
        String depotName,
        String currency,
        String distanceUnit
) {
}
