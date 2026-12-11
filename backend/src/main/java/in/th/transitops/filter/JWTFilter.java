package in.th.transitops.filter;

import in.th.transitops.entity.Users;
import in.th.transitops.service.JWTService;
import in.th.transitops.service.TokenBlacklistService;
import in.th.transitops.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JWTFilter extends OncePerRequestFilter {

    @Autowired
    private JWTService service;
    @Autowired
    private ApplicationContext context;
    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null
                && authHeader.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = authHeader.substring(7);
            try {
                if (!tokenBlacklistService.isRevoked(token)) {
                    String username = service.extractUserName(token);
                    if (username != null && service.validateAccessToken(token, null)) {
                        UserDetails userdetails = context.getBean(UserService.class)
                                .loadUserByUsername(username);
                        Long tokenCompanyId = service.extractCompanyId(token);
                        boolean companyMatches = !(userdetails instanceof Users appUser)
                                || tokenCompanyId == null
                                || (appUser.getCompany() != null && appUser.getCompany().getId() == tokenCompanyId);
                        if (companyMatches && service.validateAccessToken(token, userdetails)) {
                            UsernamePasswordAuthenticationToken authToken =
                                    new UsernamePasswordAuthenticationToken(
                                            userdetails, null, userdetails.getAuthorities());
                            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authToken);
                        }
                    }
                }
            } catch (Exception ignored) {
                // Malformed/expired tokens simply leave the request unauthenticated.
            }
        }
        filterChain.doFilter(request, response);
    }
}
