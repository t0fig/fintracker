package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.service.BankImportService;
import me.t0fig.fintracker.service.BankStatementParser;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ImportController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class ImportControllerTest {

  private static final String CSV = "Date;Payee;Amount\\n03.11.2026;Corner Market;-64,20\\n";
  private static final String SAVED_LAYOUT =
      "Statement;Main\\nDate;Payee;Amount;Info\\n03.11.2026;Shop;-1,00;x\\n";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BankImportService bankImportService;
  @MockitoBean private UserService userService;
  @MockitoBean private RepetitionService repetitionService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    account.setId(1L);
    when(userService.getAccount(any(), any())).thenReturn(account);
  }

  @Test
  void thePreviewDetectsTheSeparatorAndGuessesTheMapping() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + CSV + "\"}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.columns[2]").value("Amount"))
        .andExpect(jsonPath("$.rows[0][1]").value("Corner Market"))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.guess.separator").value(";"))
        .andExpect(jsonPath("$.guess.header_row").value(1))
        .andExpect(jsonPath("$.guess.date_format").value("d.M.uuuu"))
        .andExpect(jsonPath("$.guess.amount_column").value("Amount"))
        .andExpect(jsonPath("$.guess.decimal_comma").value(true));
  }

  @Test
  void aChosenHeaderLineDecidesTheColumnsAndTheFirstLinesAreReturned() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\"Statement;Main\\nDate;Payee;Amount\\n03.11.2026;Shop;-1,00\\n\","
                        + "\"separator\":\";\",\"header_row\":1}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lines[1].number").value(2))
        .andExpect(jsonPath("$.lines[1].cells[0]").value("Date"))
        .andExpect(jsonPath("$.columns[0]").value("Statement"))
        .andExpect(jsonPath("$.total").value(2))
        .andExpect(jsonPath("$.guess.header_row").value(1));
  }

  @Test
  void aSavedSetupForTheLayoutIsAppliedToThePreview() throws Exception {
    when(bankImportService.savedSetup(eq(account), any()))
        .thenReturn(
            Optional.of(
                new BankImportSetup(
                    BankStatementParser.layout(';', List.of("Date", "Payee", "Amount", "Info")),
                    new BankMapping(
                        ';',
                        5,
                        "Date",
                        BankDateFormat.DAY_MONTH_YEAR_DOT,
                        "Payee",
                        "Info",
                        "Amount",
                        null,
                        null,
                        null,
                        List.of(),
                        true,
                        false))));

    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + SAVED_LAYOUT + "\"}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.saved").value(true))
        .andExpect(jsonPath("$.columns[3]").value("Info"))
        .andExpect(jsonPath("$.guess.memo_column").value("Info"))
        .andExpect(jsonPath("$.guess.header_row").value(2));
  }

  @Test
  void aPreviewCanLeaveTheSavedSetupOut() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + SAVED_LAYOUT + "\",\"use_saved\":false}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.saved").value(false))
        .andExpect(jsonPath("$.guess.memo_column").isEmpty());
    verify(bankImportService, never()).savedSetup(any(), any());
  }

  @Test
  void anImportParsesWithTheMappingAndReportsTheCounts() throws Exception {
    when(bankImportService.importStatement(eq(account), any()))
        .thenReturn(new BankImportService.Result(1, 0, 0, 1));

    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\""
                        + CSV
                        + "\",\"mapping\":{\"separator\":\";\",\"date_column\":\"Date\","
                        + "\"date_format\":\"d.M.uuuu\",\"payee_column\":\"Payee\","
                        + "\"amount_column\":\"Amount\",\"decimal_comma\":true}}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imported").value(1))
        .andExpect(jsonPath("$.categorised").value(1));

    ArgumentCaptor<BankStatement> statement = ArgumentCaptor.forClass(BankStatement.class);
    verify(bankImportService).importStatement(eq(account), statement.capture());
    assertThat(statement.getValue().rows())
        .singleElement()
        .extracting(BankRow::payee)
        .isEqualTo("Corner Market");
    assertThat(statement.getValue().layout())
        .isEqualTo(BankStatementParser.layout(';', List.of("Date", "Payee", "Amount")));
  }

  @Test
  void aCheckReturnsEveryInterpretedRowWithItsStatus() throws Exception {
    when(bankImportService.plan(eq(account), any()))
        .thenAnswer(invocation -> {
          List<BankRow> rows = invocation.getArgument(1);
          return List.of(new PlannedRow(rows.getFirst(), PlannedRow.Status.DUPLICATE, 5L));
        });

    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/check")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\""
                        + CSV
                        + "\",\"mapping\":{\"separator\":\";\",\"date_column\":\"Date\","
                        + "\"date_format\":\"d.M.uuuu\",\"payee_column\":\"Payee\","
                        + "\"amount_column\":\"Amount\",\"decimal_comma\":true}}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imported").value(0))
        .andExpect(jsonPath("$.duplicates").value(1))
        .andExpect(jsonPath("$.rows[0].date").value("2026-11-03"))
        .andExpect(jsonPath("$.rows[0].payee").value("Corner Market"))
        .andExpect(jsonPath("$.rows[0].amount").value(64.2))
        .andExpect(jsonPath("$.rows[0].type").value("expense"))
        .andExpect(jsonPath("$.rows[0].category_id").value(5))
        .andExpect(jsonPath("$.rows[0].status").value("duplicate"));
    verify(bankImportService, never()).importStatement(any(), any());
  }

  @Test
  void aBadRowIsListedAsSkippedWhileTheRestIsChecked() throws Exception {
    when(bankImportService.plan(eq(account), any()))
        .thenAnswer(invocation -> {
          List<BankRow> rows = invocation.getArgument(1);
          return rows.stream()
              .map(row -> new PlannedRow(row, PlannedRow.Status.NEW, null))
              .toList();
        });

    mockMvc
        .perform(
            post("/api/v1/accounts/1/imports/bank/check")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\"Date;Payee;Amount\\n31.02.2026;Corner Market;1\\n"
                        + "01.11.2026;Kiosk;2\\n\",\"mapping\":"
                        + "{\"separator\":\";\",\"date_column\":\"Date\",\"date_format\":\"d.M.uuuu\","
                        + "\"payee_column\":\"Payee\",\"amount_column\":\"Amount\"}}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows[0].payee").value("Kiosk"))
        .andExpect(jsonPath("$.skipped[0].line").value(2))
        .andExpect(jsonPath("$.skipped[0].reason").value("31.02.2026 is not a date"));
  }
}
