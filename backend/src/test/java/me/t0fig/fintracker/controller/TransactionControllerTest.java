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
import java.util.Set;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransactionController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
class TransactionControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;
  @MockitoBean private TransactionService transactionService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    when(userService.getCurrentAccountOfUser(any())).thenReturn(account);
  }

  private static Transaction stored() {
    Tag tag = new Tag("food");
    Transaction transaction =
        Transaction.builder()
            .name("coffee")
            .category(Category.EXPENSE)
            .amount(me.t0fig.fintracker.Money.money(4.5))
            .date(LocalDate.of(2026, 3, 9))
            .description("morning")
            .tags(Set.of(tag))
            .build();
    transaction.setId(1L);
    return transaction;
  }

  @Test
  void listingRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/transactions")).andExpect(status().isUnauthorized());
  }

  @Test
  void creatingRequiresAuthentication() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType("application/json")
                .content("{\"name\":\"x\",\"amount\":1.0,\"category\":1}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void listingReturnsTheWireShape() throws Exception {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), any(), any(), any(), any(), any(), any()))
        .thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/transactions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].name").value("coffee"))
        .andExpect(jsonPath("$[0].description").value("morning"))
        .andExpect(jsonPath("$[0].amount").value(4.5))
        .andExpect(jsonPath("$[0].category").value(1))
        .andExpect(jsonPath("$[0].tags[0]").value("food"))
        .andExpect(jsonPath("$[0].date").value("2026-03-09"));
  }

  @Test
  void theCategoryKeyIsCategoryNotCategoryId() throws Exception {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), any(), any(), any(), any(), any(), any()))
        .thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/transactions").with(bearer()))
        .andExpect(jsonPath("$[0].categoryId").doesNotExist())
        .andExpect(jsonPath("$[0].category").exists());
  }

  @Test
  void filterDatesAreParsedFromIsoDates() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/transactions")
                .param("start", "2026-01-01")
                .param("end", "2026-01-31")
                .with(bearer()))
        .andExpect(status().isOk());

    org.mockito.ArgumentCaptor<LocalDate> start =
        org.mockito.ArgumentCaptor.forClass(LocalDate.class);
    org.mockito.ArgumentCaptor<LocalDate> end =
        org.mockito.ArgumentCaptor.forClass(LocalDate.class);
    verify(transactionService)
        .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), start.capture(), end.capture(), any(), any(), any(), any());
    org.assertj.core.api.Assertions.assertThat(start.getValue())
        .isEqualTo(LocalDate.of(2026, 1, 1));
    org.assertj.core.api.Assertions.assertThat(end.getValue()).isEqualTo(LocalDate.of(2026, 1, 31));
  }

  @Test
  void anIsoFilterDateIsSilentlyAcceptedToo() throws Exception {
    mockMvc
        .perform(get("/api/v1/transactions").param("start", "2026-01-02").with(bearer()))
        .andExpect(status().isOk());

    org.mockito.ArgumentCaptor<LocalDate> start =
        org.mockito.ArgumentCaptor.forClass(LocalDate.class);
    verify(transactionService)
        .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), start.capture(), any(), any(), any(), any(), any());
    org.assertj.core.api.Assertions.assertThat(start.getValue())
        .isEqualTo(LocalDate.of(2026, 1, 2));
  }

  @Test
  void anUnparseableFilterDateIsRejected() throws Exception {
    mockMvc
        .perform(get("/api/v1/transactions").param("start", "not-a-date").with(bearer()))
        .andExpect(status().is4xxClientError());
  }

  @Test
  void pageParametersReturnASliceAndTheTotal() throws Exception {
    when(transactionService.getPage(
            eq(account), any(), any(), any(), any(), any(), any(), eq(1), eq(2)))
        .thenReturn(
            new org.springframework.data.domain.PageImpl<>(
                List.of(stored()), org.springframework.data.domain.PageRequest.of(1, 2), 5));

    mockMvc
        .perform(get("/api/v1/transactions").param("page", "1").param("size", "2").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string("X-Total-Count", "5"))
        .andExpect(jsonPath("$[0].name").value("coffee"));
  }

  @Test
  void withoutPageParametersTheWholeListIsReturned() throws Exception {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), any(), any(), any(), any(), any(), any()))
        .thenReturn(List.of(stored()));

    mockMvc
        .perform(get("/api/v1/transactions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .doesNotExist("X-Total-Count"));
  }

  @Test
  void everyFilterParameterIsOptional() throws Exception {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            eq(account), eq(null), eq(null), eq(null), eq(null), eq(null), eq(null)))
        .thenReturn(List.of());

    mockMvc.perform(get("/api/v1/transactions").with(bearer())).andExpect(status().isOk());
  }

  @Test
  void fetchingOneTransactionReturnsIt() throws Exception {
    when(transactionService.getByIdAndAccount(1L, account)).thenReturn(stored());

    mockMvc
        .perform(get("/api/v1/transactions/1").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("coffee"));
  }

  @Test
  void anUnknownTransactionIsNotFound() throws Exception {
    when(transactionService.getByIdAndAccount(99L, account))
        .thenThrow(
            new me.t0fig.fintracker.exception.NotFoundException(
                "Transaction with id 99 not found!"));

    mockMvc
        .perform(get("/api/v1/transactions/99").with(bearer()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.detail").value("Transaction with id 99 not found!"));
  }

  @Test
  void creatingReturnsCreatedWithLocationAndId() throws Exception {
    when(transactionService.add(eq(account), any(Transaction.class))).thenReturn(7L);

    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType("application/json")
                .content(
                    "{\"name\":\"coffee\",\"amount\":4.5,\"category\":1,\"date\":\"2026-03-09\"}")
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/transactions/7"))
        .andExpect(content().string("7"));
  }

  @Test
  void aBodyDateIsParsedFromIsoDates() throws Exception {
    when(transactionService.add(eq(account), any(Transaction.class))).thenReturn(7L);

    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType("application/json")
                .content(
                    "{\"name\":\"coffee\",\"amount\":4.5,\"category\":1,\"date\":\"2026-03-09\"}")
                .with(bearer()))
        .andExpect(status().isCreated());

    org.mockito.ArgumentCaptor<Transaction> captor =
        org.mockito.ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    org.assertj.core.api.Assertions.assertThat(captor.getValue().getDate())
        .isEqualTo(LocalDate.of(2026, 3, 9));
  }

  @Test
  void aNonPositiveAmountIsRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType("application/json")
                .content("{\"name\":\"coffee\",\"amount\":0,\"category\":1}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("amount")));
  }

  @Test
  void aBlankNameIsRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType("application/json")
                .content("{\"name\":\"  \",\"amount\":4.5,\"category\":1}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("name")));
  }

  @Test
  void updatingReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/transactions/1")
                .contentType("application/json")
                .content("{\"name\":\"coffee\",\"amount\":4.5,\"category\":1}")
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(transactionService)
        .updateByIdAndAccount(
            eq(1L), org.mockito.ArgumentMatchers.same(account), any(Transaction.class));
  }

  @Test
  void updatingAnUnknownTransactionIsNotFound() throws Exception {
    org.mockito.Mockito.doThrow(new NotFoundException("Transaction with id 99 not found!"))
        .when(transactionService)
        .updateByIdAndAccount(eq(99L), eq(account), any(Transaction.class));

    mockMvc
        .perform(
            put("/api/v1/transactions/99")
                .contentType("application/json")
                .content("{\"name\":\"coffee\",\"amount\":4.5,\"category\":1}")
                .with(bearer()))
        .andExpect(status().isNotFound());
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/transactions/1").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(transactionService).deleteTransactionByIdAndAccount(1L, account);
  }

  @Test
  void theAggregateEndpointsReturnBareNumbers() throws Exception {
    when(transactionService.getSpendingByAccountDuringByTagsBetweenAmount(
            eq(account), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(25.5));
    when(transactionService.getIncomeByAccountDuringByTagsBetweenAmount(
            eq(account), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(100));
    when(transactionService.getBalanceOf(account))
        .thenReturn(me.t0fig.fintracker.Money.money(74.5));

    mockMvc
        .perform(get("/api/v1/transactions/spending").with(bearer()))
        .andExpect(content().string("25.50"));
    mockMvc
        .perform(get("/api/v1/transactions/income").with(bearer()))
        .andExpect(content().string("100.00"));
    mockMvc
        .perform(get("/api/v1/transactions/balance").with(bearer()))
        .andExpect(content().string("74.50"));
  }

  @Test
  void theOperatingAccountIsNeverTakenFromTheRequest() throws Exception {
    mockMvc
        .perform(get("/api/v1/transactions").param("account", "999").with(bearer()))
        .andExpect(status().isOk());

    verify(transactionService)
        .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            org.mockito.ArgumentMatchers.same(account), any(), any(), any(), any(), any(), any());
    org.mockito.Mockito.verifyNoMoreInteractions(transactionService);
  }
}
