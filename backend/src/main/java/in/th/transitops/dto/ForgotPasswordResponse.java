package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ForgotPasswordResponse(
        String message,
        @JsonProperty("reset_token") String resetToken
) {
}
