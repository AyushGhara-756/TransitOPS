package in.th.transitops.dto;

import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;

public record UsersDto(
        long id,
        String name,
        String email,
        Roles role
) {
    public static UsersDto fromEntity(Users user) {
        return new UsersDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
