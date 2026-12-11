package in.th.transitops.service;

import in.th.transitops.dto.CompanyResponse;
import in.th.transitops.dto.CompanyUpdateRequest;
import in.th.transitops.dto.CompanyUserRequest;
import in.th.transitops.dto.UpdateUserRoleRequest;
import in.th.transitops.dto.UsersDto;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.CompanyRepository;
import in.th.transitops.repos.UsersRepository;
import in.th.transitops.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final UsersRepository usersRepository;
    private final PasswordEncoder passwordEncoder;
    private final TenantContext tenantContext;

    public CompanyResponse getCurrentCompany() {
        return CompanyResponse.fromEntity(tenantContext.currentCompany());
    }

    public CompanyResponse updateCurrentCompany(CompanyUpdateRequest request) {
        Company company = companyRepository.findById(tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company", tenantContext.currentCompanyId()));
        if (request.name() != null && !request.name().isBlank()) {
            company.setName(request.name().trim());
        }
        if (request.contactEmail() != null && !request.contactEmail().isBlank()) {
            company.setContactEmail(request.contactEmail().trim());
        }
        return CompanyResponse.fromEntity(companyRepository.save(company));
    }

    public List<UsersDto> listUsers() {
        return usersRepository.findByCompanyIdOrderByIdAsc(tenantContext.currentCompanyId()).stream()
                .map(UsersDto::fromEntity)
                .toList();
    }

    public UsersDto createUser(CompanyUserRequest request) {
        String email = request.email().trim();
        if (usersRepository.existsByEmail(email)) {
            throw new ConflictException("User already exists with email = " + email);
        }
        Company company = tenantContext.currentCompany();
        Users user = new Users();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setCompany(company);
        return UsersDto.fromEntity(usersRepository.save(user));
    }

    public UsersDto updateUserRole(long userId, UpdateUserRoleRequest request) {
        Users target = usersRepository.findByIdAndCompanyId(userId, tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        Users actor = tenantContext.currentUser();
        if (target.getId() == actor.getId() && request.role() != Roles.FLEET_MANAGER) {
            throw new ConflictException("You cannot remove your own Fleet Manager role");
        }
        target.setRole(request.role());
        return UsersDto.fromEntity(usersRepository.save(target));
    }

    public void deleteUser(long userId) {
        Users actor = tenantContext.currentUser();
        if (userId == actor.getId()) {
            throw new ConflictException("You cannot delete your own account");
        }
        Users target = usersRepository.findByIdAndCompanyId(userId, tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        usersRepository.delete(target);
    }

    public String generateUniqueCode() {
        String code;
        do {
            String suffix = UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 8)
                    .toUpperCase(Locale.ROOT);
            code = "COMP-" + suffix;
        } while (companyRepository.existsByCompanyCode(code));
        return code;
    }
}
