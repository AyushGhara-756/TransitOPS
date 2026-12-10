package in.th.transitops.dto;

import in.th.transitops.entity.AppSettings;

public record SettingsResponse(
        String depotName,
        String currency,
        String distanceUnit
) {
    public static SettingsResponse fromEntity(AppSettings settings) {
        return new SettingsResponse(
                settings.getDepotName(),
                settings.getCurrency(),
                settings.getDistanceUnit()
        );
    }
}
