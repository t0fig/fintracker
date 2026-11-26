package me.t0fig.fintracker.controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

  private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
  private static final Set<String> CSV_CONTENT_TYPES =
      Set.of("text/csv", "application/csv", "application/vnd.ms-excel");

  private final CSVImportExportService csvImportExportService;
  private final UserService userService;
  private final Clock clock;

  public CSVImportExportController(
      CSVImportExportService csvImportExportService, UserService userService, Clock clock) {
    this.csvImportExportService = csvImportExportService;
    this.userService = userService;
    this.clock = clock;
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
            TransactionFilter.of(start, end, category, tags, min, max),
            fieldSeparator,
            includeHeader,
            encrypted,
            password);
    return ResponseEntity.ok()
        .contentType(CSV)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(LocalDate.now(clock) + "-fintracker-export.csv")
                .build()
                .toString())
        .body(csv);
  }

  @PostMapping
  public ResponseEntity<Void> importCSV(
      Authentication auth,
      @RequestParam("file") MultipartFile file,
      @RequestParam(name = "field_separator", required = false) String fieldSeparator,
      @RequestParam(required = false) Boolean encrypted,
      @RequestParam(required = false) String password) {
    if (!looksLikeCsv(file)) {
      throw new InvalidInputException("The file type should be csv!");
    }
    csvImportExportService.importCSV(
        userService.getCurrentAccountOfUser(auth), read(file), fieldSeparator, encrypted, password);
    return ResponseEntity.noContent().build();
  }

  private static boolean looksLikeCsv(MultipartFile file) {
    String type = file.getContentType();
    String name = file.getOriginalFilename();
    return (type != null && CSV_CONTENT_TYPES.contains(type.split(";")[0].trim()))
        || (name != null && name.toLowerCase(Locale.ROOT).endsWith(".csv"));
  }

  private static String read(MultipartFile file) {
    try {
      return new String(file.getBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("The uploaded file could not be read!", e);
    }
  }
}
