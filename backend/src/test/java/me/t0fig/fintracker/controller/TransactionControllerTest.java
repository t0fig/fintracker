package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionCursor;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.assertj.core.api.Assertions;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

@WebMvcTest(TransactionController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class TransactionControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;
  @MockitoBean private RepetitionService repetitionService;
  @MockitoBean private TransactionService transactionService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    account.setId(1L);
    when(userService.getAccount(any(), any())).thenReturn(account);
  }

  private static Transaction stored() {
    Tag tag = new Tag("food");
    Transaction transaction =
        Transaction.builder()
            .payee("coffee")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(4.5))
            .date(LocalDate.of(2026, 3, 9))
            .memo("morning")
            .tags(Set.of(tag))
            .build();
    transaction.setId(1L);
    return transaction;
  }

  @Test
  void listingReturnsTheWireShape() throws Exception {
    when(transactionService.page(eq(account), any(), isNull(), eq(50)))
        .thenReturn(new TransactionQueries.Slice(List.of(stored()), 1L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].payee").value("coffee"))
        .andExpect(jsonPath("$[0].memo").value("morning"))
        .andExpect(jsonPath("$[0].amount").value(4.5))
        .andExpect(jsonPath("$[0].type").value("expense"))
        .andExpect(jsonPath("$[0].category_id").value(Matchers.nullValue()))
        .andExpect(jsonPath("$[0].tags[0]").value("food"))
        .andExpect(jsonPath("$[0].date").value("2026-03-09"));
  }

  @Test
  void aCategorisedTransactionCarriesItsCategoryId() throws Exception {
    Transaction transaction = stored();
    transaction.setCategory(Category.reference(12L));
    when(transactionService.getByIdAndAccount(1L, account)).thenReturn(transaction);

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/1").with(bearer()))
        .andExpect(jsonPath("$.category_id").value(12));
  }

  @Test
  void theBodyNamesTheTypeAndCategoryForTheService() throws Exception {
    ArgumentCaptor<Transaction> created = ArgumentCaptor.forClass(Transaction.class);
    when(transactionService.add(eq(account), created.capture())).thenReturn(7L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions")
                .contentType("application/json")
                .content(
                    "{\"payee\":\"salary\",\"amount\":10,\"type\":\"income\",\"category_id\":3,"
                        + "\"memo\":\"May\"}")
                .with(bearer()))
        .andExpect(status().isCreated());

    Assertions.assertThat(created.getValue().getType()).isEqualTo(TransactionType.INCOME);
    Assertions.assertThat(created.getValue().getCategory().getId()).isEqualTo(3L);
    Assertions.assertThat(created.getValue().getMemo()).isEqualTo("May");
  }

  @Test
  void filterDatesAreParsedFromIsoDates() throws Exception {
    when(transactionService.page(eq(account), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions")
                .param("start", "2026-01-01")
                .param("end", "2026-01-31")
                .with(bearer()))
        .andExpect(status().isOk());

    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(transactionService).page(eq(account), filter.capture(), any(), anyInt());
    Assertions.assertThat(filter.getValue().start()).isEqualTo(LocalDate.of(2026, 1, 1));
    Assertions.assertThat(filter.getValue().end()).isEqualTo(LocalDate.of(2026, 1, 31));
  }

  @Test
  void typeCategoriesAndSearchAreReadFromTheQuery() throws Exception {
    when(transactionService.page(eq(account), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions")
                .param("type", "income")
                .param("category_id", "3", "none")
                .param("q", " rewe ")
                .with(bearer()))
        .andExpect(status().isOk());

    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(transactionService).page(eq(account), filter.capture(), any(), anyInt());
    Assertions.assertThat(filter.getValue().type()).isEqualTo(TransactionType.INCOME);
    Assertions.assertThat(filter.getValue().categoryIds()).containsExactly(3L);
    Assertions.assertThat(filter.getValue().uncategorised()).isTrue();
    Assertions.assertThat(filter.getValue().query()).isEqualTo("rewe");
  }

  @Test
  void anUnknownTypeOrCategoryIdIsABadRequest() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("type", "sideways").with(bearer()))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("category_id", "food").with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Invalid category id food!"));
  }

  @Test
  void theTotalsTakeTheSameCategoryAndSearchFilters() throws Exception {
    when(transactionService.spending(eq(account), any())).thenReturn(Money.money(1));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions/spending")
                .param("category_id", "none")
                .param("q", "kiosk")
                .with(bearer()))
        .andExpect(status().isOk());

    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(transactionService).spending(eq(account), filter.capture());
    Assertions.assertThat(filter.getValue().uncategorised()).isTrue();
    Assertions.assertThat(filter.getValue().query()).isEqualTo("kiosk");
  }

  @Test
  void aDayFirstFilterDateIsRejected() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("start", "02.01.2026").with(bearer()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void anUnparseableFilterDateIsRejected() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("start", "not-a-date").with(bearer()))
        .andExpect(status().is4xxClientError());
  }

  @Test
  void theCursorIsPassedOnAndTheNextOneIsReturnedWithoutRecounting() throws Exception {
    TransactionCursor after = new TransactionCursor(LocalDate.of(2026, 3, 9), 7L);
    TransactionCursor next = new TransactionCursor(LocalDate.of(2026, 3, 1), 3L);
    when(transactionService.page(eq(account), any(), eq(after), eq(2)))
        .thenReturn(new TransactionQueries.Slice(List.of(stored()), null, next));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions")
                .param("after", after.encode())
                .param("size", "2")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(MockMvcResultMatchers.header().doesNotExist("X-Total-Count"))
        .andExpect(MockMvcResultMatchers.header().string("X-Next-Cursor", next.encode()))
        .andExpect(jsonPath("$[0].payee").value("coffee"));
    Assertions.assertThat(TransactionCursor.parse(next.encode())).isEqualTo(next);
  }

  @Test
  void theLastPageHasNoNextCursor() throws Exception {
    when(transactionService.page(eq(account), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(stored()), 1L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(MockMvcResultMatchers.header().doesNotExist("X-Next-Cursor"));
  }

  @Test
  void anUnreadableCursorIsABadRequest() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions").param("after", "not a cursor").with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Invalid cursor!"));
    Mockito.verifyNoInteractions(transactionService);
  }

  @Test
  void aPageNumberNoLongerSelectsAPage() throws Exception {
    when(transactionService.page(eq(account), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("page", "3").with(bearer()))
        .andExpect(status().isOk());

    verify(transactionService).page(eq(account), any(), isNull(), eq(50));
  }

  @Test
  void withoutACursorTheFirstFiftyAreReturnedWithTheTotal() throws Exception {
    when(transactionService.page(eq(account), any(), isNull(), eq(50)))
        .thenReturn(new TransactionQueries.Slice(List.of(stored()), 120L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(MockMvcResultMatchers.header().string("X-Total-Count", "120"));
  }

  @Test
  void theClientCannotChooseTheSortOrder() throws Exception {
    when(transactionService.page(eq(account), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("sort", "amount,asc").with(bearer()))
        .andExpect(status().isOk());

    verify(transactionService).page(eq(account), any(), isNull(), eq(50));
  }

  @Test
  void everyFilterParameterIsOptional() throws Exception {
    when(transactionService.page(eq(account), eq(TransactionFilter.NONE), isNull(), eq(50)))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").with(bearer()))
        .andExpect(status().isOk());
  }

  @Test
  void fetchingOneTransactionReturnsIt() throws Exception {
    when(transactionService.getByIdAndAccount(1L, account)).thenReturn(stored());

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/1").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.payee").value("coffee"));
  }

  @Test
  void anUnknownTransactionIsNotFound() throws Exception {
    when(transactionService.getByIdAndAccount(99L, account))
        .thenThrow(new NotFoundException("Transaction with id 99 not found!"));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/99").with(bearer()))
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
            post("/api/v1/accounts/1/transactions")
                .contentType("application/json")
                .content(
                    "{\"payee\":\"coffee\",\"amount\":4.5,\"type\":\"expense\",\"date\":\"2026-03-09\"}")
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/accounts/1/transactions/7"))
        .andExpect(content().string("7"));
  }

  @Test
  void spendingByCategoryAndMonthlyTotalsHaveTheirWireShape() throws Exception {
    when(transactionService.spendingByCategory(eq(account), any()))
        .thenReturn(
            List.of(
                new CategoryTotal(4L, Money.money(800)), new CategoryTotal(null, Money.money(2))));
    when(transactionService.monthlyTotals(eq(account), any(), eq(2)))
        .thenReturn(
            List.of(
                new MonthTotal(YearMonth.of(2026, 10), Money.money(0), Money.money(5)),
                new MonthTotal(YearMonth.of(2026, 11), Money.money(3000), Money.money(800))));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions/spending-by-category")
                .param("start", "2026-11-01")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].category_id").value(4))
        .andExpect(jsonPath("$[0].amount").value(800))
        .andExpect(jsonPath("$[1].category_id").value(Matchers.nullValue()));
    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions/monthly-totals")
                .param("months", "2")
                .with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[1].month").value("2026-11"))
        .andExpect(jsonPath("$[1].income").value(3000))
        .andExpect(jsonPath("$[1].spending").value(800));
  }

  @Test
  void aBodyDateIsParsedFromIsoDates() throws Exception {
    when(transactionService.add(eq(account), any(Transaction.class))).thenReturn(7L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions")
                .contentType("application/json")
                .content(
                    "{\"payee\":\"coffee\",\"amount\":4.5,\"type\":\"expense\",\"date\":\"2026-03-09\"}")
                .with(bearer()))
        .andExpect(status().isCreated());

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    Assertions.assertThat(captor.getValue().getDate()).isEqualTo(LocalDate.of(2026, 3, 9));
  }

  @Test
  void aNonPositiveAmountIsRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions")
                .contentType("application/json")
                .content("{\"payee\":\"coffee\",\"amount\":0,\"type\":\"expense\"}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(Matchers.containsString("amount")));
  }

  @Test
  void aBlankNameIsRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions")
                .contentType("application/json")
                .content("{\"payee\":\"  \",\"amount\":4.5,\"type\":\"expense\"}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(Matchers.containsString("payee")));
  }

  @Test
  void updatingReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/accounts/1/transactions/1")
                .contentType("application/json")
                .content("{\"payee\":\"coffee\",\"amount\":4.5,\"type\":\"expense\"}")
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(transactionService)
        .updateByIdAndAccount(eq(1L), ArgumentMatchers.same(account), any(Transaction.class));
  }

  @Test
  void updatingAnUnknownTransactionIsNotFound() throws Exception {
    Mockito.doThrow(new NotFoundException("Transaction with id 99 not found!"))
        .when(transactionService)
        .updateByIdAndAccount(eq(99L), eq(account), any(Transaction.class));

    mockMvc
        .perform(
            put("/api/v1/accounts/1/transactions/99")
                .contentType("application/json")
                .content("{\"payee\":\"coffee\",\"amount\":4.5,\"type\":\"expense\"}")
                .with(bearer()))
        .andExpect(status().isNotFound());
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/accounts/1/transactions/1").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(transactionService).deleteTransactionByIdAndAccount(1L, account);
  }

  @Test
  void theAggregateEndpointsReturnBareNumbers() throws Exception {
    when(transactionService.spending(eq(account), any())).thenReturn(Money.money(25.5));
    when(transactionService.income(eq(account), any())).thenReturn(Money.money(100));
    when(transactionService.balance(account)).thenReturn(Money.money(74.5));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/spending").with(bearer()))
        .andExpect(content().string("25.50"));
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/income").with(bearer()))
        .andExpect(content().string("100.00"));
    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/balance").with(bearer()))
        .andExpect(content().string("74.50"));
  }

  @Test
  void categorisingPassesTheIdsAndCategoryAndReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions/categorise")
                .contentType("application/json")
                .content("{\"ids\": [4, 5], \"category_id\": 7}")
                .with(bearer()))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions/categorise")
                .contentType("application/json")
                .content("{\"ids\": [4], \"category_id\": null}")
                .with(bearer()))
        .andExpect(status().isNoContent());

    verify(transactionService).categorise(account, List.of(4L, 5L), 7L);
    verify(transactionService).categorise(account, List.of(4L), null);
  }

  @Test
  void categorisingNothingIsABadRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions/categorise")
                .contentType("application/json")
                .content("{\"ids\": [], \"category_id\": 7}")
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("No transactions are given!"));
    Mockito.verifyNoInteractions(transactionService);
  }

  @Test
  void payeesHaveTheirWireShape() throws Exception {
    when(transactionService.latestPayees(account))
        .thenReturn(
            List.of(
                new Payee("REWE", TransactionType.EXPENSE, 5L),
                new Payee("Employer", TransactionType.INCOME, null)));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions/payees").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].payee").value("REWE"))
        .andExpect(jsonPath("$[0].type").value("expense"))
        .andExpect(jsonPath("$[0].category_id").value(5))
        .andExpect(jsonPath("$[1].type").value("income"))
        .andExpect(jsonPath("$[1].category_id").value(Matchers.nullValue()));
  }

  @Test
  void thePayeeFilterIsReadFromTheQuery() throws Exception {
    when(transactionService.page(any(), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(
            get("/api/v1/accounts/1/transactions").param("payee", " Uber Trip ").with(bearer()))
        .andExpect(status().isOk());

    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(transactionService).page(eq(account), filter.capture(), any(), anyInt());
    Assertions.assertThat(filter.getValue().payee()).isEqualTo("Uber Trip");
  }

  @Test
  void theOperatingAccountIsNeverTakenFromTheRequest() throws Exception {
    when(transactionService.page(any(), any(), any(), anyInt()))
        .thenReturn(new TransactionQueries.Slice(List.of(), 0L, null));

    mockMvc
        .perform(get("/api/v1/accounts/1/transactions").param("account", "999").with(bearer()))
        .andExpect(status().isOk());

    verify(transactionService).page(ArgumentMatchers.same(account), any(), any(), anyInt());
    Mockito.verifyNoMoreInteractions(transactionService);
  }
}
