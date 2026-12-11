package in.th.transitops.dto;

import jakarta.validation.constraints.Email;

public record CompanyUpdateRequest(
        String name,
        @Email(message = "Contact email is invalid") String contactEmail
) {
}
