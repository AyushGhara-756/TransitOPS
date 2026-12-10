package in.th.transitops.repos;

import in.th.transitops.entity.FuelLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface FuelLogRepository extends JpaRepository<FuelLog, Long>, JpaSpecificationExecutor<FuelLog> {

    @Query("SELECT COALESCE(SUM(f.cost), 0) FROM FuelLog f")
    BigDecimal sumCost();

    @Query("SELECT COALESCE(SUM(f.liters), 0) FROM FuelLog f")
    BigDecimal sumLiters();

    @Query("SELECT COALESCE(SUM(f.cost), 0) FROM FuelLog f WHERE f.vehicle.id = :vehicleId")
    BigDecimal sumCostByVehicle(@Param("vehicleId") long vehicleId);
}
