package me.t0fig.fintracker.controller;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/csv")
public class CSVImportExportController {

  private final CSVImportExportService csvImportExportService;
  private final UserService userService;
  private final Clock clock;

  public CSVImportExportController(
      CSVImportExportService csvImportExportService, UserService userService, Clock clock) {
    this.clock = clock;
    this.csvImportExportService = csvImportExportService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<String> export(
      Authentication auth,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate start,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(required = false) Integer category,
      @RequestParam(required = false) List<String> tags,
      @RequestParam(required = false) BigDecimal min,
      @RequestParam(required = false) BigDecimal max,
      @RequestParam(name = "field_separator", required = false) String fieldSeparator,
      @RequestParam(name = "include_header", required = false) Boolean includeHeader,
      @RequestParam(required = false) Boolean encrypted,
      @RequestParam(required = false) String password) {
    String csv =
        csvImportExportService.export(
            userService.getCurrentAccountOfUser(auth),
            start,
            end,
            category,
            tags,
            min,
            max,
            fieldSeparator,
            includeHeader,
            encrypted,
            password);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            String.format(
                "attachment; filename=\"%s-csv-export.csv\"",
                LocalDate.now(clock).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))))
        .body(csv);
  }

  @PostMapping
  public ResponseEntity<Void> importCSV(
      Authentication auth,
      @RequestParam("file") MultipartFile file,
      @RequestParam(name = "field_separator", required = false) String fieldSeparator,
      @RequestParam(required = false) Boolean encrypted,
      @RequestParam(required = false) String password) {
    csvImportExportService.importCSV(
        userService.getCurrentAccountOfUser(auth), file, fieldSeparator, encrypted, password);
    return ResponseEntity.noContent().build();
  }
}
