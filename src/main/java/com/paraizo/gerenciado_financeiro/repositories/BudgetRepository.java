package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.budget.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    List<Budget> findAllByYearAndMonth(Integer year, Integer month);

    Optional<Budget> findByCategoryIdAndYearAndMonth(UUID categoryId, Integer year, Integer month);

    void deleteAllByCategoryId(UUID categoryId);
}
