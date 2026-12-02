package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Set;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.CsvExportDTO;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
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

  @PostMapping(value = "/export", produces = "text/csv")
  public ResponseEntity<String> export(
      Authentication auth, @Valid @RequestBody CsvExportDTO request) {
    Account account = userService.getCurrentAccountOfUser(auth);
    String csv =
        csvImportExportService.export(
            account,
            request.filter(),
            request.fieldSeparator(),
            request.includeHeader(),
            request.encrypted(),
            request.password());
    return ResponseEntity.ok()
        .contentType(CSV)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(account.today(clock) + "-fintracker-export.csv")
                .build()
                .toString())
        .body(csv);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PostMapping
  public ResponseEntity<Void> importCSV(
      Authentication auth,
      @RequestParam("file") MultipartFile file,
      @RequestParam(name = "field_separator", required = false) String fieldSeparator,
      @RequestParam(required = false) Boolean encrypted,
      @RequestPart(required = false) String password) {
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
