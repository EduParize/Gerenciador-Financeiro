package com.paraizo.gerenciado_financeiro.domain.transaction;

/** Alcance de uma edicao/exclusao em transacoes que fazem parte de um grupo ou de um fixo. */
public enum ChangeScope {
    /** Apenas a transacao escolhida. */
    SINGLE,
    /** A escolhida e as seguintes (em fixos, encerra/altera o fixo a partir dela). */
    FUTURE,
    /** Todo o grupo, ou o fixo inteiro com os lancamentos passados. */
    ALL
}
