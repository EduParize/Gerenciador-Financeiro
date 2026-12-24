package com.paraizo.gerenciado_financeiro;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paraizo.gerenciado_financeiro.domain.category.Category;
import com.paraizo.gerenciado_financeiro.domain.transaction.TransactionType;
import com.paraizo.gerenciado_financeiro.domain.wallet.Wallet;
import com.paraizo.gerenciado_financeiro.domain.cdi.CdiRate;
import com.paraizo.gerenciado_financeiro.repositories.CategoryRepository;
import com.paraizo.gerenciado_financeiro.repositories.CdiRateRepository;
import com.paraizo.gerenciado_financeiro.repositories.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.seed.enabled=false", "spring.jpa.show-sql=false", "app.cdi.fetch-enabled=false"})
@AutoConfigureMockMvc
@Transactional
class FinanceApiTests {

    /** "Hoje" fixo em 15/03/2026 para saldo e projecao. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-03-15T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    WalletRepository walletRepository;
    @Autowired
    CdiRateRepository cdiRateRepository;

    UUID wallet;
    UUID salary;
    UUID housing;
    UUID food;

    @BeforeEach
    void setUp() {
        wallet = walletRepository.save(new Wallet(null, "Conta", null, new BigDecimal("100.00"), null)).getId();
        salary = categoryRepository.save(new Category(null, "Salário", TransactionType.INCOME, 1)).getId();
        housing = categoryRepository.save(new Category(null, "Moradia", TransactionType.EXPENSE, 1)).getId();
        food = categoryRepository.save(new Category(null, "Alimentação", TransactionType.EXPENSE, 2)).getId();
    }

    @Test
    void installmentsSplitTheTotalAcrossMonths() throws Exception {
        JsonNode created = body(createTx("EXPENSE", "Notebook", "100.00", "2026-01-31", housing,
                Map.of("repeatMode", "INSTALLMENT", "repeatCount", 3)).andExpect(status().isCreated()));

        assertThat(created).hasSize(3);
        assertThat(created.get(0).get("amount").decimalValue()).isEqualByComparingTo("33.34");
        assertThat(created.get(1).get("amount").decimalValue()).isEqualByComparingTo("33.33");
        assertThat(created.get(2).get("amount").decimalValue()).isEqualByComparingTo("33.33");
        assertThat(created.get(1).get("date").asText()).isEqualTo("2026-02-28");
        assertThat(created.get(2).get("date").asText()).isEqualTo("2026-03-31");
        assertThat(created.get(2).get("description").asText()).isEqualTo("Notebook (3/3)");

        // apagar o grupo remove as 3 parcelas
        String id = created.get(0).get("id").asText();
        mvc.perform(delete("/transactions/" + id).param("scope", "ALL"))
                .andExpect(jsonPath("$.deleted").value(3));
    }

    @Test
    void recurringRepeatsTheSameAmount() throws Exception {
        JsonNode created = body(createTx("INCOME", "Salário", "5000", "2026-01-05", salary,
                Map.of("repeatMode", "RECURRING", "repeatCount", 12)));
        assertThat(created).hasSize(12);
        assertThat(created.get(11).get("amount").decimalValue()).isEqualByComparingTo("5000.00");
        assertThat(created.get(11).get("date").asText()).isEqualTo("2026-12-05");
    }

    @Test
    void fixedRepeatsWithoutEndAndDeletedOccurrencesStayDeleted() throws Exception {
        // relogio em 2026-03-15: cria jan, fev e mar ja na criacao
        JsonNode created = body(createTx("INCOME", "Salário", "5000", "2026-01-05", salary,
                Map.of("repeatMode", "FIXED")).andExpect(status().isCreated()));
        assertThat(created).hasSize(3);
        String recurrenceId = created.get(0).get("recurrenceId").asText();
        assertThat(created.get(2).get("date").asText()).isEqualTo("2026-03-05");
        assertThat(created.get(2).get("recurrenceId").asText()).isEqualTo(recurrenceId);

        // um mes distante e gerado ao ser consultado
        JsonNode august = month("2026-08");
        assertThat(august).hasSize(1);
        assertThat(august.get(0).get("date").asText()).isEqualTo("2026-08-05");

        // apagar uma ocorrencia nao faz ela voltar na proxima geracao
        String may = month("2026-05").get(0).get("id").asText();
        mvc.perform(delete("/transactions/" + may)).andExpect(jsonPath("$.deleted").value(1));
        month("2026-10");
        assertThat(month("2026-05")).isEmpty();
        assertThat(month("2026-09")).hasSize(1);

        // saldo conta so ate hoje: 100 inicial + 3 salarios
        mvc.perform(get("/wallets")).andExpect(jsonPath("$[0].balance").value(15100.0));
        mvc.perform(get("/dashboard").param("month", "2026-04"))
                .andExpect(jsonPath("$.income").value(5000.0));
    }

    @Test
    void stoppingAFixedKeepsHistoryAndRemovesTheFuture() throws Exception {
        createTx("EXPENSE", "Aluguel", "1500", "2026-02-10", housing, Map.of("repeatMode", "FIXED"));
        month("2026-06");

        JsonNode list = body(mvc.perform(get("/recurrences")).andExpect(status().isOk()));
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("active").asBoolean()).isTrue();
        assertThat(list.get(0).get("nextDate").asText()).isEqualTo("2026-04-10");

        String id = list.get(0).get("id").asText();
        mvc.perform(post("/recurrences/" + id + "/stop"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.endDate").value("2026-03-15"));

        assertThat(month("2026-02")).hasSize(1);
        assertThat(month("2026-03")).hasSize(1);
        assertThat(month("2026-04")).isEmpty();
        assertThat(month("2026-12")).isEmpty();

        // apagar o fixo leva junto o historico (fev e mar)
        mvc.perform(delete("/recurrences/" + id)).andExpect(jsonPath("$.deleted").value(2));
        mvc.perform(get("/recurrences")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void editingAndDeletingFromAnOccurrenceOnwards() throws Exception {
        createTx("EXPENSE", "Internet", "100", "2026-01-20", food, Map.of("repeatMode", "FIXED"));
        month("2026-05");

        String march = month("2026-03").get(0).get("id").asText();
        mvc.perform(put("/transactions/" + march).param("scope", "FUTURE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE", "description", "Internet fibra", "amount", new BigDecimal("120"),
                                "date", "2026-03-20", "categoryId", food, "walletId", wallet))))
                .andExpect(status().isOk());

        assertThat(month("2026-02").get(0).get("amount").decimalValue()).isEqualByComparingTo("100");
        assertThat(month("2026-04").get(0).get("amount").decimalValue()).isEqualByComparingTo("120");
        // meses gerados depois usam o modelo alterado
        JsonNode july = month("2026-07");
        assertThat(july.get(0).get("amount").decimalValue()).isEqualByComparingTo("120");
        assertThat(july.get(0).get("description").asText()).isEqualTo("Internet fibra");

        // apagar "esta e as proximas" a partir de maio encerra o fixo em 30/04
        String mayId = month("2026-05").get(0).get("id").asText();
        mvc.perform(delete("/transactions/" + mayId).param("scope", "FUTURE"))
                .andExpect(jsonPath("$.deleted").value(3));
        assertThat(month("2026-04")).hasSize(1);
        assertThat(month("2026-09")).isEmpty();

        // FUTURE so faz sentido em fixos
        String single = body(createTx("EXPENSE", "Pão", "10", "2026-03-01", food, Map.of())).get(0).get("id").asText();
        mvc.perform(put("/transactions/" + single).param("scope", "FUTURE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE", "description", "Pão", "amount", new BigDecimal("10"),
                                "date", "2026-03-01", "categoryId", food, "walletId", wallet))))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotDeleteCategoryUsedByAFixed() throws Exception {
        String first = body(createTx("EXPENSE", "Aluguel", "1500", "2026-03-10", housing,
                Map.of("repeatMode", "FIXED"))).get(0).get("id").asText();
        // mesmo sem nenhuma transacao, o fixo continua prendendo a categoria
        mvc.perform(delete("/transactions/" + first)).andExpect(status().isOk());
        mvc.perform(delete("/categories/" + housing)).andExpect(status().isConflict());
    }

    @Test
    void piggyBankYieldsBecomeAutomaticIncome() throws Exception {
        // CDI fixo de 0,05% ao dia util, de janeiro ate sexta 13/03 (hoje e domingo 15/03)
        seedCdi(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 13), "0.05");

        JsonNode pb = body(mvc.perform(post("/piggy-banks").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "name", "Reserva", "walletId", wallet, "cdiPercentage", 100, "colorSlot", 3,
                        "initialAmount", 1000, "initialDate", "2026-02-02", "fromWallet", true))))
                .andExpect(status().isCreated()));
        String id = pb.get("id").asText();
        // fev: 20 dias uteis -> 10,05; mar: 10 dias uteis sobre 1.010,05 -> 5,06
        assertThat(pb.get("balance").decimalValue()).isEqualByComparingTo("1015.11");
        assertThat(pb.get("totalYield").decimalValue()).isEqualByComparingTo("15.11");
        assertThat(pb.get("yieldThisMonth").decimalValue()).isEqualByComparingTo("5.06");
        assertThat(pb.get("invested").decimalValue()).isEqualByComparingTo("1000");
        assertThat(pb.get("estimated").asBoolean()).isFalse();

        // o rendimento aparece sozinho nas entradas de cada mes
        JsonNode feb = month("2026-02");
        assertThat(feb).hasSize(1);
        assertThat(feb.get(0).get("type").asText()).isEqualTo("INCOME");
        assertThat(feb.get(0).get("amount").decimalValue()).isEqualByComparingTo("10.05");
        assertThat(feb.get(0).get("date").asText()).isEqualTo("2026-02-28");
        assertThat(feb.get(0).get("category").get("name").asText()).isEqualTo("Rendimentos");
        assertThat(feb.get(0).get("piggyBankId").asText()).isEqualTo(id);
        // mes corrente: rendimento parcial com a data de hoje
        assertThat(month("2026-03").get(0).get("date").asText()).isEqualTo("2026-03-15");

        // conta: 100 inicial - 1000 guardados; o rendimento fica no cofrinho
        mvc.perform(get("/dashboard").param("month", "2026-03"))
                .andExpect(jsonPath("$.income").value(5.06))
                .andExpect(jsonPath("$.totalBalance").value(-900.0))
                .andExpect(jsonPath("$.savedBalance").value(1015.11));
        mvc.perform(get("/piggy-banks"))
                .andExpect(jsonPath("$.cdi.annualRate").value(13.42))
                .andExpect(jsonPath("$.cdi.estimated").value(false))
                .andExpect(jsonPath("$.totalBalance").value(1015.11));

        // rendimento e automatico: nao pode ser editado nem apagado como transacao
        mvc.perform(delete("/transactions/" + feb.get(0).get("id").asText())).andExpect(status().isConflict());

        // resgatar mais do que tem
        mvc.perform(post("/piggy-banks/" + id + "/movements").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "kind", "WITHDRAWAL", "amount", 2000, "date", "2026-03-15", "fromWallet", true))))
                .andExpect(status().isConflict());
        mvc.perform(post("/piggy-banks/" + id + "/movements").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "kind", "WITHDRAWAL", "amount", 500, "date", "2026-03-15", "fromWallet", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balance").value(515.11));
        mvc.perform(get("/wallets")).andExpect(jsonPath("$[0].balance").value(-400.0));

        // um deposito com data passada recalcula os meses afetados
        mvc.perform(post("/piggy-banks/" + id + "/movements").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "kind", "DEPOSIT", "amount", 1000, "date", "2026-03-02", "fromWallet", false))))
                .andExpect(status().isCreated());
        assertThat(month("2026-03").get(0).get("amount").decimalValue()).isGreaterThan(new BigDecimal("10"));
        assertThat(month("2026-02").get(0).get("amount").decimalValue()).isEqualByComparingTo("10.05");

        // apagar o cofrinho leva junto as entradas de rendimento
        mvc.perform(delete("/piggy-banks/" + id)).andExpect(status().isNoContent());
        assertThat(month("2026-02")).isEmpty();
        mvc.perform(get("/wallets")).andExpect(jsonPath("$[0].balance").value(100.0));
    }

    @Test
    void piggyBankRateChangeOnlyAffectsTheFuture() throws Exception {
        seedCdi(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 13), "0.05");
        JsonNode pb = body(mvc.perform(post("/piggy-banks").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "name", "Viagem", "walletId", wallet, "cdiPercentage", 100, "colorSlot", 4,
                        "targetAmount", 2000, "initialAmount", 1000, "initialDate", "2026-02-02")))));
        assertThat(pb.get("targetPercentage").decimalValue()).isEqualByComparingTo("50.8");
        mvc.perform(put("/piggy-banks/" + pb.get("id").asText()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", "Viagem", "walletId", wallet, "cdiPercentage", 120, "colorSlot", 4,
                                "targetAmount", 2000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cdiPercentage").value(120))
                // passado intacto: mesmo saldo de antes
                .andExpect(jsonPath("$.balance").value(1015.11));
        // sem "tirar da conta", o saldo da conta nao muda
        mvc.perform(get("/wallets")).andExpect(jsonPath("$[0].balance").value(100.0));
    }

    private void seedCdi(LocalDate from, LocalDate to, String dailyRate) {
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                cdiRateRepository.save(new CdiRate(d, new BigDecimal(dailyRate)));
            }
        }
    }

    private JsonNode month(String month) throws Exception {
        return body(mvc.perform(get("/transactions").param("month", month)).andExpect(status().isOk()));
    }

    @Test
    void dashboardSummarizesTheMonth() throws Exception {
        createTx("INCOME", "Salário", "5000", "2026-03-05", salary, Map.of());
        createTx("EXPENSE", "Aluguel", "1000", "2026-03-10", housing, Map.of());
        createTx("EXPENSE", "Mercado", "500", "2026-03-12", food, Map.of());
        createTx("EXPENSE", "Mercado", "300", "2026-02-20", food, Map.of());
        // agendada para depois de "hoje" (15/03): entra no mes, mas nao no saldo nem na extrapolacao
        createTx("EXPENSE", "Conta de luz", "200", "2026-03-25", housing, Map.of());
        putBudget(food, "2026-03", "800");

        JsonNode d = body(mvc.perform(get("/dashboard").param("month", "2026-03")).andExpect(status().isOk()));

        assertThat(d.get("income").decimalValue()).isEqualByComparingTo("5000");
        assertThat(d.get("expense").decimalValue()).isEqualByComparingTo("1700");
        assertThat(d.get("balance").decimalValue()).isEqualByComparingTo("3300");
        assertThat(d.get("spentPercentage").decimalValue()).isEqualByComparingTo("34.0");
        assertThat(d.get("previousExpense").decimalValue()).isEqualByComparingTo("300");
        // a media ignora a conta agendada para o dia 25
        assertThat(d.get("dailyAverageExpense").decimalValue()).isEqualByComparingTo("100.00");
        // 1500 gastos ate o dia 15 -> 100/dia * 31 dias + 200 agendados
        assertThat(d.get("projectedExpense").decimalValue()).isEqualByComparingTo("3300");
        // saldo inicial 100 + 5000 - 300 (fev) - 1500 (mar ate hoje)
        assertThat(d.get("totalBalance").decimalValue()).isEqualByComparingTo("3300");

        JsonNode byCategory = d.get("expensesByCategory");
        assertThat(byCategory.get(0).get("category").get("name").asText()).isEqualTo("Moradia");
        assertThat(byCategory.get(0).get("percentage").decimalValue()).isEqualByComparingTo("70.6");
        assertThat(byCategory.get(1).get("percentage").decimalValue()).isEqualByComparingTo("29.4");

        JsonNode history = d.get("history");
        assertThat(history).hasSize(6);
        assertThat(history.get(5).get("month").asText()).isEqualTo("2026-03");
        assertThat(history.get(4).get("expense").decimalValue()).isEqualByComparingTo("300");

        JsonNode budget = d.get("budgets").get(0);
        assertThat(budget.get("spent").decimalValue()).isEqualByComparingTo("500");
        assertThat(budget.get("percentage").decimalValue()).isEqualByComparingTo("62.5");
    }

    @Test
    void spentPercentageIsNullWithoutIncome() throws Exception {
        createTx("EXPENSE", "Mercado", "50", "2026-03-01", food, Map.of());
        mvc.perform(get("/dashboard").param("month", "2026-03"))
                .andExpect(jsonPath("$.spentPercentage").isEmpty());
    }

    @Test
    void rejectsInvalidTransactions() throws Exception {
        createTx("EXPENSE", "Mercado", "-10", "2026-03-01", food, Map.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.amount").exists());
        // categoria de saida em uma entrada
        createTx("INCOME", "Erro", "10", "2026-03-01", food, Map.of())
                .andExpect(status().isConflict());
    }

    @Test
    void cannotDeleteCategoryInUse() throws Exception {
        createTx("EXPENSE", "Mercado", "10", "2026-03-01", food, Map.of());
        mvc.perform(delete("/categories/" + food)).andExpect(status().isConflict());
        mvc.perform(delete("/categories/" + housing)).andExpect(status().isNoContent());
    }

    @Test
    void goalsTrackProgressAndMonthlyNeeded() throws Exception {
        JsonNode goal = body(mvc.perform(post("/goals").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "name", "Viagem", "targetAmount", 1200, "deadline", "2026-08-31", "colorSlot", 3))))
                .andExpect(status().isCreated()));
        String id = goal.get("id").asText();

        JsonNode moved = body(mvc.perform(post("/goals/" + id + "/movements").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 300}")));
        assertThat(moved.get("percentage").decimalValue()).isEqualByComparingTo("25.0");
        // faltam 900 em 6 meses (mar..ago)
        assertThat(moved.get("monthlyNeeded").decimalValue()).isEqualByComparingTo("150.00");

        mvc.perform(post("/goals/" + id + "/movements").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": -500}"))
                .andExpect(status().isConflict());
    }

    @Test
    void exportsCsv() throws Exception {
        createTx("EXPENSE", "Mercado; feira", "12.50", "2026-03-01", food, Map.of());
        String csv = mvc.perform(get("/transactions/export").param("month", "2026-03"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("2026-03-01;Saída;\"Mercado; feira\";Alimentação;Conta;12,50");
    }

    private ResultActions createTx(String type, String description, String amount, String date,
                                   UUID category, Map<String, Object> extra) throws Exception {
        Map<String, Object> payload = new java.util.HashMap<>(Map.of(
                "type", type, "description", description, "amount", new BigDecimal(amount),
                "date", date, "categoryId", category, "walletId", wallet));
        payload.putAll(extra);
        return mvc.perform(post("/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)));
    }

    private void putBudget(UUID category, String month, String limit) throws Exception {
        mvc.perform(put("/budgets").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "categoryId", category, "month", month, "limitAmount", new BigDecimal(limit)))))
                .andExpect(status().isOk());
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
