package com.gametime.modules.game.service;

import com.gametime.modules.game.entity.BalanceTransaction;
import com.gametime.modules.game.repository.BalanceTransactionRepository;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * O único lugar do sistema que move saldo (ADR-004).
 *
 * <p>Toda movimentação faz as duas escritas juntas: a soma em {@code users.balance_minutes}
 * e a linha imutável em {@code balance_transaction}. Elas existem como um fato só, e é por
 * isso que o saldo pode ser recalculado a partir do ledger.</p>
 *
 * <p>Os métodos exigem uma transação já aberta ({@code MANDATORY}). Não é zelo excessivo:
 * quem credita está sempre no meio de outra coisa — aprovar uma tarefa, encerrar uma sessão
 * de jogo — e essa outra coisa precisa desfazer junto se o crédito falhar. Permitir que o
 * crédito abrisse a própria transação deixaria aberta a porta para um saldo que sobrevive a
 * uma aprovação que não aconteceu.</p>
 */
@Service
public class BalanceService {

    private final UserRepository userRepository;
    private final BalanceTransactionRepository transactionRepository;

    public BalanceService(UserRepository userRepository,
                          BalanceTransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    /**
     * Credita a recompensa de uma tarefa aprovada (US08).
     *
     * @return o saldo do filho depois do crédito
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int creditTaskReward(User child, int minutes, UUID assignmentId,
                                String taskTitle, User reviewer) {

        if (minutes <= 0) {
            throw new IllegalArgumentException("Recompensa de tarefa precisa ser positiva");
        }

        move(child, minutes);

        transactionRepository.save(BalanceTransaction.taskReward(
                child, minutes, assignmentId, taskTitle, reviewer));

        // Relido do banco: o UPDATE condicional não passa pelo contexto de persistência,
        // então o objeto em memória ainda carrega o saldo antigo.
        return userRepository.findById(child.getId())
                .orElseThrow(() -> new IllegalStateException("Filho sumiu durante o crédito"))
                .getBalanceMinutes();
    }

    /**
     * Aplica a variação de saldo numa instrução condicional (ADR-008).
     *
     * <p>Zero linhas afetadas só pode significar uma coisa, já que o usuário existe: o saldo
     * ficaria negativo.</p>
     */
    private void move(User user, int delta) {
        if (userRepository.addToBalance(user.getId(), delta) == 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "A operação deixaria o saldo negativo");
        }
    }
}
