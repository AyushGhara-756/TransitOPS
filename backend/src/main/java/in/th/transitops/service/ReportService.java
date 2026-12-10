package in.th.transitops.service;

import in.th.transitops.dto.AnalyticsKpisResponse;
import in.th.transitops.dto.CostliestVehicle;
import in.th.transitops.dto.MonthlyRevenuePoint;
import in.th.transitops.dto.VehicleCostResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final AnalyticsService analyticsService;

    public byte[] exportCsv() {
        AnalyticsKpisResponse kpis = analyticsService.kpis();
        List<MonthlyRevenuePoint> monthlyRevenue = analyticsService.monthlyRevenue();
        List<CostliestVehicle> costliestVehicles = analyticsService.topCostliestVehicles(10);
        List<VehicleCostResponse> vehicleCosts = analyticsService.vehicleCosts();

        StringBuilder csv = new StringBuilder();
        line(csv, "TransitOps Analytics Report");
        line(csv, "Generated At", Instant.now().toString());
        line(csv);

        line(csv, "Metric", "Value");
        line(csv, "Fuel Efficiency (km/l)", kpis.fuelEfficiencyKmPerL().toPlainString());
        line(csv, "Fleet Utilization (%)", kpis.fleetUtilizationPct().toPlainString());
        line(csv, "Operational Cost", kpis.operationalCost().toPlainString());
        line(csv, "Vehicle ROI (%)", kpis.vehicleRoiPct().toPlainString());
        line(csv);

        line(csv, "Month", "Revenue");
        for (MonthlyRevenuePoint point : monthlyRevenue) {
            line(csv, point.month(), point.revenue().toPlainString());
        }
        line(csv);

        line(csv, "Top Costliest Vehicles");
        line(csv, "Vehicle", "Cost");
        for (CostliestVehicle vehicle : costliestVehicles) {
            line(csv, vehicle.vehicleName(), vehicle.cost().toPlainString());
        }
        line(csv);

        line(csv, "Vehicle Costs");
        line(csv, "Vehicle ID", "Registration", "Model", "Fuel Cost", "Maintenance Cost", "Total Operational Cost");
        for (VehicleCostResponse vehicle : vehicleCosts) {
            line(csv,
                    Long.toString(vehicle.vehicleId()),
                    vehicle.regId(),
                    vehicle.model(),
                    vehicle.fuelCost().toPlainString(),
                    vehicle.maintenanceCost().toPlainString(),
                    vehicle.totalOperationalCost().toPlainString());
        }
        line(csv);

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void line(StringBuilder builder, String... values) {
        builder.append(Arrays.stream(values)
                        .map(ReportService::csvValue)
                        .collect(Collectors.joining(",")))
                .append("\r\n");
    }

    private static String csvValue(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"")
                || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
