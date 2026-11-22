package com.iset.request.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String INTERNAL_KEY_HEADER = "X-Internal-Service-Key";

    private final JwtService jwtService;
    private final byte[] internalServiceKeyBytes;

    public JwtAuthFilter(
            JwtService jwtService,
            @Value("${resqlink.internal.service-key:resqlink-internal-dev-key}")
            String internalServiceKey) {
        this.jwtService = jwtService;
        this.internalServiceKeyBytes = internalServiceKey == null
                ? new byte[0]
                : internalServiceKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        AuthenticatedUser principal = null;
        List<GrantedAuthority> authorities = new ArrayList<>();

        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String token = authHeader.substring(BEARER_PREFIX.length()).trim();
            try {
                AuthenticatedUser parsed = jwtService.parseToken(token);
                if ("ACTIVE".equals(parsed.status())) {
                    principal = parsed;
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + parsed.role()));
                }
            } catch (RuntimeException ignored) {
                principal = null;
            }
        }

        if (hasValidInternalServiceKey(request.getHeader(INTERNAL_KEY_HEADER))) {
            authorities.add(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"));
        }

        if (!authorities.isEmpty()) {
            Object effectivePrincipal = principal != null ? principal : "internal-service";
            var authentication = new UsernamePasswordAuthenticationToken(
                    effectivePrincipal, null, authorities);
            authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } else {
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    private boolean hasValidInternalServiceKey(String providedKey) {
        if (providedKey == null || providedKey.isBlank() || internalServiceKeyBytes.length == 0) {
            return false;
        }
        return MessageDigest.isEqual(
                internalServiceKeyBytes,
                providedKey.getBytes(StandardCharsets.UTF_8));
    }
}
