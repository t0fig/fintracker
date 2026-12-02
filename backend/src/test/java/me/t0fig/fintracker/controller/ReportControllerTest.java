package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.ReportService;
import me.t0fig.fintracker.service.UserService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class ReportControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private ReportService reportService;
  @MockitoBean private UserService userService;
  @MockitoBean private RepetitionService repetitionService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    account.setId(1L);
    when(userService.getAccount(any(), any())).thenReturn(account);
    when(reportService.generateReport(eq(account), any())).thenReturn("%PDF-1.7 fake".getBytes());
  }

  @Test
  void theReportIsServedAsAPdfAttachment() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/report").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andExpect(header().string("Content-Length", "13"))
        .andExpect(
            header()
                .string("Content-Disposition", Matchers.containsString("attachment; filename=")))
        .andExpect(content().bytes("%PDF-1.7 fake".getBytes()));
  }

  @Test
  void theFilenameCarriesTheIsoDate() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/report").with(bearer()))
        .andExpect(
            header()
                .string(
                    "Content-Disposition",
                    Matchers.containsString(LocalDate.now() + "-fintracker-report.pdf")));
  }

  @Test
  void theFilterParametersAreForwarded() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/accounts/1/report")
                .param("start", "2026-01-01")
                .param("end", "2026-01-31")
                .param("type", "expense")
                .param("category_id", "3", "none")
                .param("tags", "food")
                .param("min", "5.0")
                .param("max", "50.0")
                .param("q", "rewe")
                .with(bearer()))
        .andExpect(status().isOk());

    Mockito.verify(reportService)
        .generateReport(
            eq(account),
            eq(
                new TransactionFilter(
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 1, 31),
                    TransactionType.EXPENSE,
                    List.of(3L),
                    true,
                    List.of("food"),
                    new BigDecimal("5.0"),
                    new BigDecimal("50.0"),
                    "rewe",
                    null)));
  }

  @Test
  void anUnknownTypeIsABadRequest() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/report").param("type", "sideways").with(bearer()))
        .andExpect(status().isBadRequest());
    Mockito.verifyNoInteractions(reportService);
  }
}
