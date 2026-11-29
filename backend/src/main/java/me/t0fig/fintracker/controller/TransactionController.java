package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.CategoriseRequestDTO;
import me.t0fig.fintracker.model.dto.CategoryTotalDTO;
import me.t0fig.fintracker.model.dto.MonthTotalDTO;
import me.t0fig.fintracker.model.dto.PayeeDTO;
import me.t0fig.fintracker.model.dto.TransactionDTO;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

  private static final int DEFAULT_PAGE_SIZE = 50;

  private final UserService userService;
  private final TransactionService transactionService;
  private final Clock clock;

  public TransactionController(
      UserService userService, TransactionService transactionService, Clock clock) {
    this.clock = clock;
    this.userService = userService;
    this.transactionService = transactionService;
  }

  @GetMapping
  public ResponseEntity<List<TransactionDTO>> getAllFiltered(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) TransactionType type,
      @RequestParam(name = "category_id", required = false) List<String> categoryIds,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String payee,
      @ParameterObject @PageableDefault(size = DEFAULT_PAGE_SIZE) Pageable pageable) {
    Account account = userService.getCurrentAccountOfUser(auth);
    TransactionFilter filter =
        TransactionFilter.of(start, end, type, categoryIds, tags, min, max, q).withPayee(payee);
    Page<Transaction> result =
        transactionService.page(account, filter, pageable.getPageNumber(), pageable.getPageSize());
    return ResponseEntity.ok()
        .header("X-Total-Count", String.valueOf(result.getTotalElements()))
        .body(result.getContent().stream().map(Transaction::toDTO).toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<TransactionDTO> get(Authentication auth, @PathVariable Long id) {
    return ResponseEntity.ok(
        transactionService
            .getByIdAndAccount(id, userService.getCurrentAccountOfUser(auth))
            .toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(
      Authentication auth, @Valid @RequestBody TransactionDTO transactionDTO) {
    Long id =
        transactionService.add(
            userService.getCurrentAccountOfUser(auth),
            transactionDTO.toTransaction(LocalDate.now(clock)));
    return ResponseEntity.created(URI.create("/api/v1/transactions/" + id)).body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Authentication auth,
      @PathVariable Long id,
      @Valid @RequestBody TransactionDTO transactionDTO) {
    transactionService.updateByIdAndAccount(
        id,
        userService.getCurrentAccountOfUser(auth),
        transactionDTO.toTransaction(LocalDate.now(clock)));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    transactionService.deleteTransactionByIdAndAccount(
        id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PostMapping("/categorise")
  public ResponseEntity<Void> categorise(
      Authentication auth, @Valid @RequestBody CategoriseRequestDTO request) {
    transactionService.categorise(
        userService.getCurrentAccountOfUser(auth), request.ids(), request.categoryId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/payees")
  public ResponseEntity<List<PayeeDTO>> getPayees(Authentication auth) {
    return ResponseEntity.ok(
        transactionService.latestPayees(userService.getCurrentAccountOfUser(auth)).stream()
            .map(Payee::toDTO)
            .toList());
  }

  @GetMapping("/spending")
  public ResponseEntity<BigDecimal> getSpending(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(name = "category_id", required = false) List<String> categoryIds,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) String q) {
    return ResponseEntity.ok(
        transactionService.spending(
            userService.getCurrentAccountOfUser(auth),
            TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q)));
  }

  @GetMapping("/income")
  public ResponseEntity<BigDecimal> getIncome(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(name = "category_id", required = false) List<String> categoryIds,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) String q) {
    return ResponseEntity.ok(
        transactionService.income(
            userService.getCurrentAccountOfUser(auth),
            TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q)));
  }

  @GetMapping("/balance")
  public ResponseEntity<BigDecimal> getBalance(Authentication auth) {
    return ResponseEntity.ok(transactionService.balance(userService.getCurrentAccountOfUser(auth)));
  }

  @GetMapping("/spending-by-category")
  public ResponseEntity<List<CategoryTotalDTO>> getSpendingByCategory(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(name = "category_id", required = false) List<String> categoryIds,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) String q) {
    return ResponseEntity.ok(
        transactionService
            .spendingByCategory(
                userService.getCurrentAccountOfUser(auth),
                TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q))
            .stream()
            .map(CategoryTotal::toDTO)
            .toList());
  }

  @GetMapping("/monthly-totals")
  public ResponseEntity<List<MonthTotalDTO>> getMonthlyTotals(
      Authentication auth, @RequestParam(defaultValue = "6") int months) {
    return ResponseEntity.ok(
        transactionService
            .monthlyTotals(userService.getCurrentAccountOfUser(auth), YearMonth.now(clock), months)
            .stream()
            .map(MonthTotal::toDTO)
            .toList());
  }
}
