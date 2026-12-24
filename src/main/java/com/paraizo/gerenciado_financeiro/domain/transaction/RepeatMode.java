package com.paraizo.gerenciado_financeiro.domain.transaction;

/** Como uma transacao se repete ao ser criada. */
public enum RepeatMode {
    /** Transacao unica. */
    NONE,
    /** O valor informado e o total e e dividido em N parcelas mensais. */
    INSTALLMENT,
    /** O mesmo valor se repete por N meses. */
    RECURRING,
    /** Fixo mensal sem data para acabar (salario, aluguel, assinatura). Ignora repeatCount. */
    FIXED
}
