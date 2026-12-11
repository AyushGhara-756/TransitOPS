package in.th.transitops.security;

import in.th.transitops.entity.Company;
import in.th.transitops.entity.Users;
import in.th.transitops.exception.InvalidCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class TenantContext {

    public Users currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof Users user && user.getCompany() != null) {
            return user;
        }
        throw new InvalidCredentialsException("Authenticated user with a valid company is required");
    }

    public Company currentCompany() {
        return currentUser().getCompany();
    }

    public long currentCompanyId() {
        Users user = currentUser();
        return user.getCompany() != null ? user.getCompany().getId() : user.getCompanyId();
    }
}
