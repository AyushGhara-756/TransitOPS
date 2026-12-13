package in.th.transitops.security;

import in.th.transitops.entity.Users;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.service.JWTService;
import in.th.transitops.service.TokenBlacklistService;
import in.th.transitops.service.TrackingService;
import in.th.transitops.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private final JWTService jwtService;
    private final UserService userService;
    private final TokenBlacklistService tokenBlacklistService;
    private final VehicleRepository vehicleRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            String token = extractBearerToken(accessor);
            if (token == null || token.isBlank() || tokenBlacklistService.isRevoked(token)) {
                throw new AccessDeniedException("Valid access token is required for WebSocket connection");
            }
            try {
                String username = jwtService.extractUserName(token);
                if (username == null || !jwtService.validateAccessToken(token, null)) {
                    throw new AccessDeniedException("Invalid WebSocket access token");
                }
                UserDetails userDetails = userService.loadUserByUsername(username);
                Long tokenCompanyId = jwtService.extractCompanyId(token);
                boolean companyMatches = !(userDetails instanceof Users appUser)
                        || tokenCompanyId == null
                        || appUser.getCompanyId() == tokenCompanyId;
                if (!companyMatches || !jwtService.validateAccessToken(token, userDetails)) {
                    throw new AccessDeniedException("Unauthorized WebSocket tenant token");
                }
                accessor.setUser(new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities()));
            } catch (AccessDeniedException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new AccessDeniedException("WebSocket authentication failed", ex);
            }
        } else if (command == StompCommand.SUBSCRIBE) {
            Authentication auth = accessor.getUser() instanceof Authentication a ? a : null;
            if (auth == null || !(auth.getPrincipal() instanceof Users user)) {
                throw new AccessDeniedException("Authentication is required to subscribe to tracking updates");
            }
            String destination = accessor.getDestination();
            authorizeTrackingSubscription(destination, user);
        } else if (command == StompCommand.SEND) {
            if (accessor.getUser() == null) {
                throw new AccessDeniedException("Authentication is required");
            }
        }

        return message;
    }

    public void authorizeTrackingSubscription(String destination, Users user) {
        if (destination == null || !destination.startsWith(TrackingService.TOPIC_PREFIX)) {
            throw new AccessDeniedException("Unauthorized tracking subscription destination");
        }
        String suffix = destination.substring(TrackingService.TOPIC_PREFIX.length());
        long vehicleId;
        try {
            vehicleId = Long.parseLong(suffix);
        } catch (NumberFormatException ex) {
            throw new AccessDeniedException("Invalid vehicle tracking topic");
        }
        if (!vehicleRepository.existsByIdAndCompanyId(vehicleId, user.getCompanyId())) {
            throw new AccessDeniedException("Access denied for vehicle " + vehicleId);
        }
    }

    private String extractBearerToken(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        String tokenHeader = accessor.getFirstNativeHeader("access_token");
        if (tokenHeader != null && !tokenHeader.isBlank()) {
            return tokenHeader.trim();
        }
        return null;
    }
}
