package com.paraizo.gerenciado_financeiro.configurations;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * "Hoje" depende do fuso: o container roda em UTC, entao sem isto uma transacao lancada
 * as 22h no Brasil cairia no dia seguinte para saldo/projecao.
 */
@Configuration
public class ClockConfiguration {

    @Bean
    public Clock clock(@Value("${app.timezone:America/Sao_Paulo}") String timezone) {
        return Clock.system(ZoneId.of(timezone));
    }
}
