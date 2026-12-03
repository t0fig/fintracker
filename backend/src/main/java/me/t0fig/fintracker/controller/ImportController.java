package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.model.SkippedRow;
import me.t0fig.fintracker.model.dto.BankCheckDTO;
import me.t0fig.fintracker.model.dto.BankImportRequestDTO;
import me.t0fig.fintracker.model.dto.BankImportResultDTO;
import me.t0fig.fintracker.model.dto.BankLineDTO;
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
  public ResponseEntity<BankPreviewDTO> preview(
      Account account, @Valid @RequestBody BankPreviewRequestDTO request) {
    char separator =
        request.separator() == null || request.separator().isEmpty()
            ? BankStatementParser.detectSeparator(request.content())
            : BankMappingDTO.separatorChar(request.separator());
    List<BankStatementParser.Line> lines = BankStatementParser.lines(request.content(), separator);
    Map<String, Integer> layouts = layouts(lines, separator, request.headerRow());
    Optional<BankImportSetup> saved =
        Boolean.FALSE.equals(request.useSaved())
            ? Optional.empty()
            : bankImportService.savedSetup(account, layouts.keySet());
    BankStatementParser.Table table =
        table(lines, saved.map(setup -> layouts.get(setup.layout())).orElse(request.headerRow()));
    BankMapping guess =
        saved
            .map(setup -> setup.mapping().withHeaderRow(table.headerRow()))
            .orElseGet(() -> BankStatementParser.guess(table, separator));
    return ResponseEntity.ok(
        new BankPreviewDTO(
            lines.stream()
                .limit(BankStatementParser.HEADER_CANDIDATES)
                .map(line -> new BankLineDTO(line.number(), line.cells()))
                .toList(),
            table.header(),
            table.rows().stream().limit(PREVIEW_ROWS).map(BankStatementParser.Line::cells).toList(),
            table.rows().size(),
            BankMappingDTO.of(guess),
            saved.isPresent()));
  }

  private static Map<String, Integer> layouts(
      List<BankStatementParser.Line> lines, char separator, Integer headerRow) {
    Map<String, Integer> layouts = new LinkedHashMap<>();
    for (BankStatementParser.Line line :
        lines.subList(0, Math.min(BankStatementParser.HEADER_CANDIDATES, lines.size()))) {
      if (headerRow == null || line.number() == headerRow) {
        layouts.putIfAbsent(BankStatementParser.layout(separator, line.cells()), line.number());
      }
    }
    return layouts;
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
    BankImportService.Result result = bankImportService.importStatement(account, statement);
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
        table(
            BankStatementParser.lines(request.content(), mapping.separator()), mapping.headerRow()),
        mapping);
  }

  private static BankStatementParser.Table table(
      List<BankStatementParser.Line> lines, Integer headerRow) {
    return BankStatementParser.table(
        lines, headerRow == null ? BankStatementParser.guessHeader(lines) : headerRow);
  }
}
