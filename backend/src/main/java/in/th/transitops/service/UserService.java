package in.th.transitops.service;

import in.th.transitops.dto.LoginRequest;
import in.th.transitops.dto.RegisterRequest;
import in.th.transitops.dto.ResetPasswordRequest;
import in.th.transitops.dto.UsersDto;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.InvalidCredentialsException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.UsersRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDetailsService {

    private final UsersRepository usersRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;

    public UserService(
            UsersRepository usersRepository,
            PasswordEncoder passwordEncoder,
            PasswordResetService passwordResetService
    ) {
        this.usersRepository = usersRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordResetService = passwordResetService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return usersRepository.findByEmail(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Transactional
    public Users register(RegisterRequest request) {
        if (usersRepository.existsByEmail(request.email())) {
            throw new ConflictException("User already exists with email = " + request.email());
        }
        Users user = new Users();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        // Never accept a client-supplied role; registration always creates a safe default.
        user.setRole(Roles.DISPATCHER);
        return usersRepository.save(user);
    }

    public Users login(LoginRequest request) {
        Users user = usersRepository.findByEmail(request.email())
                .orElseThrow(() -> new InvalidCredentialsException("Email or Password doesn't match"));
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException("Email or Password doesn't match");
        }
        return user;
    }

    @Transactional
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
