package in.th.transitops.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "app_settings")
@Getter
@Setter
@NoArgsConstructor
public class AppSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private long id = SINGLETON_ID;

    @Column(name = "depot_name")
    private String depotName = "Central Depot";

    @Column(name = "currency")
    private String currency = "INR";

    @Column(name = "distance_unit")
    private String distanceUnit = "km";

    @Column(name = "rbac_matrix", columnDefinition = "TEXT")
    private String rbacMatrix;
}
