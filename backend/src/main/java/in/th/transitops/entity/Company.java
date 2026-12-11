package in.th.transitops.entity;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "companies")
@Getter
@Setter
@NoArgsConstructor
public class Company {

    @Id
    private long id;

    @Indexed(unique = true)
    @NotBlank
    private String companyCode;

    @NotBlank
    private String name;

    private String contactEmail;

    private Instant createdAt = Instant.now();
}
