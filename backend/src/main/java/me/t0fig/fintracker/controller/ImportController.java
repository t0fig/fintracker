package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.model.SkippedRow;
import me.t0fig.fintracker.model.dto.BankCheckDTO;
import me.t0fig.fintracker.model.dto.BankImportRequestDTO;
import me.t0fig.fintracker.model.dto.BankImportResultDTO;
import me.t0fig.fintracker.model.dto.BankMappingDTO;
import me.t0fig.fintracker.model.dto.BankPreviewDTO;
import me.t0fig.fintracker.model.dto.BankPreviewRequestDTO;
import me.t0fig.fintracker.service.BankImportService;
import me.t0fig.fintracker.service.BankStatementParser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}/imports")
public class ImportController {

  private static final int PREVIEW_ROWS = 8;

  private final BankImportService bankImportService;

  public ImportController(BankImportService bankImportService) {
    this.bankImportService = bankImportService;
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
            table.rows().stream().limit(PREVIEW_ROWS).map(BankStatementParser.Line::cells).toList(),
            table.rows().size(),
            BankMappingDTO.of(BankStatementParser.guess(table, separator))));
  }

  @PostMapping("/bank/check")
  public ResponseEntity<BankCheckDTO> check(
      Account account, @Valid @RequestBody BankImportRequestDTO request) {
    BankStatement statement = statement(request);
    List<PlannedRow> planned = bankImportService.plan(account, statement.rows());
    BankImportService.Result result = BankImportService.Result.of(planned);
    return ResponseEntity.ok(
        new BankCheckDTO(
            result.imported(),
            result.duplicates(),
            result.zero(),
            result.categorised(),
            planned.stream().map(PlannedRow::toDTO).toList(),
            statement.skipped().stream().map(SkippedRow::toDTO).toList()));
  }

  @PostMapping("/bank")
  public ResponseEntity<BankImportResultDTO> importStatement(
      Account account, @Valid @RequestBody BankImportRequestDTO request) {
    BankStatement statement = statement(request);
    BankImportService.Result result = bankImportService.importRows(account, statement.rows());
    return ResponseEntity.ok(
        new BankImportResultDTO(
            result.imported(),
            result.duplicates(),
            result.zero(),
            result.categorised(),
            statement.skipped().size()));
  }

  private static BankStatement statement(BankImportRequestDTO request) {
    BankMapping mapping = request.mapping().toMapping();
    return BankStatementParser.parse(
        BankStatementParser.read(request.content(), mapping.separator()), mapping);
  }
}
