package me.t0fig.fintracker.controller;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.service.ReportService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/report")
public class ReportController {

  private final ReportService reportService;
  private final UserService userService;
  private final Clock clock;

  public ReportController(ReportService reportService, UserService userService, Clock clock) {
    this.clock = clock;
    this.reportService = reportService;
    this.userService = userService;
  }

  @GetMapping(produces = MediaType.APPLICATION_PDF_VALUE)
  public ResponseEntity<byte[]> getReport(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) TransactionType type,
      @RequestParam(name = "category_id", required = false) List<String> categoryIds,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(required = false) String q) {
    Account account = userService.getCurrentAccountOfUser(auth);
    byte[] pdf =
        reportService.generateReport(
            account, TransactionFilter.of(start, end, type, categoryIds, tags, min, max, q));
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(account.today(clock) + "-fintracker-report.pdf")
                .build()
                .toString())
        .body(pdf);
  }
}
