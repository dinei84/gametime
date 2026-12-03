package com.gametime.modules.auth.security;

import com.gametime.modules.user.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Usuário autenticado visto pelo Spring Security.
 *
 * <p>Carrega o {@code familyId} porque praticamente toda regra do sistema depende dele:
 * um filho nunca pode alcançar dados de outra família.</p>
 */
public class AuthenticatedUser implements UserDetails {

    private final UUID userId;
    private final UUID familyId;
    private final String loginIdentifier;
    private final String passwordHash;
    private final String role;
    private final boolean active;

    public AuthenticatedUser(User user) {
        this.userId = user.getId();
        this.familyId = user.getFamily().getId();
        this.loginIdentifier = user.getLoginIdentifier();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole().name();
        this.active = user.isActive();
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // Prefixo ROLE_ é a convenção que habilita hasRole("PARENT") nos endpoints.
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    /**
     * O identificador com que este usuário entra: e-mail para pai e responsável, usuário
     * para filho. O nome do método é imposto pela interface {@code UserDetails} do Spring
     * Security e não tem relação com a coluna {@code username} da tabela.
     */
    @Override
    public String getUsername() {
        return loginIdentifier;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public boolean isAccountNonExpired() {
        return active;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return active;
    }
}
