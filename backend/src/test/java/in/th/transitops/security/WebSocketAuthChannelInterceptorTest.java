package in.th.transitops.security;

import in.th.transitops.entity.Company;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.Roles;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.service.JWTService;
import in.th.transitops.service.TokenBlacklistService;
import in.th.transitops.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthChannelInterceptorTest {

    @Mock
    private JWTService jwtService;
    @Mock
    private UserService userService;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private MessageChannel channel;

    private WebSocketAuthChannelInterceptor interceptor;
    private Users companyAUser;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthChannelInterceptor(
                jwtService, userService, tokenBlacklistService, vehicleRepository);

        Company companyA = new Company();
        companyA.setId(1L);
        companyAUser = new Users();
        companyAUser.setId(10L);
        companyAUser.setEmail("alice@alpha.test");
        companyAUser.setRole(Roles.DISPATCHER);
        companyAUser.setCompany(companyA);
    }

    @Test
    void rejectsUnauthenticatedConnectFrame() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(msg, channel));
    }

    @Test
    void authenticatesValidJwtOnConnectFrame() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer valid-jwt");
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(tokenBlacklistService.isRevoked("valid-jwt")).thenReturn(false);
        when(jwtService.extractUserName("valid-jwt")).thenReturn("alice@alpha.test");
        when(jwtService.validateAccessToken("valid-jwt", null)).thenReturn(true);
        when(userService.loadUserByUsername("alice@alpha.test")).thenReturn(companyAUser);
        when(jwtService.extractCompanyId("valid-jwt")).thenReturn(1L);
        when(jwtService.validateAccessToken("valid-jwt", companyAUser)).thenReturn(true);

        interceptor.preSend(msg, channel);
        assertThat(accessor.getUser()).isNotNull();
    }

    @Test
    void authorizesOwnCompanyVehicleAndRejectsOtherCompanyVehicleSubscription() {
        when(vehicleRepository.existsByIdAndCompanyId(42L, 1L)).thenReturn(true);
        when(vehicleRepository.existsByIdAndCompanyId(99L, 1L)).thenReturn(false);

        StompHeaderAccessor allowedAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        allowedAccessor.setDestination("/topic/tracking/42");
        allowedAccessor.setUser(new UsernamePasswordAuthenticationToken(
                companyAUser, null, companyAUser.getAuthorities()));
        Message<byte[]> allowedMsg = MessageBuilder.createMessage(new byte[0], allowedAccessor.getMessageHeaders());

        assertThat(interceptor.preSend(allowedMsg, channel)).isNotNull();

        StompHeaderAccessor forbiddenAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        forbiddenAccessor.setDestination("/topic/tracking/99");
        forbiddenAccessor.setUser(new UsernamePasswordAuthenticationToken(
                companyAUser, null, companyAUser.getAuthorities()));
        Message<byte[]> forbiddenMsg = MessageBuilder.createMessage(new byte[0], forbiddenAccessor.getMessageHeaders());

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(forbiddenMsg, channel));
    }
}
