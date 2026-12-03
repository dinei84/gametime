package com.gametime.modules.user.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.user.dto.ChildResponse;
import com.gametime.modules.user.dto.CreateChildRequest;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.FamilyRepository;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.UsernameAlreadyInUseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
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
@DisplayName("ChildService")
class ChildServiceTest {

    private static final String RAW_PASSWORD = "senha-do-pedro";
    private static final String HASHED_PASSWORD = "$2a$12$hash-ficticio";
    private static final LocalDate BIRTH_DATE = LocalDate.of(2016, 5, 10);

    private final UUID parentFamilyId = UUID.randomUUID();

    @Mock
    private UserRepository userRepository;

    @Mock
    private FamilyRepository familyRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ChildService childService;

    @Test
    @DisplayName("binds the child to the family taken from the parent's token, never from the payload")
    void bindsTheChildToTheFamilyFromTheToken() {
        givenCreationSucceeds();

        childService.create(parentPrincipal(), validRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getFamily().getId()).isEqualTo(parentFamilyId);
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.CHILD);
    }

    @Test
    @DisplayName("stores the password as a hash and never in plain text")
    void storesThePasswordAsAHash() {
        givenCreationSucceeds();

        childService.create(parentPrincipal(), validRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertThat(captor.getValue().getPasswordHash())
                .isEqualTo(HASHED_PASSWORD)
                .isNotEqualTo(RAW_PASSWORD);
    }

    @Test
    @DisplayName("normalizes the username to lower case before storing it")
    void normalizesTheUsername() {
        givenCreationSucceeds();

        childService.create(parentPrincipal(), new CreateChildRequest(
                "  Pedro  ", "  PeDrO  ", RAW_PASSWORD, BIRTH_DATE));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        // Sem a normalização, a constraint chk_username_format do banco recusaria
        // "PeDrO" e o pai receberia um 500 em vez de um cadastro bem-sucedido.
        assertThat(captor.getValue().getUsername()).isEqualTo("pedro");
        assertThat(captor.getValue().getName()).isEqualTo("Pedro");
    }

    @Test
    @DisplayName("rejects a username already taken, without touching the database")
    void rejectsADuplicatedUsername() {
        when(userRepository.existsByUsername("pedro")).thenReturn(true);

        assertThatExceptionOfType(UsernameAlreadyInUseException.class)
                .isThrownBy(() -> childService.create(parentPrincipal(), validRequest()));

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("compares the username case-insensitively when checking for duplicates")
    void checksDuplicatesAfterNormalizing() {
        when(userRepository.existsByUsername("pedro")).thenReturn(true);

        assertThatExceptionOfType(UsernameAlreadyInUseException.class)
                .isThrownBy(() -> childService.create(parentPrincipal(), new CreateChildRequest(
                        "Pedro", "PEDRO", RAW_PASSWORD, BIRTH_DATE)));
    }

    @Test
    @DisplayName("queries children scoped by the parent's family id")
    void listsOnlyTheOwnFamily() {
        when(userRepository.findByFamilyIdAndRoleOrderByNameAsc(parentFamilyId, UserRole.CHILD))
                .thenReturn(java.util.List.of(childEntity()));

        var children = childService.listChildren(parentPrincipal());

        assertThat(children).singleElement()
                .extracting(ChildResponse::username).isEqualTo("pedro");

        // A família entra na consulta: nunca há um filtro aplicado depois, em memória.
        verify(userRepository)
                .findByFamilyIdAndRoleOrderByNameAsc(parentFamilyId, UserRole.CHILD);
    }

    @Test
    @DisplayName("never exposes the password hash in the response")
    void neverExposesTheHash() {
        givenCreationSucceeds();

        ChildResponse response = childService.create(parentPrincipal(), validRequest());

        assertThat(response.username()).isEqualTo("pedro");
        assertThat(response.birthDate()).isEqualTo(BIRTH_DATE);
        assertThat(response.balanceMinutes()).isZero();
        assertThat(response.toString()).doesNotContain(HASHED_PASSWORD);
    }

    private void givenCreationSucceeds() {
        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(familyRepository.findById(parentFamilyId)).thenReturn(Optional.of(family()));
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASHED_PASSWORD);
        when(userRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private CreateChildRequest validRequest() {
        return new CreateChildRequest("Pedro", "pedro", RAW_PASSWORD, BIRTH_DATE);
    }

    private AuthenticatedUser parentPrincipal() {
        User parent = User.withEmail(family(), "Dinei", "dinei@example.com",
                HASHED_PASSWORD, UserRole.PARENT);
        ReflectionTestUtils.setField(parent, "id", UUID.randomUUID());
        return new AuthenticatedUser(parent);
    }

    private User childEntity() {
        User child = User.child(family(), "Pedro", "pedro", HASHED_PASSWORD, BIRTH_DATE);
        ReflectionTestUtils.setField(child, "id", UUID.randomUUID());
        return child;
    }

    private Family family() {
        Family family = new Family("Família Silva");
        ReflectionTestUtils.setField(family, "id", parentFamilyId);
        return family;
    }
}
