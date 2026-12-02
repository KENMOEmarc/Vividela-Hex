package ken.vivid.adapter.input.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ken.vivid.application.port.output.auth.TokenBlacklist;
import ken.vivid.application.port.output.auth.TokenGenerator;
import ken.vivid.domain.entities.User;
import ken.vivid.application.port.output.auth.LoadUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final TokenGenerator tokenGenerator;
    private final TokenBlacklist tokenBlacklist;
    private final UserDetailsServiceImpl userDetailsService;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final LoadUser loadUser;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain)
            throws ServletException, IOException {

        SecurityContextHolder.clearContext();

        Optional<String> token = extractToken(request);
        if (token.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }

        String jwt = token.get();
        if (tokenBlacklist.isRevoked(jwt)) {
            reject(response, request, "Le jeton a été révoqué");
            return;
        }

        Optional<String> subject = tokenGenerator.validateAndExtractEmail(jwt);
        if (subject.isEmpty()) {
            reject(response, request, "Le jeton est expiré ou invalide");
            return;
        }

        if (!authenticate(subject.get(), request)) {
            reject(response, request, "Utilisateur introuvable ou désactivé");
            return;
        }

        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, HttpServletRequest request, String reason) throws IOException {
        log.warn("{} for request {}", reason, request.getRequestURI());
        jwtAuthenticationEntryPoint.commence(
                request,
                response,
                new InsufficientAuthenticationException(reason)
        );
    }

    private boolean authenticate(String subject, HttpServletRequest request) {
        try {
            Optional<User> domainUser = loadUser.loadByEmailOrUserName(subject.trim());
            if (domainUser.isEmpty() && subject.contains("@")) {
                domainUser = loadUser.loadByEmailOrUserName(subject.trim().toLowerCase());
            }
            if (domainUser.isEmpty() || !Boolean.TRUE.equals(domainUser.get().getActive())) {
                return false;
            }

            UserDetails userDetails = userDetailsService.loadUserByUsername(subject);
            var authToken = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
            log.debug("JWT authenticated for principal={} on {}", subject, request.getRequestURI());
            return true;
        } catch (Exception ex) {
            log.warn("JWT authentication failed for subject={} on {}", subject, request.getRequestURI());
            SecurityContextHolder.clearContext();
            return false;
        }
    }

    private Optional<String> extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                return Optional.of(token);
            }
        }
        return Optional.empty();
    }
}
