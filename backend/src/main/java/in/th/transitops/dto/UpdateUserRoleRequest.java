package in.th.transitops.dto;

import in.th.transitops.enums.Roles;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(
        @NotNull(message = "Role is required") Roles role
) {
}
