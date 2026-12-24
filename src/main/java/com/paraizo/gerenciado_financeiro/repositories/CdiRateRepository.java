package com.paraizo.gerenciado_financeiro.repositories;

import com.paraizo.gerenciado_financeiro.domain.cdi.CdiRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface CdiRateRepository extends JpaRepository<CdiRate, LocalDate> {

    List<CdiRate> findAllByDateGreaterThanEqualOrderByDate(LocalDate from);

    @Query("select min(r.date) from CdiRate r")
    LocalDate firstDate();

    @Query("select max(r.date) from CdiRate r")
    LocalDate lastDate();
}
