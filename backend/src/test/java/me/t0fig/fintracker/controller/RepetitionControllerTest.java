package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.assertj.core.api.Assertions;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RepetitionController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class RepetitionControllerTest {

  private static final String BODY =
      """
      {
        "start_date": "2026-03-01",
        "frequency": { "type": "monthly", "value": 1 },
        "ending_condition": { "ending_type": "count", "count": 3 },
        "transaction": { "payee": "rent", "amount": 800.0, "type": "expense" }
      }
      """;

  @Autowired private MockMvc mockMvc;

  @MockitoBean private RepetitionService repetitionService;
  @MockitoBean private UserService userService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    account.setId(1L);
    when(userService.getAccount(any(), any())).thenReturn(account);
  }

  private static Repetition stored() {
    Repetition repetition =
        new Repetition(
            LocalDate.of(2026, 3, 1),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndAfterXTimes(3));
    repetition.setId(5L);
    repetition.setTransaction(
        Transaction.builder()
            .payee("rent")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(800))
            .date(LocalDate.of(2026, 3, 1))
            .memo("")
            .build());
    return repetition;
  }

  @Test
  void listingReturnsTheNestedWireShape() throws Exception {
    when(repetitionService.getRepetitions(account)).thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/accounts/1/repetitions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(5))
        .andExpect(jsonPath("$[0].start_date").value("2026-03-01"))
        .andExpect(jsonPath("$[0].frequency.type").value("monthly"))
        .andExpect(jsonPath("$[0].frequency.value").value(1))
        .andExpect(jsonPath("$[0].ending_condition.ending_type").value("count"))
        .andExpect(jsonPath("$[0].ending_condition.count").value(3))
        .andExpect(jsonPath("$[0].transaction.payee").value("rent"))
        .andExpect(jsonPath("$[0].ended").exists())
        .andExpect(jsonPath("$[0]").value(Matchers.hasKey("next_date")));
  }

  @Test
  void creatingReturnsCreatedWithLocationAndId() throws Exception {
    when(repetitionService.add(eq(account), any(Repetition.class))).thenReturn(11L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/repetitions")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/accounts/1/repetitions/11"))
        .andExpect(content().string("11"));
  }

  @Test
  void creatingParsesTheNestedBody() throws Exception {
    when(repetitionService.add(eq(account), any(Repetition.class))).thenReturn(11L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/repetitions")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isCreated());

    ArgumentCaptor<Repetition> captor = ArgumentCaptor.forClass(Repetition.class);
    verify(repetitionService).add(eq(account), captor.capture());
    Assertions.assertThat(captor.getValue().getStartDate()).isEqualTo(LocalDate.of(2026, 3, 1));
    Assertions.assertThat(captor.getValue().getRepetitionEnd())
        .isInstanceOf(RepetitionEndAfterXTimes.class);
  }

  @Test
  void aMissingEndingTypeIsRejected() throws Exception {
    String body =
        """
        {
          "start_date": "2026-03-01",
          "frequency": { "type": "monthly", "value": 1 },
          "ending_condition": { "count": 3 },
          "transaction": { "payee": "rent", "amount": 800.0, "type": "expense" }
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/accounts/1/repetitions")
                .contentType("application/json")
                .content(body)
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(Matchers.containsString("end type")));
  }

  @Test
  void updatingReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/accounts/1/repetitions/5")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(repetitionService)
        .updateByIdAndAccount(eq(5L), ArgumentMatchers.same(account), any(Repetition.class));
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/accounts/1/repetitions/5").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(repetitionService).deleteByIdAndAccount(5L, account);
  }

  @Test
  void aRepetitionCanBeReadByItsId() throws Exception {
    when(repetitionService.getByIdAndAccount(5L, account)).thenReturn(stored());

    mockMvc
        .perform(get("/api/v1/accounts/1/repetitions/5").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(5))
        .andExpect(jsonPath("$.start_date").value("2026-03-01"));
  }

  @Test
  void anotherAccountsRepetitionIsNotFound() throws Exception {
    when(repetitionService.getByIdAndAccount(6L, account))
        .thenThrow(new NotFoundException("Repetition with id 6 not found!"));

    mockMvc
        .perform(get("/api/v1/accounts/1/repetitions/6").with(bearer()))
        .andExpect(status().isNotFound());
  }
}
