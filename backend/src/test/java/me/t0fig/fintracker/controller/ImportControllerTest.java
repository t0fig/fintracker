package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.util.List;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.service.BankImportService;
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

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BankImportService bankImportService;
  @MockitoBean private UserService userService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    when(userService.getCurrentAccountOfUser(any())).thenReturn(account);
  }

  @Test
  void thePreviewDetectsTheSeparatorAndGuessesTheMapping() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/imports/bank/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + CSV + "\"}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.columns[2]").value("Amount"))
        .andExpect(jsonPath("$.rows[0][1]").value("Corner Market"))
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.guess.separator").value(";"))
        .andExpect(jsonPath("$.guess.date_format").value("dd.MM.uuuu"))
        .andExpect(jsonPath("$.guess.amount_column").value("Amount"))
        .andExpect(jsonPath("$.guess.decimal_comma").value(true));
  }

  @Test
  void anImportParsesWithTheMappingAndReportsTheCounts() throws Exception {
    when(bankImportService.importRows(eq(account), any()))
        .thenReturn(new BankImportService.Result(1, 0, 0, 1));

    mockMvc
        .perform(
            post("/api/v1/imports/bank")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\""
                        + CSV
                        + "\",\"mapping\":{\"separator\":\";\",\"date_column\":\"Date\","
                        + "\"date_format\":\"dd.MM.uuuu\",\"payee_column\":\"Payee\","
                        + "\"amount_column\":\"Amount\",\"decimal_comma\":true}}")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imported").value(1))
        .andExpect(jsonPath("$.categorised").value(1));

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<BankRow>> rows = ArgumentCaptor.forClass(List.class);
    verify(bankImportService).importRows(eq(account), rows.capture());
    assertThat(rows.getValue())
        .singleElement()
        .extracting(BankRow::payee)
        .isEqualTo("Corner Market");
  }

  @Test
  void aBadRowIsABadRequestNamingTheLine() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/imports/bank")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"content\":\"Date;Payee;Amount\\n31.02.2026;Corner Market;1\\n\",\"mapping\":"
                        + "{\"separator\":\";\",\"date_column\":\"Date\",\"date_format\":\"dd.MM.uuuu\","
                        + "\"payee_column\":\"Payee\",\"amount_column\":\"Amount\"}}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Line 2 has an invalid date!"));
    verifyNoInteractions(bankImportService);
  }
}
