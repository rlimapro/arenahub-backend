package com.engstrategy.alugai_api.service.impl;

import com.engstrategy.alugai_api.dto.usuario.AuthResponse;
import com.engstrategy.alugai_api.dto.usuario.LoginRequest;
import com.engstrategy.alugai_api.exceptions.EmailUnconfirmedException;
import com.engstrategy.alugai_api.exceptions.InvalidCredentialsException;
import com.engstrategy.alugai_api.exceptions.UserNotFoundException;
import com.engstrategy.alugai_api.jwt.JwtService;
import com.engstrategy.alugai_api.model.Arena;
import com.engstrategy.alugai_api.model.Usuario;
import com.engstrategy.alugai_api.model.enums.Role;
import com.engstrategy.alugai_api.model.enums.StatusAssinatura;
import com.engstrategy.alugai_api.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserService userService;

    public AuthResponse findById(UUID userId, Role role) {
        Usuario usuario = userService.findUserById(userId, role);
        if (usuario == null) {
            throw new UserNotFoundException("Usuário não encontrado com o ID fornecido.");
        }
        return buildAuthResponse(usuario);
    }

    private AuthResponse buildAuthResponse(Usuario usuario) {
        String statusAssinatura = null;
        if (usuario instanceof Arena arena && arena.getStatusAssinatura() != null) {
            statusAssinatura = arena.getStatusAssinatura().name();
        }

        return AuthResponse.builder()
            .userId(usuario.getId())
            .name(usuario.getNome())
            .role(usuario.getRole().toString())
            .imageUrl(usuario.getUrlFoto())
            .statusAssinatura(statusAssinatura)
            .cpfCnpj(usuario.getCpfCnpj())
            .expiresIn(3600)
            .build();
    }
}