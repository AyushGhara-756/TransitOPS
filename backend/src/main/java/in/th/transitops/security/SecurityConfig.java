package in.th.transitops.security;

import in.th.transitops.enums.Roles;
import in.th.transitops.filter.JWTFilter;
import in.th.transitops.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private UserService userDetails;
    @Autowired
    private JWTFilter filter;

    @Bean
    public SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(request -> request
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/ws", "/ws/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Fleet writes
                        .requestMatchers(HttpMethod.POST, "/vehicles", "/vehicles/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PUT, "/vehicles", "/vehicles/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PATCH, "/vehicles", "/vehicles/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.DELETE, "/vehicles", "/vehicles/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())

                        // Driver writes
                        .requestMatchers(HttpMethod.POST, "/drivers", "/drivers/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.SAFETY_OFFICER.name())
                        .requestMatchers(HttpMethod.PUT, "/drivers", "/drivers/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.SAFETY_OFFICER.name())
                        .requestMatchers(HttpMethod.PATCH, "/drivers", "/drivers/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.SAFETY_OFFICER.name())
                        .requestMatchers(HttpMethod.DELETE, "/drivers", "/drivers/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.SAFETY_OFFICER.name())

                        // Dispatch writes
                        .requestMatchers(HttpMethod.POST, "/trips", "/trips/**", "/tracking", "/tracking/**")
                        .hasAnyRole(Roles.DISPATCHER.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PUT, "/trips", "/trips/**")
                        .hasAnyRole(Roles.DISPATCHER.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PATCH, "/trips", "/trips/**")
                        .hasAnyRole(Roles.DISPATCHER.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.DELETE, "/trips", "/trips/**")
                        .hasAnyRole(Roles.DISPATCHER.name(), Roles.FLEET_MANAGER.name())

                        // Maintenance writes
                        .requestMatchers(HttpMethod.POST, "/maintenance", "/maintenance/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.DISPATCHER.name())
                        .requestMatchers(HttpMethod.PUT, "/maintenance", "/maintenance/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.DISPATCHER.name())
                        .requestMatchers(HttpMethod.PATCH, "/maintenance", "/maintenance/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.DISPATCHER.name())
                        .requestMatchers(HttpMethod.DELETE, "/maintenance", "/maintenance/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name(), Roles.DISPATCHER.name())

                        // Financial writes
                        .requestMatchers(HttpMethod.POST, "/fuel-logs", "/fuel-logs/**", "/expenses", "/expenses/**")
                        .hasAnyRole(Roles.FINANCIAL_ANALYST.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PUT, "/fuel-logs", "/fuel-logs/**", "/expenses", "/expenses/**")
                        .hasAnyRole(Roles.FINANCIAL_ANALYST.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PATCH, "/fuel-logs", "/fuel-logs/**", "/expenses", "/expenses/**")
                        .hasAnyRole(Roles.FINANCIAL_ANALYST.name(), Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.DELETE, "/fuel-logs", "/fuel-logs/**", "/expenses", "/expenses/**")
                        .hasAnyRole(Roles.FINANCIAL_ANALYST.name(), Roles.FLEET_MANAGER.name())

                        // Settings writes
                        .requestMatchers(HttpMethod.PATCH, "/settings", "/settings/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())
                        .requestMatchers(HttpMethod.PUT, "/settings", "/settings/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())

                        // Company profile & team management
                        .requestMatchers(HttpMethod.PATCH, "/company")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())
                        .requestMatchers("/company/users", "/company/users/**")
                        .hasAnyRole(Roles.FLEET_MANAGER.name())

                        // Every non-auth endpoint requires a valid login.
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeError(response, 401, "Unauthorized"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeError(response, 403, "Access denied"))
                )
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public AuthenticationManager manager(AuthenticationConfiguration config) {
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationProvider provider(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetails);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:3000}") String allowedOrigins
    ) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "Access_Token", "Refresh_Token"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private void writeError(jakarta.servlet.http.HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":" + status + ",\"error\":\"" + message + "\",\"message\":\""
                + message + "\"}");
    }
}
