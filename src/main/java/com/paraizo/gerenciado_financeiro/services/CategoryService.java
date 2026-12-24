package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.dto.CategoryDtos.CategoryRequest;
import com.paraizo.gerenciado_financeiro.dto.CategoryDtos.CategoryResponse;
import com.paraizo.gerenciado_financeiro.exceptions.BusinessException;
import com.paraizo.gerenciado_financeiro.exceptions.NotFoundException;
import com.paraizo.gerenciado_financeiro.repositories.BudgetRepository;
import com.paraizo.gerenciado_financeiro.repositories.CategoryRepository;
import com.paraizo.gerenciado_financeiro.repositories.RecurrenceRepository;
import com.paraizo.gerenciado_financeiro.repositories.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final RecurrenceRepository recurrenceRepository;

    public List<CategoryResponse> list() {
        return categoryRepository.findAll(Sort.by("type", "name")).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    public Category get(UUID id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Categoria não encontrada"));
    }

    public CategoryResponse create(CategoryRequest request) {
        Category category = new Category();
        apply(category, request);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = get(id);
        if (category.getType() != request.type()
                && (transactionRepository.existsByCategoryId(id) || recurrenceRepository.existsByCategoryId(id))) {
            throw new BusinessException("Não é possível mudar o tipo de uma categoria que já tem transações");
        }
        apply(category, request);
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(UUID id) {
        Category category = get(id);
        if (transactionRepository.existsByCategoryId(id) || recurrenceRepository.existsByCategoryId(id)) {
            throw new BusinessException("Esta categoria tem transações ou lançamentos fixos. Mova ou apague-os antes.");
        }
        budgetRepository.deleteAllByCategoryId(id);
        categoryRepository.delete(category);
    }

    private void apply(Category category, CategoryRequest request) {
        category.setName(request.name().trim());
        category.setType(request.type());
        category.setColorSlot(request.colorSlot());
    }
}
