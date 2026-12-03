package com.gametime.modules.auth.service;

import com.gametime.modules.auth.dto.AuthResponse;
import com.gametime.modules.auth.dto.LoginRequest;
import com.gametime.modules.auth.dto.RegisterRequest;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.FamilyRepository;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.EmailAlreadyInUseException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras de cadastro e autenticação. */
@Service
public class AuthService {

    private final FamilyRepository familyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(FamilyRepository familyRepository,
                       UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.familyRepository = familyRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Cria a conta familiar e o usuário administrador dela (US01).
     *
     * <p>Família e usuário nascem na mesma transação: uma família sem pai seria um
     * registro órfão impossível de acessar.</p>
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyInUseException();
        }

        Family family = familyRepository.save(new Family(request.familyName().trim()));

        User parent = new User(
                family,
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                UserRole.PARENT);

        return buildResponse(userRepository.save(parent));
    }

    /** Autentica e emite o token (US01, US03). */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        // Delegado ao AuthenticationManager: é ele que compara o hash BCrypt e
        // lança BadCredentialsException de forma uniforme.
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        User user = userRepository.findByEmail(email).orElseThrow();
        return buildResponse(user);
    }

    private AuthResponse buildResponse(User user) {
        return new AuthResponse(
                jwtService.generateToken(user),
                "Bearer",
                jwtService.tokenValidity().toSeconds(),
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getFamily().getId());
    }

    /** E-mail é case-insensitive na prática: normalizar evita contas duplicadas. */
    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
