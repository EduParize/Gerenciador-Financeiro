package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.goal.Goal;
import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalMovementRequest;
import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalRequest;
import com.paraizo.gerenciado_financeiro.dto.GoalDtos.GoalResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.GoalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoalService {

    private final GoalRepository goalRepository;
    private final Clock clock;

    public List<GoalResponse> list() {
        return goalRepository.findAll(Sort.by("deadline", "name")).stream().map(this::toResponse).toList();
    }

    public GoalResponse create(GoalRequest request) {
        Goal goal = new Goal();
        apply(goal, request);
        return toResponse(goalRepository.save(goal));
    }

    @Transactional
    public GoalResponse update(UUID id, GoalRequest request) {
        Goal goal = get(id);
        apply(goal, request);
        return toResponse(goal);
    }

    /** Guarda (valor positivo) ou retira (negativo) dinheiro da meta. */
    @Transactional
    public GoalResponse move(UUID id, GoalMovementRequest request) {
        Goal goal = get(id);
        BigDecimal saved = goal.getSavedAmount().add(request.amount());
        if (saved.signum() < 0) {
            throw new BusinessException("Não é possível retirar mais do que o valor guardado na meta");
        }
        goal.setSavedAmount(Money.money(saved));
        return toResponse(goal);
    }

    public void delete(UUID id) {
        goalRepository.delete(get(id));
    }

    private Goal get(UUID id) {
        return goalRepository.findById(id).orElseThrow(() -> new NotFoundException("Meta não encontrada"));
    }

    private void apply(Goal goal, GoalRequest request) {
        goal.setName(request.name().trim());
        goal.setTargetAmount(Money.money(request.targetAmount()));
        goal.setDeadline(request.deadline());
        goal.setColorSlot(request.colorSlot());
    }

    GoalResponse toResponse(Goal goal) {
        BigDecimal remaining = goal.getTargetAmount().subtract(goal.getSavedAmount());
        BigDecimal monthlyNeeded = null;
        LocalDate today = LocalDate.now(clock);
        if (goal.getDeadline() != null && remaining.signum() > 0 && !goal.getDeadline().isBefore(today)) {
            // o mes atual conta: com prazo neste mes, o restante inteiro precisa entrar agora
            long months = ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(goal.getDeadline())) + 1;
            monthlyNeeded = remaining.divide(BigDecimal.valueOf(months), 2, RoundingMode.UP);
        }
        BigDecimal percentage = Money.percentage(goal.getSavedAmount(), goal.getTargetAmount());
        return new GoalResponse(goal.getId(), goal.getName(), goal.getTargetAmount(), goal.getSavedAmount(),
                percentage, goal.getDeadline(), monthlyNeeded, goal.getColorSlot());
    }
}
