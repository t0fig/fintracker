package me.t0fig.fintracker.repository;

import java.math.BigDecimal;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.domain.Specification;

public interface TransactionTotals {

  BigDecimal sumAmount(Specification<Transaction> specification);
}
