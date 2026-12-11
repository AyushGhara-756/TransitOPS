package in.th.transitops.controller;

import in.th.transitops.dto.ForgotPasswordRequest;
import in.th.transitops.dto.ForgotPasswordResponse;
import in.th.transitops.dto.LoginRequest;
import in.th.transitops.dto.MessageResponse;
import in.th.transitops.dto.RefreshRequest;
import in.th.transitops.dto.RegisterCompanyRequest;
import in.th.transitops.dto.RegisterRequest;
import in.th.transitops.dto.ResetPasswordRequest;
import in.th.transitops.dto.TokenResponse;
import in.th.transitops.dto.UsersDto;
import in.th.transitops.entity.Users;
import in.th.transitops.exception.InvalidCredentialsException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.UsersRepository;
import in.th.transitops.service.JWTService;
import in.th.transitops.service.PasswordResetService;
import in.th.transitops.service.TokenBlacklistService;
import in.th.transitops.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;
    private final JWTService jwtService;
    private final UsersRepository usersRepository;
    private final PasswordResetService passwordResetService;
    private final TokenBlacklistService tokenBlacklistService;

    public AuthController(
            UserService userService,
            JWTService jwtService,
            UsersRepository usersRepository,
            PasswordResetService passwordResetService,
            TokenBlacklistService tokenBlacklistService
    ) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.usersRepository = usersRepository;
        this.passwordResetService = passwordResetService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @PostMapping("/register-company")
    public ResponseEntity<UsersDto> registerCompany(@Valid @RequestBody RegisterCompanyRequest request) {
        Users admin = userService.registerCompany(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .headers(tokenHeaders(admin))
                .body(userService.fromEntity(admin));
    }

    @PostMapping("/register")
    public ResponseEntity<UsersDto> register(@Valid @RequestBody RegisterRequest request) {
        Users user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .headers(tokenHeaders(user))
                .body(userService.fromEntity(user));
    }

    @PostMapping("/login")
    public ResponseEntity<UsersDto> login(@Valid @RequestBody LoginRequest request) {
        Users user = userService.login(request);
        return ResponseEntity.ok()
                .headers(tokenHeaders(user))
                .body(userService.fromEntity(user));
    }

    @GetMapping("/me")
    public ResponseEntity<UsersDto> me(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new InvalidCredentialsException("Authentication is required");
        }
        return ResponseEntity.ok(userService.fromEntity(userService.findByEmail(authentication.getName())));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "Refresh_Token", required = false) String refreshTokenHeader,
            @RequestBody(required = false) RefreshRequest body
    ) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            tokenBlacklistService.revoke(authorization.substring(7));
        }
        if (refreshTokenHeader != null && !refreshTokenHeader.isBlank()) {
            tokenBlacklistService.revoke(refreshTokenHeader.trim());
        }
        if (body != null && body.refreshToken() != null && !body.refreshToken().isBlank()) {
            tokenBlacklistService.revoke(body.refreshToken().trim());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        String refreshToken = request.refreshToken();
        if (tokenBlacklistService.isRevoked(refreshToken) || !jwtService.validateRefreshToken(refreshToken)) {
            throw new InvalidCredentialsException("Refresh token is invalid or expired");
        }
        String email = jwtService.extractUserName(refreshToken);
        Users user = usersRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        tokenBlacklistService.revoke(refreshToken);
        TokenResponse tokens = tokensFor(user);
        return ResponseEntity.ok()
                .header("Access_Token", tokens.accessToken())
                .header("Refresh_Token", tokens.refreshToken())
                .body(tokens);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        if (usersRepository.existsByEmail(request.email())) {
            return ResponseEntity.ok(passwordResetService.createToken(request.email()));
        }
        return ResponseEntity.ok(new ForgotPasswordResponse(
                "If an account exists for that email, a reset token has been issued.", null));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return ResponseEntity.ok(new MessageResponse("Password has been reset successfully"));
    }

    private org.springframework.http.HttpHeaders tokenHeaders(Users user) {
        TokenResponse tokens = tokensFor(user);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.add("Access_Token", tokens.accessToken());
        headers.add("Refresh_Token", tokens.refreshToken());
        return headers;
    }

    private TokenResponse tokensFor(Users user) {
        String role = user.getRole().name();
        long companyId = user.getCompany().getId();
        return new TokenResponse(
                jwtService.createAccessToken(user.getEmail(), role, companyId),
                jwtService.createRefreshToken(user.getEmail(), role, companyId)
        );
    }
}
