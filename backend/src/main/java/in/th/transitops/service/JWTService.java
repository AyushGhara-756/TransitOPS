package in.th.transitops.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JWTService {

    public static final String TOKEN_TYPE_CLAIM = "type";
    public static final String COMPANY_ID_CLAIM = "COMPANY_ID";
    public static final String ACCESS_TYPE = "access";
    public static final String REFRESH_TYPE = "refresh";

    private final SecretKey key;
    private final long accessTtlMs;
    private final long refreshTtlMs;

    public JWTService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-ttl-ms:86400000}") long accessTtlMs,
            @Value("${app.jwt.refresh-ttl-ms:604800000}") long refreshTtlMs
    ) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 bytes long");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlMs = accessTtlMs;
        this.refreshTtlMs = refreshTtlMs;
    }

    public String createAccessToken(String username, String role) {
        return createToken(username, role, null, ACCESS_TYPE, accessTtlMs);
    }

    public String createAccessToken(String username, String role, long companyId) {
        return createToken(username, role, companyId, ACCESS_TYPE, accessTtlMs);
    }

    public String createRefreshToken(String username, String role) {
        return createToken(username, role, null, REFRESH_TYPE, refreshTtlMs);
    }

    public String createRefreshToken(String username, String role, long companyId) {
        return createToken(username, role, companyId, REFRESH_TYPE, refreshTtlMs);
    }

    private String createToken(String username, String role, Long companyId, String type, long ttlMs) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("ROLE", role);
        claims.put(TOKEN_TYPE_CLAIM, type);
        if (companyId != null) {
            claims.put(COMPANY_ID_CLAIM, companyId);
        }
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuedAt(new Date(now))
                .expiration(new Date(now + ttlMs))
                .signWith(key)
                .compact();
    }

    public boolean validateAccessToken(String token, UserDetails user) {
        return validate(token, user, ACCESS_TYPE);
    }

    public boolean validateRefreshToken(String token) {
        return validate(token, null, REFRESH_TYPE);
    }

    public boolean validate(String token, UserDetails user, String expectedType) {
        try {
            String username = extractUserName(token);
            if (user != null && !username.equals(user.getUsername())) {
                return false;
            }
            String type = extractTokenType(token);
            return expectedType.equals(type) && !isTokenExpired(token);
        } catch (Exception ex) {
            return false;
        }
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserName(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("ROLE", String.class));
    }

    public Long extractCompanyId(String token) {
        return extractClaim(token, claims -> {
            Object raw = claims.get(COMPANY_ID_CLAIM);
            return raw instanceof Number number ? number.longValue() : null;
        });
    }

    public String extractTokenType(String token) {
        return extractClaim(token, claims -> claims.get(TOKEN_TYPE_CLAIM, String.class));
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        return claimsResolver.apply(extractAllClaims(token));
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }
}
