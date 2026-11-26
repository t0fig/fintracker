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
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RepetitionController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class RepetitionControllerTest {

  private static final String BODY =
      """
      {
        "start_date": "2026-03-01",
        "frequency": { "type": "monthly", "value": 1 },
        "ending_condition": { "ending_type": "count", "count": 3 },
        "transaction": { "name": "rent", "amount": 800.0, "category": 1 }
      }
      """;

  @Autowired private MockMvc mockMvc;

  @MockitoBean private RepetitionService repetitionService;
  @MockitoBean private UserService userService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    when(userService.getCurrentAccountOfUser(any())).thenReturn(account);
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
            .name("rent")
            .category(Category.EXPENSE)
            .amount(me.t0fig.fintracker.Money.money(800))
            .date(LocalDate.of(2026, 3, 1))
            .description("")
            .build());
    return repetition;
  }

  @Test
  void listingRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/repetitions")).andExpect(status().isUnauthorized());
  }

  @Test
  void listingReturnsTheNestedWireShape() throws Exception {
    when(repetitionService.getRepetitions(account)).thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/repetitions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(5))
        .andExpect(jsonPath("$[0].start_date").value("2026-03-01"))
        .andExpect(jsonPath("$[0].frequency.type").value("monthly"))
        .andExpect(jsonPath("$[0].frequency.value").value(1))
        .andExpect(jsonPath("$[0].ending_condition.ending_type").value("count"))
        .andExpect(jsonPath("$[0].ending_condition.count").value(3))
        .andExpect(jsonPath("$[0].transaction.name").value("rent"))
        .andExpect(jsonPath("$[0].ended").exists());
  }

  @Test
  void theWireNamesAreSnakeCaseNotTheJavaFieldNames() throws Exception {
    when(repetitionService.getRepetitions(account)).thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/repetitions").with(bearer()))
        .andExpect(jsonPath("$[0].startDate").doesNotExist())
        .andExpect(jsonPath("$[0].endingCondition").doesNotExist())
        .andExpect(jsonPath("$[0].transactionDTO").doesNotExist());
  }

  @Test
  void creatingReturnsCreatedWithLocationAndId() throws Exception {
    when(repetitionService.add(eq(account), any(Repetition.class))).thenReturn(11L);

    mockMvc
        .perform(
            post("/api/v1/repetitions")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/repetitions/11"))
        .andExpect(content().string("11"));
  }

  @Test
  void creatingParsesTheNestedBody() throws Exception {
    when(repetitionService.add(eq(account), any(Repetition.class))).thenReturn(11L);

    mockMvc
        .perform(
            post("/api/v1/repetitions")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isCreated());

    org.mockito.ArgumentCaptor<Repetition> captor =
        org.mockito.ArgumentCaptor.forClass(Repetition.class);
    verify(repetitionService).add(eq(account), captor.capture());
    org.assertj.core.api.Assertions.assertThat(captor.getValue().getStartDate())
        .isEqualTo(LocalDate.of(2026, 3, 1));
    org.assertj.core.api.Assertions.assertThat(captor.getValue().getRepetitionEnd())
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
          "transaction": { "name": "rent", "amount": 800.0, "category": 1 }
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/repetitions")
                .contentType("application/json")
                .content(body)
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("end type")));
  }

  @Test
  void updatingReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/repetitions/5")
                .contentType("application/json")
                .content(BODY)
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(repetitionService)
        .updateByIdAndAccount(
            eq(5L), org.mockito.ArgumentMatchers.same(account), any(Repetition.class));
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/repetitions/5").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(repetitionService).deleteByIdAndAccount(5L, account);
  }

  @Test
  void aRepetitionCanBeReadByItsId() throws Exception {
    when(repetitionService.getByIdAndAccount(5L, account)).thenReturn(stored());

    mockMvc
        .perform(get("/api/v1/repetitions/5").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(5))
        .andExpect(jsonPath("$.start_date").value("2026-03-01"));
  }

  @Test
  void anotherAccountsRepetitionIsNotFound() throws Exception {
    when(repetitionService.getByIdAndAccount(6L, account))
        .thenThrow(
            new me.t0fig.fintracker.exception.NotFoundException("Repetition with id 6 not found!"));

    mockMvc.perform(get("/api/v1/repetitions/6").with(bearer())).andExpect(status().isNotFound());
  }
}
