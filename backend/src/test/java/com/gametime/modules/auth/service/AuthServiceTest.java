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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AuthService")
class AuthServiceTest {

    private static final String RAW_PASSWORD = "senha-super-secreta";
    private static final String HASHED_PASSWORD = "$2a$12$hash-ficticio";

    @Mock
    private FamilyRepository familyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    @DisplayName("stores the password as a hash and never in plain text")
    void storesThePasswordAsAHash() {
        givenRegistrationSucceeds();

        authService.register(validRegisterRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getPasswordHash())
                .isEqualTo(HASHED_PASSWORD)
                .isNotEqualTo(RAW_PASSWORD);
    }

    @Test
    @DisplayName("creates the account owner with the PARENT role")
    void createsTheAccountOwnerAsParent() {
        givenRegistrationSucceeds();

        authService.register(validRegisterRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.PARENT);
    }

    @Test
    @DisplayName("normalizes the e-mail to lower case before storing it")
    void normalizesTheEmailBeforeStoringIt() {
        givenRegistrationSucceeds();

        authService.register(new RegisterRequest(
                "Família Silva", "Dinei", "  Dinei@Example.COM ", RAW_PASSWORD));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getEmail()).isEqualTo("dinei@example.com");
    }

    @Test
    @DisplayName("rejects a duplicated e-mail without touching the database")
    void rejectsADuplicatedEmail() {
        when(userRepository.existsByEmail("dinei@example.com")).thenReturn(true);

        assertThatExceptionOfType(EmailAlreadyInUseException.class)
                .isThrownBy(() -> authService.register(validRegisterRequest()));

        verify(familyRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("returns a token carrying the authenticated identity on login")
    void returnsATokenOnLogin() {
        User parent = parentUser();
        givenAuthenticationSucceedsFor(parent);

        AuthResponse response = authService.login(
                new LoginRequest("dinei@example.com", RAW_PASSWORD));

        assertThat(response.accessToken()).isEqualTo("token-jwt");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(7200L);
        assertThat(response.role()).isEqualTo(UserRole.PARENT);
        assertThat(response.email()).isEqualTo("dinei@example.com");
        assertThat(response.username()).isNull();
    }

    @Test
    @DisplayName("logs a child in by username and reports no e-mail (US03, ADR-006)")
    void logsAChildInByUsername() {
        User child = childUser();
        givenAuthenticationSucceedsFor(child);

        AuthResponse response = authService.login(new LoginRequest("pedro", RAW_PASSWORD));

        assertThat(response.role()).isEqualTo(UserRole.CHILD);
        assertThat(response.username()).isEqualTo("pedro");
        assertThat(response.email()).isNull();
    }

    @Test
    @DisplayName("normalizes the identifier before authenticating, so casing never blocks login")
    void normalizesTheIdentifierBeforeAuthenticating() {
        User child = childUser();
        givenAuthenticationSucceedsFor(child);

        authService.login(new LoginRequest("  PEDRO  ", RAW_PASSWORD));

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());

        assertThat(captor.getValue().getName()).isEqualTo("pedro");
    }

    @Test
    @DisplayName("propagates bad credentials instead of issuing a token")
    void propagatesBadCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("credenciais inválidas"));

        assertThatExceptionOfType(BadCredentialsException.class)
                .isThrownBy(() -> authService.login(
                        new LoginRequest("dinei@example.com", "senha-errada")));

        verify(jwtService, never()).generateToken(any());
    }

    private void givenRegistrationSucceeds() {
        Family family = new Family("Família Silva");
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(familyRepository.save(any())).thenReturn(family);
        when(userRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any())).thenReturn("token-jwt");
        when(jwtService.tokenValidity()).thenReturn(Duration.ofMinutes(120));
    }

    private RegisterRequest validRegisterRequest() {
        return new RegisterRequest("Família Silva", "Dinei", "dinei@example.com", RAW_PASSWORD);
    }

    /**
     * O login delega a autenticação ao AuthenticationManager e reaproveita o principal
     * que ele devolve — por isso o mock precisa entregar um {@link Authentication} real.
     */
    private void givenAuthenticationSucceedsFor(User user) {
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(user), null, List.of());

        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("token-jwt");
        when(jwtService.tokenValidity()).thenReturn(Duration.ofMinutes(120));
    }

    private User parentUser() {
        return withIds(User.withEmail(family(), "Dinei", "dinei@example.com",
                HASHED_PASSWORD, UserRole.PARENT));
    }

    private User childUser() {
        return withIds(User.child(family(), "Pedro", "pedro",
                HASHED_PASSWORD, LocalDate.of(2016, 5, 10)));
    }

    private Family family() {
        Family family = new Family("Família Silva");
        ReflectionTestUtils.setField(family, "id", UUID.randomUUID());
        return family;
    }

    /** O id é gerado pelo JPA; num teste de unidade não há JPA, então injetamos um. */
    private User withIds(User user) {
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
