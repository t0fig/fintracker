package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.dto.TransactionDTO;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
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
  ResponseEntity<List<TransactionDTO>> getAllFiltered(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) Integer category,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    Account account = userService.getCurrentAccountOfUser(auth);
    TransactionFilter filter = TransactionFilter.of(start, end, category, tags, min, max);
    if (page == null && size == null) {
      return ResponseEntity.ok(
          transactionService.list(account, filter).stream().map(Transaction::toDTO).toList());
    }
    Page<Transaction> result =
        transactionService.page(
            account, filter, page == null ? 0 : page, size == null ? DEFAULT_PAGE_SIZE : size);
    return ResponseEntity.ok()
        .header("X-Total-Count", String.valueOf(result.getTotalElements()))
        .body(result.getContent().stream().map(Transaction::toDTO).toList());
  }

  @GetMapping("/{id}")
  ResponseEntity<TransactionDTO> get(Authentication authentication, @PathVariable Long id) {
    return ResponseEntity.ok(
        transactionService
            .getByIdAndAccount(id, userService.getCurrentAccountOfUser(authentication))
            .toDTO());
  }

  @PostMapping
  ResponseEntity<Long> add(
      Authentication authentication, @Valid @RequestBody TransactionDTO transactionDTO) {
    Long id =
        transactionService.add(
            userService.getCurrentAccountOfUser(authentication),
            transactionDTO.toTransaction(LocalDate.now(clock)));
    return ResponseEntity.created(URI.create("/api/v1/transactions/" + id)).body(id);
  }

  @PutMapping("/{id}")
  ResponseEntity<Void> update(
      Authentication authentication,
      @PathVariable long id,
      @Valid @RequestBody TransactionDTO transactionDTO) {
    transactionService.updateByIdAndAccount(
        id,
        userService.getCurrentAccountOfUser(authentication),
        transactionDTO.toTransaction(LocalDate.now(clock)));
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(Authentication authentication, @PathVariable long id) {
    transactionService.deleteTransactionByIdAndAccount(
        id, userService.getCurrentAccountOfUser(authentication));
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/spending")
  ResponseEntity<BigDecimal> getSpending(
      Authentication authentication,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max) {
    return ResponseEntity.ok(
        transactionService.spending(
            userService.getCurrentAccountOfUser(authentication),
            TransactionFilter.of(start, end, null, tags, min, max)));
  }

  @GetMapping("/income")
  ResponseEntity<BigDecimal> getIncome(
      Authentication authentication,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max) {
    return ResponseEntity.ok(
        transactionService.income(
            userService.getCurrentAccountOfUser(authentication),
            TransactionFilter.of(start, end, null, tags, min, max)));
  }

  @GetMapping("/balance")
  ResponseEntity<BigDecimal> getBalance(Authentication authentication) {
    return ResponseEntity.ok(
        transactionService.balance(userService.getCurrentAccountOfUser(authentication)));
  }
}
