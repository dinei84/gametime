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
import com.gametime.shared.util.Credentials;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Regras de cadastro e listagem de filhos (US02). */
@Service
public class ChildService {

    private final UserRepository userRepository;
    private final FamilyRepository familyRepository;
    private final PasswordEncoder passwordEncoder;

    public ChildService(UserRepository userRepository,
                        FamilyRepository familyRepository,
                        PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.familyRepository = familyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Cadastra um filho na família do pai autenticado (US02).
     *
     * <p>A família vem do {@code principal}, nunca do corpo da requisição. Esse é o
     * ponto exato onde o isolamento entre famílias é imposto: não existe caminho pelo
     * qual um pai consiga escolher em qual família o filho nasce.</p>
     */
    @Transactional
    public ChildResponse create(AuthenticatedUser parent, CreateChildRequest request) {
        String username = Credentials.normalize(request.username());

        // Checagem explícita para devolver 409 com mensagem útil. A constraint UNIQUE
        // do banco continua sendo a garantia final contra corrida entre requisições.
        if (userRepository.existsByUsername(username)) {
            throw new UsernameAlreadyInUseException(username);
        }

        Family family = familyRepository.findById(parent.getFamilyId())
                .orElseThrow(() -> new IllegalStateException(
                        "Família do token não existe: " + parent.getFamilyId()));

        User child = User.child(
                family,
                request.name().trim(),
                username,
                passwordEncoder.encode(request.password()),
                request.birthDate());

        return ChildResponse.from(userRepository.save(child));
    }

    /**
     * Lista os filhos da família do pai autenticado (US02).
     *
     * <p>O {@code familyId} entra na consulta como parte da cláusula, não como filtro
     * aplicado depois: o banco nunca devolve uma linha de outra família.</p>
     */
    @Transactional(readOnly = true)
    public List<ChildResponse> listChildren(AuthenticatedUser parent) {
        return userRepository
                .findByFamilyIdAndRoleOrderByNameAsc(parent.getFamilyId(), UserRole.CHILD)
                .stream()
                .map(ChildResponse::from)
                .toList();
    }
}
