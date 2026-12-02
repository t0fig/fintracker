package me.t0fig.fintracker.controller;

import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import me.t0fig.fintracker.model.TransactionCursor;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.CategoriseRequestDTO;
import me.t0fig.fintracker.model.dto.CategoryTotalDTO;
import me.t0fig.fintracker.model.dto.MonthTotalDTO;
import me.t0fig.fintracker.model.dto.PayeeDTO;
import me.t0fig.fintracker.model.dto.TransactionDTO;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.service.TransactionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/accounts/{accountId}/transactions")
public class TransactionController {

  private static final int DEFAULT_PAGE_SIZE = 50;

  private final TransactionService transactionService;
  private final Clock clock;

  public TransactionController(TransactionService transactionService, Clock clock) {
    this.clock = clock;
    this.transactionService = transactionService;
  }

  @GetMapping
  @ApiResponse(
      responseCode = "200",
      useReturnTypeSchema = true,
      headers = {
        @Header(
            name = "X-Total-Count",
            description = "Rows matching the filters; sent only for the first page",
            schema = @Schema(type = "integer", format = "int64")),
        @Header(
            name = "X-Next-Cursor",
            description = "Pass as after to get the next page; absent on the last page",
            schema = @Schema(type = "string"))
      })
  public ResponseEntity<List<TransactionDTO>> getAllFiltered(
      Account account,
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
      @RequestParam(required = false) String after,
      @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int size) {
    TransactionFilter filter =
        TransactionFilter.of(start, end, type, categoryIds, tags, min, max, q).withPayee(payee);
    TransactionQueries.Slice result =
        transactionService.page(
            account, filter, after == null ? null : TransactionCursor.parse(after), size);
    ResponseEntity.BodyBuilder response = ResponseEntity.ok();
    if (result.total() != null) {
      response.header("X-Total-Count", String.valueOf(result.total()));
    }
    if (result.next() != null) {
      response.header("X-Next-Cursor", result.next().encode());
    }
    return response.body(result.transactions().stream().map(Transaction::toDTO).toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<TransactionDTO> get(Account account, @PathVariable Long id) {
    return ResponseEntity.ok(transactionService.getByIdAndAccount(id, account).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(
      Account account, @Valid @RequestBody TransactionDTO transactionDTO) {
    Long id = transactionService.add(account, transactionDTO.toTransaction(account.today(clock)));
    return ResponseEntity.created(
            URI.create("/api/v1/accounts/" + account.getId() + "/transactions/" + id))
        .body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Account account, @PathVariable Long id, @Valid @RequestBody TransactionDTO transactionDTO) {
    transactionService.updateByIdAndAccount(
        id, account, transactionDTO.toTransaction(account.today(clock)));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Account account, @PathVariable Long id) {
    transactionService.deleteTransactionByIdAndAccount(id, account);
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PostMapping("/categorise")
  public ResponseEntity<Void> categorise(
      Account account, @Valid @RequestBody CategoriseRequestDTO request) {
    transactionService.categorise(account, request.ids(), request.categoryId());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/payees")
  public ResponseEntity<List<PayeeDTO>> getPayees(Account account) {
    return ResponseEntity.ok(
        transactionService.latestPayees(account).stream().map(Payee::toDTO).toList());
  }

  @GetMapping("/spending")
  public ResponseEntity<BigDecimal> getSpending(
      Account account,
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
            account, TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q)));
  }

  @GetMapping("/income")
  public ResponseEntity<BigDecimal> getIncome(
      Account account,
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
            account, TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q)));
  }

  @GetMapping("/balance")
  public ResponseEntity<BigDecimal> getBalance(Account account) {
    return ResponseEntity.ok(transactionService.balance(account));
  }

  @GetMapping("/spending-by-category")
  public ResponseEntity<List<CategoryTotalDTO>> getSpendingByCategory(
      Account account,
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
                account, TransactionFilter.of(start, end, null, categoryIds, tags, min, max, q))
            .stream()
            .map(CategoryTotal::toDTO)
            .toList());
  }

  @GetMapping("/monthly-totals")
  public ResponseEntity<List<MonthTotalDTO>> getMonthlyTotals(
      Account account, @RequestParam(defaultValue = "6") int months) {
    return ResponseEntity.ok(
        transactionService
            .monthlyTotals(account, YearMonth.from(account.today(clock)), months)
            .stream()
            .map(MonthTotal::toDTO)
            .toList());
  }
}
