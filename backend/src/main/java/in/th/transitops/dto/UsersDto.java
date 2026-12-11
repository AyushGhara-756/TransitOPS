package in.th.transitops.dto;

import in.th.transitops.entity.Company;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;

public record UsersDto(
        long id,
        String name,
        String email,
        Roles role,
        long companyId,
        String companyName,
        String companyCode
) {
    public static UsersDto fromEntity(Users user) {
        Company company = user.getCompany();
        return new UsersDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                company != null ? company.getId() : 0L,
                company != null ? company.getName() : null,
                company != null ? company.getCompanyCode() : null
        );
    }
}
