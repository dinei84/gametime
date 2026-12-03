package com.gametime.modules.auth.security;

import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.util.Credentials;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolve o identificador digitado no login em um usuário.
 *
 * <p>Este é o <b>único</b> lugar do sistema que decide como um identificador vira
 * usuário (regra 4 da ADR-006). Um pai entra por e-mail, um filho por usuário, e nenhuma
 * outra classe precisa saber disso.</p>
 */
@Service
public class GameTimeUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public GameTimeUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUser loadUserByUsername(String identifier) {
        String normalized = Credentials.normalize(identifier);

        // E-mail primeiro: é a credencial que contém '@' e a mais comum. Não achando,
        // tenta usuário. As duas colunas são únicas, então não há ambiguidade possível.
        return userRepository.findByEmail(normalized)
                .or(() -> userRepository.findByUsername(normalized))
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }
}
