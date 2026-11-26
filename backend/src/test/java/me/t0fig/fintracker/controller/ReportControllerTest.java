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
import java.time.LocalDate;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.service.ReportService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class ReportControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private ReportService reportService;
  @MockitoBean private UserService userService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    when(userService.getCurrentAccountOfUser(any())).thenReturn(account);
    when(reportService.generateReport(eq(account), any())).thenReturn("%PDF-1.7 fake".getBytes());
  }

  @Test
  void theReportRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/report")).andExpect(status().isUnauthorized());
  }

  @Test
  void theReportIsServedAsAPdfAttachment() throws Exception {
    mockMvc
        .perform(get("/api/v1/report").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andExpect(header().string("Content-Length", "13"))
        .andExpect(
            header()
                .string(
                    "Content-Disposition",
                    org.hamcrest.Matchers.containsString("attachment; filename=")))
        .andExpect(content().bytes("%PDF-1.7 fake".getBytes()));
  }

  @Test
  void theFilenameCarriesTheIsoDate() throws Exception {
    mockMvc
        .perform(get("/api/v1/report").with(bearer()))
        .andExpect(
            header()
                .string(
                    "Content-Disposition",
                    org.hamcrest.Matchers.containsString(
                        LocalDate.now() + "-fintracker-report.pdf")));
  }

  @Test
  void theFilterParametersAreForwarded() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/report")
                .param("start", "2026-01-01")
                .param("end", "2026-01-31")
                .param("category", "1")
                .param("tags", "food")
                .param("min", "5.0")
                .param("max", "50.0")
                .with(bearer()))
        .andExpect(status().isOk());

    org.mockito.Mockito.verify(reportService)
        .generateReport(
            eq(account),
            eq(
                new me.t0fig.fintracker.model.TransactionFilter(
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 1, 31),
                    me.t0fig.fintracker.model.Category.EXPENSE,
                    java.util.List.of("food"),
                    new java.math.BigDecimal("5.0"),
                    new java.math.BigDecimal("50.0"))));
  }
}
