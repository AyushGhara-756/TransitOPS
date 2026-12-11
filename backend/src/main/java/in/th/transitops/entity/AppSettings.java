package in.th.transitops.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "app_settings")
@Getter
@Setter
@NoArgsConstructor
public class AppSettings {

    @Id
    private long id;

    @Indexed(unique = true)
    private long companyId;

    private String depotName = "Central Depot";

    private String currency = "INR";

    private String distanceUnit = "km";

    private String rbacMatrix;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }
}
