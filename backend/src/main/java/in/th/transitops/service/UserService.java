package in.th.transitops.service;

import in.th.transitops.dto.LoginRequest;
import in.th.transitops.dto.RegisterCompanyRequest;
import in.th.transitops.dto.RegisterRequest;
import in.th.transitops.dto.ResetPasswordRequest;
import in.th.transitops.dto.UsersDto;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.InvalidCredentialsException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.CompanyRepository;
import in.th.transitops.repos.UsersRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class UserService implements UserDetailsService {

    private final UsersRepository usersRepository;
    private final CompanyRepository companyRepository;
    private final CompanyService companyService;
    private final SettingsService settingsService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;

    public UserService(
            UsersRepository usersRepository,
            CompanyRepository companyRepository,
            CompanyService companyService,
            SettingsService settingsService,
            PasswordEncoder passwordEncoder,
            PasswordResetService passwordResetService
    ) {
        this.usersRepository = usersRepository;
        this.companyRepository = companyRepository;
        this.companyService = companyService;
        this.settingsService = settingsService;
        this.passwordEncoder = passwordEncoder;
        this.passwordResetService = passwordResetService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return usersRepository.findByEmail(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    public Users registerCompany(RegisterCompanyRequest request) {
        String email = request.email().trim();
        if (usersRepository.existsByEmail(email)) {
            throw new ConflictException("User already exists with email = " + email);
        }

        Company company = new Company();
        company.setName(request.companyName().trim());
        company.setContactEmail(email);
        company.setCompanyCode(companyService.generateUniqueCode());
        company = companyRepository.save(company);

        settingsService.initForCompany(company);

        Users admin = new Users();
        admin.setName(request.name().trim());
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(request.password()));
        admin.setRole(Roles.FLEET_MANAGER);
        admin.setCompany(company);
        return usersRepository.save(admin);
    }

    public Users register(RegisterRequest request) {
        String email = request.email().trim();
        if (usersRepository.existsByEmail(email)) {
            throw new ConflictException("User already exists with email = " + email);
        }
        if (request.companyCode() == null || request.companyCode().isBlank()) {
            throw new BadRequestException("Company code is required");
        }
        String code = request.companyCode().trim().toUpperCase(Locale.ROOT);
        Company company = companyRepository.findByCompanyCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "companyCode", code));

        Users user = new Users();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        // Never accept a client-supplied role; self-signup always creates a safe default.
        user.setRole(Roles.DISPATCHER);
        user.setCompany(company);
        return usersRepository.save(user);
    }

    public Users login(LoginRequest request) {
        Users user = usersRepository.findByEmail(request.email().trim())
                .orElseThrow(() -> new InvalidCredentialsException("Email or Password doesn't match"));
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException("Email or Password doesn't match");
        }
        return user;
    }

    public Users resetPassword(ResetPasswordRequest request) {
        String email = passwordResetService.consumeToken(request.token());
        Users user = usersRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        return usersRepository.save(user);
    }

    public Users findByEmail(String email) {
        return usersRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    public UsersDto fromEntity(Users user) {
        return UsersDto.fromEntity(user);
    }
}
