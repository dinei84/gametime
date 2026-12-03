package com.gametime.modules.auth.controller;

import com.gametime.modules.auth.dto.AuthResponse;
import com.gametime.modules.auth.dto.AuthenticatedUserResponse;
import com.gametime.modules.auth.dto.LoginRequest;
import com.gametime.modules.auth.dto.RegisterRequest;
import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.auth.service.AuthService;
import com.gametime.modules.user.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;

    public AuthController(AuthService authService, UserRepository userRepository) {
        this.authService = authService;
        this.userRepository = userRepository;
    }

    /** US01 — cria a conta familiar e já devolve o token, sem exigir um login extra. */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    /** US01, US03 — autentica e devolve o token. */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * Identidade do usuário por trás do token. Endpoint protegido: serve de prova viva
     * de que o filtro JWT funciona e é o que o frontend usa para restaurar a sessão.
     */
    @GetMapping("/me")
    public ResponseEntity<AuthenticatedUserResponse> me(
            @AuthenticationPrincipal AuthenticatedUser principal) {

        return userRepository.findById(principal.getUserId())
                .map(user -> new AuthenticatedUserResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail(),
                        user.getUsername(),
                        user.getRole(),
                        user.getFamily().getId(),
                        user.getBalanceMinutes()))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
