package com.gametime.modules.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Qualquer usuário do sistema: pai, filho ou responsável convidado.
 *
 * <p>O saldo em {@code balanceMinutes} existe para leitura rápida. Toda movimentação
 * precisa ser registrada em {@code balance_transaction} na mesma transação de banco —
 * ver ADR-004.</p>
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "family_id", nullable = false)
    private Family family;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** Credencial de PARENT e GUARDIAN. Nulo para CHILD — ver ADR-006. */
    @Column(name = "email", unique = true, length = 150)
    private String email;

    /** Credencial de CHILD. Nulo para PARENT e GUARDIAN — ver ADR-006. */
    @Column(name = "username", unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "role", nullable = false, columnDefinition = "user_role")
    private UserRole role;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "balance_minutes", nullable = false)
    private int balanceMinutes;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "preferred_language", nullable = false, columnDefinition = "preferred_language")
    private PreferredLanguage preferredLanguage = PreferredLanguage.PT_BR;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected User() {
        // exigido pelo JPA
    }

    private User(Family family, String name, String passwordHash, UserRole role) {
        this.family = family;
        this.name = name;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /**
     * Cria um usuário que entra por e-mail: {@code PARENT} ou {@code GUARDIAN}.
     *
     * <p>Os dois construtores de fábrica existem para que seja impossível montar um
     * usuário sem credencial de login. A constraint {@code chk_user_credential_by_role}
     * garante o mesmo no banco; aqui a garantia é em tempo de compilação.</p>
     */
    public static User withEmail(Family family, String name, String email,
                                 String passwordHash, UserRole role) {
        if (role == UserRole.CHILD) {
            throw new IllegalArgumentException("CHILD entra por username, não por e-mail");
        }
        User user = new User(family, name, passwordHash, role);
        user.email = email;
        return user;
    }

    /** Cria um filho, que entra por usuário (US02, US03). */
    public static User child(Family family, String name, String username,
                             String passwordHash, LocalDate birthDate) {
        User user = new User(family, name, passwordHash, UserRole.CHILD);
        user.username = username;
        user.birthDate = birthDate;
        return user;
    }

    public UUID getId() {
        return id;
    }

    public Family getFamily() {
        return family;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    /** O identificador que o usuário digita no login: e-mail ou usuário. */
    public String getLoginIdentifier() {
        return email != null ? email : username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public int getBalanceMinutes() {
        return balanceMinutes;
    }

    public PreferredLanguage getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(PreferredLanguage preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isActive() {
        return active;
    }
}
