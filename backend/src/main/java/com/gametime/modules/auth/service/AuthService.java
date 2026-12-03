package com.gametime.modules.auth.service;

import com.gametime.modules.auth.dto.AuthResponse;
import com.gametime.modules.auth.dto.LoginRequest;
import com.gametime.modules.auth.dto.RegisterRequest;
import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.FamilyRepository;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.EmailAlreadyInUseException;
import com.gametime.shared.util.Credentials;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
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
        String email = Credentials.normalize(request.email());

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyInUseException();
        }

        Family family = familyRepository.save(new Family(request.familyName().trim()));

        User parent = User.withEmail(
                family,
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                UserRole.PARENT);

        return buildResponse(userRepository.save(parent));
    }

    /**
     * Autentica e emite o token (US01, US03).
     *
     * <p>Um único fluxo para pai e filho: o identificador pode ser e-mail ou usuário, e
     * quem resolve essa diferença é o {@code GameTimeUserDetailsService}. Esta classe
     * não sabe qual dos dois chegou.</p>
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = Credentials.normalize(request.identifier());

        // Delegado ao AuthenticationManager: é ele que compara o hash BCrypt e
        // lança BadCredentialsException de forma uniforme.
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier, request.password()));

        // Reaproveita o usuário que o provider já carregou, em vez de consultar o banco
        // de novo sem saber por qual coluna buscar.
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        User user = userRepository.findById(principal.getUserId()).orElseThrow();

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
                user.getUsername(),
                user.getRole(),
                user.getFamily().getId());
    }
}
