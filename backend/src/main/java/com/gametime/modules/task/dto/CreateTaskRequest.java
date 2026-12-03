package com.gametime.modules.task.dto;

import com.gametime.modules.task.entity.TaskCategory;
import com.gametime.modules.task.entity.TaskType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Dados de criação de uma tarefa (US05a, US05b).
 *
 * <p>Como em {@code CreateChildRequest}, não há campo de família: ela vem do token do pai.</p>
 *
 * <p>A relação entre {@code type} e {@code assigneeId} é validada na Service, não aqui:
 * Bean Validation enxerga um campo por vez, e esta é uma regra entre dois campos.</p>
 *
 * @param title         título da tarefa
 * @param description   detalhamento opcional
 * @param category      CHORES, READING, PHYSICAL ou SCHOOL
 * @param type          PUBLIC ou INDIVIDUAL — GROUP ainda não é aceito
 * @param rewardMinutes minutos de jogo que a tarefa vale
 * @param assigneeId    filho dono da tarefa; obrigatório em INDIVIDUAL, proibido em PUBLIC
 */
public record CreateTaskRequest(

        @NotBlank(message = "Título é obrigatório")
        @Size(max = 150, message = "Título deve ter no máximo 150 caracteres")
        String title,

        @Size(max = 2000, message = "Descrição deve ter no máximo 2000 caracteres")
        String description,

        @NotNull(message = "Categoria é obrigatória")
        TaskCategory category,

        @NotNull(message = "Tipo é obrigatório")
        TaskType type,

        // O mínimo de 1 repete o CHECK chk_reward_positive do banco de propósito: a
        // constraint é a garantia, esta anotação é a mensagem legível. O máximo de 1440
        // é um dia inteiro — acima disso é quase certamente um dedo escorregando no teclado.
        @NotNull(message = "Recompensa é obrigatória")
        @Min(value = 1, message = "Recompensa deve ser de pelo menos 1 minuto")
        @Max(value = 1440, message = "Recompensa deve ser de no máximo 1440 minutos (24 horas)")
        Integer rewardMinutes,

        UUID assigneeId) {
}
