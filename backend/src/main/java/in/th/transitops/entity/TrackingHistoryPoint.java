package in.th.transitops.entity;

import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.VehicleTrackingStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "tracking_history")
@CompoundIndexes({
        @CompoundIndex(name = "trip_gps_ts_idx", def = "{'tripId': 1, 'gpsTimestamp': 1}", unique = true),
        @CompoundIndex(name = "company_vehicle_ts_idx", def = "{'companyId': 1, 'vehicleId': 1, 'gpsTimestamp': -1}")
})
@Getter
@Setter
@NoArgsConstructor
public class TrackingHistoryPoint {

    @Id
    private long id;

    @Indexed
    private long companyId;

    private long vehicleId;

    private long tripId;

    private double latitude;

    private double longitude;

    private double speed;

    private Double heading;

    private Boolean ignitionStatus;

    private VehicleTrackingStatus trackingStatus;

    private JourneyProgressStatus journeyProgressStatus;

    private Double remainingDistanceKm;

    private Instant gpsTimestamp;

    @Indexed(expireAfter = "90d")
    private Instant recordedAt;
}
