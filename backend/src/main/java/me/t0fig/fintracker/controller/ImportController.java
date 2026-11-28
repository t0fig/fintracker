package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.util.List;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.dto.BankImportRequestDTO;
import me.t0fig.fintracker.model.dto.BankImportResultDTO;
import me.t0fig.fintracker.model.dto.BankMappingDTO;
import me.t0fig.fintracker.model.dto.BankPreviewDTO;
import me.t0fig.fintracker.model.dto.BankPreviewRequestDTO;
import me.t0fig.fintracker.service.BankImportService;
import me.t0fig.fintracker.service.BankStatementParser;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/imports")
public class ImportController {

  private static final int PREVIEW_ROWS = 8;

  private final BankImportService bankImportService;
  private final UserService userService;

  public ImportController(BankImportService bankImportService, UserService userService) {
    this.bankImportService = bankImportService;
    this.userService = userService;
  }

  @PostMapping("/bank/preview")
  public ResponseEntity<BankPreviewDTO> preview(@Valid @RequestBody BankPreviewRequestDTO request) {
    char separator =
        request.separator() == null || request.separator().isEmpty()
            ? BankStatementParser.detectSeparator(request.content())
            : BankMappingDTO.separatorChar(request.separator());
    BankStatementParser.Table table = BankStatementParser.read(request.content(), separator);
    return ResponseEntity.ok(
        new BankPreviewDTO(
            table.header(),
            table.rows().stream().limit(PREVIEW_ROWS).toList(),
            table.rows().size(),
            BankMappingDTO.of(BankStatementParser.guess(table, separator))));
  }

  @PostMapping("/bank")
  public ResponseEntity<BankImportResultDTO> importStatement(
      Authentication auth, @Valid @RequestBody BankImportRequestDTO request) {
    BankMapping mapping = request.mapping().toMapping();
    List<BankRow> rows =
        BankStatementParser.parse(
            BankStatementParser.read(request.content(), mapping.separator()), mapping);
    BankImportService.Result result =
        bankImportService.importRows(userService.getCurrentAccountOfUser(auth), rows);
    return ResponseEntity.ok(
        new BankImportResultDTO(
            result.imported(), result.duplicates(), result.zero(), result.categorised()));
  }
}
