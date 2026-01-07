package com.engstrategy.alugai_api.config;

import com.engstrategy.alugai_api.exceptions.InvalidTokenException;
import com.engstrategy.alugai_api.jwt.CustomUserDetails;
import com.engstrategy.alugai_api.model.enums.Role;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String token = authHeader.substring(7);

            FirebaseToken decodedToken = FirebaseAuth.getInstance().verifyIdToken(token);

            String roleStr = (String) decodedToken.getClaims().get("role");
            String userIdStr = (String) decodedToken.getClaims().get("userId");

            if (roleStr != null && userIdStr != null) {
                Role role = Role.valueOf(roleStr);
                UUID userId = UUID.fromString(userIdStr);

                CustomUserDetails userDetails = new CustomUserDetails(
                    decodedToken.getEmail(),
                    userId,
                    Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role.name())),
                    true,
                    null,
                    role
                );

                UsernamePasswordAuthenticationToken authToken =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }

        } catch (Exception e) {
            throw new InvalidTokenException("Token Firebase inválido ou expirado.");
        }

        filterChain.doFilter(request, response);
    }
}

