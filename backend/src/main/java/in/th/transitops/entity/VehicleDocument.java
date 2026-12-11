package in.th.transitops.entity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;

import java.time.Instant;

@Document(collection = "vehicle_documents")
@Getter
@Setter
@NoArgsConstructor
public class VehicleDocument {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @Indexed
    private long vehicleId;

    @DocumentReference
    @NotNull
    private Vehicle vehicle;

    @NotBlank
    private String fileName;

    private String contentType;

    private long fileSize;

    private byte[] content;

    private Instant uploadedAt;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
        this.vehicleId = vehicle != null ? vehicle.getId() : 0L;
    }
}
