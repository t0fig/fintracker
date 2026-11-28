package me.t0fig.fintracker.repository;

import java.math.BigDecimal;
import java.util.List;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.domain.Specification;

public interface TransactionTotals {

  BigDecimal sumAmount(Specification<Transaction> specification);

  List<CategoryTotal> sumAmountByCategory(Specification<Transaction> specification);
}
