package in.th.transitops.dto;

import com.opencsv.bean.CsvBindByName;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class TripCsvRow {

    @CsvBindByName(column = "source")
    private String source;

    @CsvBindByName(column = "destination")
    private String destination;

    @CsvBindByName(column = "vehicleRegId")
    private String vehicleRegId;

    @CsvBindByName(column = "regId")
    private String regId;

    @CsvBindByName(column = "vehicle_id")
    private Long vehicleIdSnake;

    @CsvBindByName(column = "vehicleId")
    private Long vehicleId;

    @CsvBindByName(column = "driverLicenseNo")
    private String driverLicenseNo;

    @CsvBindByName(column = "licenseNo")
    private String licenseNo;

    @CsvBindByName(column = "driver_id")
    private Long driverIdSnake;

    @CsvBindByName(column = "driverId")
    private Long driverId;

    @CsvBindByName(column = "weight")
    private BigDecimal weight;

    @CsvBindByName(column = "cargoWeight")
    private BigDecimal cargoWeight;

    @CsvBindByName(column = "plannedDistance")
    private BigDecimal plannedDistance;

    @CsvBindByName(column = "distance")
    private BigDecimal distance;
}
