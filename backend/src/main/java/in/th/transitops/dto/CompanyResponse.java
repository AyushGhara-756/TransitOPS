package in.th.transitops.dto;

import in.th.transitops.entity.Company;

import java.time.Instant;

public record CompanyResponse(
        long id,
        String companyCode,
        String name,
        String contactEmail,
        Instant createdAt
) {
    public static CompanyResponse fromEntity(Company company) {
        return new CompanyResponse(
                company.getId(),
                company.getCompanyCode(),
                company.getName(),
                company.getContactEmail(),
                company.getCreatedAt()
        );
    }
}
