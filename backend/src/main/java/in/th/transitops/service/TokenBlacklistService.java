package in.th.transitops.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {

    private final JWTService jwtService;
    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    public TokenBlacklistService(JWTService jwtService) {
        this.jwtService = jwtService;
    }

    public void revoke(String token) {
        try {
            revoked.put(token, jwtService.extractExpiration(token).toInstant());
        } catch (Exception ignored) {
            // An invalid token cannot be used anyway; nothing to revoke.
        }
    }

    public boolean isRevoked(String token) {
        Instant expiry = revoked.get(token);
        if (expiry == null) {
            return false;
        }
        if (expiry.isBefore(Instant.now())) {
            revoked.remove(token);
            return false;
        }
        return true;
    }
}
