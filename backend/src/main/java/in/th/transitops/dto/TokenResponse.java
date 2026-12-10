package in.th.transitops.dto;

public record TokenResponse(
        String accessToken,
        String refreshToken
) {
}
