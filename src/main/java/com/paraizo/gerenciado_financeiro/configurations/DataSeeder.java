package com.paraizo.gerenciado_financeiro.configurations;

import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.repositories.CategoryRepository;
import com.paraizo.gerenciado_financeiro.repositories.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Cria categorias padrao e uma conta na primeira execucao (banco vazio). */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private final CategoryRepository categoryRepository;
    private final WalletRepository walletRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (categoryRepository.count() == 0) {
            List<Category> defaults = List.of(
                    category("Moradia", TransactionType.EXPENSE, 1),
                    category("Alimentação", TransactionType.EXPENSE, 2),
                    category("Transporte", TransactionType.EXPENSE, 3),
                    category("Compras", TransactionType.EXPENSE, 4),
                    category("Lazer", TransactionType.EXPENSE, 5),
                    category("Contas e assinaturas", TransactionType.EXPENSE, 6),
                    category("Educação", TransactionType.EXPENSE, 7),
                    category("Saúde", TransactionType.EXPENSE, 8),
                    category("Salário", TransactionType.INCOME, 1),
                    category("Freelance", TransactionType.INCOME, 3),
                    category("Investimentos", TransactionType.INCOME, 6),
                    // rendimento automatico dos cofrinhos
                    category("Rendimentos", TransactionType.INCOME, 2),
                    category("Outras receitas", TransactionType.INCOME, 7));
            categoryRepository.saveAll(defaults);
            log.info("Criadas {} categorias padrao", defaults.size());
        }
        if (walletRepository.count() == 0) {
            Wallet wallet = new Wallet(null, "Conta principal", "Conta corrente", BigDecimal.ZERO, null);
            walletRepository.save(wallet);
            log.info("Criada a conta padrao");
        }
    }

    private static Category category(String name, TransactionType type, int colorSlot) {
        return new Category((UUID) null, name, type, colorSlot);
    }
}
