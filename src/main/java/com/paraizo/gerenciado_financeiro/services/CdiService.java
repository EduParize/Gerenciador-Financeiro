package com.paraizo.gerenciado_financeiro.services;

import com.paraizo.gerenciado_financeiro.domain.cdi.CdiRate;
import com.paraizo.gerenciado_financeiro.repositories.CdiRateRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Taxa DI diaria (serie 12 do SGS/Banco Central, em % ao dia). Busca na API publica e guarda em
 * {@code cdi_rate}; se a API nao responder, os dias que faltam usam {@code app.cdi.fallback-annual-rate}
 * convertida para dia util (marcados como estimados) ate a proxima busca dar certo.
 */
@Slf4j
@Service
public class CdiService {

    static final int BUSINESS_DAYS_PER_YEAR = 252;
    private static final DateTimeFormatter BCB_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** A API recusa janelas longas em series diarias; 3 anos e o tamanho recomendado. */
    private static final int MAX_WINDOW_YEARS = 3;
    private static final Duration RETRY_AFTER = Duration.ofHours(1);

    private final CdiRateRepository repository;
    private final Clock clock;
    private final boolean fetchEnabled;
    private final BigDecimal fallbackAnnualRate;
    private final RestClient http;
    private volatile Instant lastAttempt;

    public CdiService(CdiRateRepository repository, Clock clock,
                      @Value("${app.cdi.fetch-enabled:true}") boolean fetchEnabled,
                      @Value("${app.cdi.fallback-annual-rate:13.65}") BigDecimal fallbackAnnualRate,
                      @Value("${app.cdi.api-url:https://api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados}") String apiUrl) {
        this.repository = repository;
        this.clock = clock;
        this.fetchEnabled = fetchEnabled;
        this.fallbackAnnualRate = fallbackAnnualRate;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(8).toMillis());
        this.http = RestClient.builder().baseUrl(apiUrl).requestFactory(factory).build();
    }

    /** Taxas a partir de {@code start}, buscando na API o que ainda nao esta no cache. */
    @Transactional
    public Rates ratesFrom(LocalDate start) {
        refresh(start);
        Map<LocalDate, BigDecimal> known = new TreeMap<>();
        for (CdiRate r : repository.findAllByDateGreaterThanEqualOrderByDate(start)) {
            known.put(r.getDate(), r.getDailyRate());
        }
        return new Rates(known, repository.firstDate(), repository.lastDate(), dailyFromAnnual(fallbackAnnualRate));
    }

    /** CDI mais recente, ao ano, para mostrar na tela e simular. */
    @Transactional
    public CdiInfo current() {
        LocalDate today = LocalDate.now(clock);
        Rates rates = ratesFrom(today.minusDays(15));
        LocalDate last = rates.lastKnown();
        if (last == null || last.isBefore(today.minusDays(15))) {
            return new CdiInfo(rates.fallbackDaily(), fallbackAnnualRate.setScale(2, RoundingMode.HALF_UP), null, true);
        }
        BigDecimal daily = rates.known().get(last);
        return new CdiInfo(daily, annualFromDaily(daily), last, false);
    }

    private void refresh(LocalDate start) {
        if (!fetchEnabled) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate first = repository.firstDate();
        LocalDate last = repository.lastDate();
        List<LocalDate[]> missing = new ArrayList<>();
        if (first == null) {
            missing.add(new LocalDate[]{start, today});
        } else {
            if (start.isBefore(first)) {
                missing.add(new LocalDate[]{start, first.minusDays(1)});
            }
            // a taxa de um dia sai no dia util seguinte; so busca de novo se ha dia util faltando
            if (last.isBefore(previousBusinessDay(today))) {
                missing.add(new LocalDate[]{last.plusDays(1), today});
            }
        }
        if (missing.isEmpty()) {
            return;
        }
        Instant now = Instant.now(clock);
        if (lastAttempt != null && lastAttempt.plus(RETRY_AFTER).isAfter(now)) {
            return;
        }
        lastAttempt = now;
        for (LocalDate[] range : missing) {
            for (LocalDate from = range[0]; !from.isAfter(range[1]); from = from.plusYears(MAX_WINDOW_YEARS)) {
                LocalDate to = from.plusYears(MAX_WINDOW_YEARS).minusDays(1);
                fetch(from, to.isAfter(range[1]) ? range[1] : to);
            }
        }
    }

    private void fetch(LocalDate from, LocalDate to) {
        try {
            List<Map<String, String>> rows = http.get()
                    .uri(u -> u.queryParam("formato", "json")
                            .queryParam("dataInicial", BCB_DATE.format(from))
                            .queryParam("dataFinal", BCB_DATE.format(to))
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (rows == null) {
                return;
            }
            List<CdiRate> rates = rows.stream()
                    .map(r -> new CdiRate(LocalDate.parse(r.get("data"), BCB_DATE), new BigDecimal(r.get("valor"))))
                    .toList();
            repository.saveAll(rates);
            log.info("CDI: {} taxas diarias baixadas ({} a {})", rates.size(), from, to);
        } catch (Exception e) {
            // periodo sem dia util responde 404; sem internet cai aqui tambem. Os dias ficam estimados.
            log.warn("CDI: nao foi possivel baixar {} a {}: {}", from, to, e.getMessage());
        }
    }

    static boolean isWeekday(LocalDate d) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private static LocalDate previousBusinessDay(LocalDate d) {
        LocalDate p = d.minusDays(1);
        while (!isWeekday(p)) {
            p = p.minusDays(1);
        }
        return p;
    }

    /** % ao ano -> % ao dia util. */
    static BigDecimal dailyFromAnnual(BigDecimal annualPct) {
        double daily = Math.pow(1 + annualPct.doubleValue() / 100, 1.0 / BUSINESS_DAYS_PER_YEAR) - 1;
        return BigDecimal.valueOf(daily * 100).setScale(8, RoundingMode.HALF_UP);
    }

    /** % ao dia util -> % ao ano. */
    static BigDecimal annualFromDaily(BigDecimal dailyPct) {
        BigDecimal factor = BigDecimal.ONE.add(dailyPct.movePointLeft(2)).pow(BUSINESS_DAYS_PER_YEAR, MathContext.DECIMAL64);
        return factor.subtract(BigDecimal.ONE).movePointRight(2).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Taxas diarias de um periodo. Dentro de [firstKnown, lastKnown], dia sem taxa = fim de semana ou
     * feriado. Fora dele (API fora do ar ou dado ainda nao publicado), dia util usa a taxa estimada.
     */
    public record Rates(Map<LocalDate, BigDecimal> known, LocalDate firstKnown, LocalDate lastKnown,
                        BigDecimal fallbackDaily) {

        public BigDecimal rateFor(LocalDate day) {
            if (firstKnown != null && !day.isBefore(firstKnown) && !day.isAfter(lastKnown)) {
                return known.get(day);
            }
            return isWeekday(day) ? fallbackDaily : null;
        }

        public boolean isEstimated(LocalDate day) {
            return isWeekday(day) && (firstKnown == null || day.isBefore(firstKnown) || day.isAfter(lastKnown));
        }
    }

    /** {@code date} nulo quando a taxa e a estimada da configuracao. */
    public record CdiInfo(BigDecimal dailyRate, BigDecimal annualRate, LocalDate date, boolean estimated) {
    }
}
