package com.udayan.job_tracker.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

public class ApiTokenFilter extends OncePerRequestFilter {

    private static final int MIN_TOKEN_LENGTH = 32;
    private static final String PREFIX = "Bearer ";

    private final byte[] expectedToken;

    public ApiTokenFilter(@Value("${jobtracker.api-token:}") String apiToken) {
        if (apiToken == null || apiToken.length() < MIN_TOKEN_LENGTH) {
            throw new IllegalStateException(
                    "API_TOKEN must be set to at least " + MIN_TOKEN_LENGTH + " characters. " +
                    "Generate one with: openssl rand -hex 32");
        }
        this.expectedToken = apiToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(PREFIX)) {
            byte[] presented = header.substring(PREFIX.length()).trim().getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(presented, expectedToken)) {
                var auth = new UsernamePasswordAuthenticationToken(
                        "api-client", null, List.of(new SimpleGrantedAuthority("ROLE_API")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        chain.doFilter(request, response);
    }
}
