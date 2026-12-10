package in.th.transitops.service;

import in.th.transitops.dto.ForgotPasswordResponse;
import in.th.transitops.exception.BadRequestException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PasswordResetService {

    private static final long TOKEN_TTL_MS = 15 * 60 * 1000L;

    private record ResetEntry(String email, Instant expiresAt) {
    }

    private final Map<String, ResetEntry> tokens = new ConcurrentHashMap<>();

    public ForgotPasswordResponse createToken(String email) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, new ResetEntry(email, Instant.now().plusMillis(TOKEN_TTL_MS)));
        return new ForgotPasswordResponse(
                "If an account exists for that email, a reset token has been issued.",
                token
        );
    }

    public String consumeToken(String token) {
        ResetEntry entry = tokens.remove(token);
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Reset token is invalid or has expired");
        }
        return entry.email();
    }
}
