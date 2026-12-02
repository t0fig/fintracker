package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.CsvRowDTO;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.CategoryService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// Lengths match the varchar(255) columns, so an oversized value is a 400, not a
// database error.
@WebMvcTest({
  AccountController.class,
  TagController.class,
  TransactionController.class,
  RepetitionController.class,
  CSVImportExportController.class,
  CategoryController.class,
  UserController.class
})
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class RequestValidationTest {

  private static final String LONG = "x".repeat(256);

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;
  @MockitoBean private AccountService accountService;
  @MockitoBean private TagService tagService;
  @MockitoBean private TransactionService transactionService;
  @MockitoBean private RepetitionService repetitionService;
  @MockitoBean private CSVImportExportService csvService;
  @MockitoBean private CategoryService categoryService;

  @BeforeEach
  void setUp() {
    when(userService.getAccount(any(), any())).thenReturn(new Account("main"));
  }

  private void rejects(MockHttpServletRequestBuilder request, String body, String detail)
      throws Exception {
    mockMvc
        .perform(request.with(bearer()).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(detail));
  }

  @Test
  void anAccountNeedsAName() throws Exception {
    rejects(post("/api/v1/accounts"), "{\"name\":\" \"}", "Account name is not provided!");
    rejects(put("/api/v1/accounts/1"), "{}", "Account name is not provided!");
    verifyNoInteractions(accountService);
  }

  @Test
  void anAccountNameFitsItsColumn() throws Exception {
    rejects(
        post("/api/v1/accounts"),
        "{\"name\":\"" + LONG + "\"}",
        "Account name must be at most 255 characters!");
  }

  @Test
  void aTagNeedsAName() throws Exception {
    rejects(post("/api/v1/accounts/1/tags"), "{\"name\":\"\"}", "Tag name is not provided!");
    verifyNoInteractions(tagService);
  }

  @Test
  void aTagNameFitsItsColumn() throws Exception {
    rejects(
        post("/api/v1/accounts/1/tags"),
        "{\"name\":\"" + LONG + "\"}",
        "Tag name must be at most 255 characters!");
  }

  @Test
  void transactionTextFieldsFitTheirColumns() throws Exception {
    rejects(
        post("/api/v1/accounts/1/transactions"),
        "{\"payee\":\"" + LONG + "\",\"amount\":1}",
        "Transaction name (payee) must be at most 255 characters!");
    rejects(
        put("/api/v1/accounts/1/transactions/1"),
        "{\"payee\":\"a\",\"amount\":1,\"memo\":\"" + LONG + "\"}",
        "Transaction note (memo) must be at most 255 characters!");
    rejects(
        post("/api/v1/accounts/1/transactions"),
        "{\"payee\":\"a\",\"amount\":1,\"tags\":[\"" + LONG + "\"]}",
        "Tag name must be at most 255 characters!");
    verifyNoInteractions(transactionService);
  }

  @Test
  void theAmountRulesAreTheSameForATransactionAndARecurringItem() throws Exception {
    String recurring =
        "{\"start_date\":\"2026-03-01\",\"frequency\":{\"type\":\"monthly\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},\"transaction\":";
    for (String[] amount :
        new String[][] {
          {"\"amount\":0.004", "Transaction amount must be greater than 0!"},
          {"\"amount\":999999999.995", "Transaction amount must be less than 1000000000!"},
          {"\"memo\":\"\"", "Transaction amount is not provided!"}
        }) {
      String template = "{\"payee\":\"rent\"," + amount[0] + "}";
      rejects(post("/api/v1/accounts/1/transactions"), template, amount[1]);
      rejects(post("/api/v1/accounts/1/repetitions"), recurring + template + "}", amount[1]);
    }
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        recurring + "{\"payee\":\" \",\"amount\":1}}",
        "Transaction name (payee) is not provided!");
    verifyNoInteractions(transactionService);
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void anAmountIsUnderTheFormsLimitOfOneBillion() throws Exception {
    rejects(
        post("/api/v1/accounts/1/transactions"),
        "{\"payee\":\"a\",\"amount\":1000000000}",
        "Transaction amount must be less than 1000000000!");
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\",\"frequency\":{\"type\":\"monthly\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},"
            + "\"transaction\":{\"payee\":\"rent\",\"amount\":1000000000}}",
        "Transaction amount must be less than 1000000000!");
    verifyNoInteractions(transactionService);
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void missingRepetitionPartsAreABadRequestNotAServerError() throws Exception {
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\",\"ending_condition\":{\"ending_type\":\"never\"},"
            + "\"transaction\":{\"payee\":\"rent\",\"amount\":1}}",
        "Repetition frequency is not provided!");
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"frequency\":{\"type\":\"monthly\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},"
            + "\"transaction\":{\"payee\":\"rent\",\"amount\":1}}",
        "Repetition start date is not provided!");
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void contradictoryRepetitionEndsAreRejected() throws Exception {
    String frequency = "\"frequency\":{\"type\":\"monthly\",\"value\":1},";
    String template = "\"transaction\":{\"payee\":\"rent\",\"amount\":1}";
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\","
            + frequency
            + "\"ending_condition\":{\"ending_type\":\"count\",\"count\":0},"
            + template
            + "}",
        "Repetition count is not provided or is invalid (it should be at least 1)!");
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\","
            + frequency
            + "\"ending_condition\":{\"ending_type\":\"date\",\"ending_date\":\"2026-02-01\"},"
            + template
            + "}",
        "Repetition end date must not be before its start date!");
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void repetitionSizeIsBounded() throws Exception {
    String template = "\"transaction\":{\"payee\":\"rent\",\"amount\":1}";
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\",\"frequency\":{\"type\":\"daily\",\"value\":1001},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},"
            + template
            + "}",
        "Repetition frequency value must be at most 1000!");
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\",\"frequency\":{\"type\":\"daily\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"count\",\"count\":10001},"
            + template
            + "}",
        "Repetition count must be at most 10000!");
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"1900-01-01\",\"frequency\":{\"type\":\"daily\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},"
            + template
            + "}",
        "Repetition start date must be at most 10 years in the past!");
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void anUnknownTypeIsRejectedInsteadOfBecomingAnExpense() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/transactions")
                .with(bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payee\":\"a\",\"amount\":1,\"type\":\"sideways\"}"))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(transactionService);
  }

  @Test
  void aCategoryNeedsANameGroupKindColorAndIcon() throws Exception {
    rejects(
        post("/api/v1/accounts/1/categories"),
        "{\"name\":\" \",\"group\":\"Food\",\"kind\":\"expense\",\"color\":\"amber\",\"icon\":\"x\"}",
        "Category name is not provided!");
    rejects(
        post("/api/v1/accounts/1/categories"),
        "{\"name\":\"Food\",\"group\":\"Food\",\"color\":\"amber\",\"icon\":\"x\"}",
        "Category kind is not provided!");
    rejects(
        put("/api/v1/accounts/1/categories/1"),
        "{\"name\":\"Food\",\"group\":\"Food\",\"kind\":\"expense\",\"icon\":\"x\"}",
        "Category color is not provided!");
    rejects(
        post("/api/v1/accounts/1/categories"),
        "{\"name\":\"Food\",\"group\":\"Food\",\"kind\":\"expense\",\"color\":\"amber\","
            + "\"icon\":\"12345678901234567\"}",
        "Category icon must be at most 16 characters!");
    verifyNoInteractions(categoryService);
  }

  @Test
  void anAccountCurrencyIsAnIsoCode() throws Exception {
    rejects(
        post("/api/v1/accounts"),
        "{\"name\":\"MAIN\",\"currency\":\"euro\"}",
        "Account currency must be a 3-letter ISO code!");
    verifyNoInteractions(accountService);
  }

  @Test
  void switchingAccountNeedsAnId() throws Exception {
    rejects(put("/api/v1/user/current-account"), "{}", "Account id is not provided!");
  }

  @Test
  void aUniqueNameConflictIsAConflictNotAServerError() throws Exception {
    when(tagService.add(any(), any()))
        .thenThrow(new DataIntegrityViolationException("uq_tags_account_name"));

    mockMvc
        .perform(
            post("/api/v1/accounts/1/tags")
                .with(bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"food\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("The request conflicts with existing data!"));
  }

  @Test
  void aStrayIllegalArgumentExceptionIsAServerErrorWithoutItsMessage() throws Exception {
    when(tagService.add(any(), any())).thenThrow(new IllegalArgumentException("internal detail"));

    mockMvc
        .perform(
            post("/api/v1/accounts/1/tags")
                .with(bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"food\"}"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.detail").value("Unexpected error occurred!"));
  }

  @Test
  void aRepetitionValidatesItsTemplateTransaction() throws Exception {
    rejects(
        post("/api/v1/accounts/1/repetitions"),
        "{\"start_date\":\"2026-03-01\",\"frequency\":{\"type\":\"monthly\",\"value\":1},"
            + "\"ending_condition\":{\"ending_type\":\"never\"},"
            + "\"transaction\":{\"payee\":\""
            + LONG
            + "\",\"amount\":1}}",
        "Transaction name (payee) must be at most 255 characters!");
    verify(repetitionService, never()).add(any(), any());
  }

  @Test
  void aRejectedCsvRowIsABadRequest() throws Exception {
    var violations =
        Validation.buildDefaultValidatorFactory()
            .getValidator()
            .validate(
                new CsvRowDTO(
                    LocalDate.now(),
                    LONG,
                    TransactionType.EXPENSE,
                    "",
                    BigDecimal.ONE,
                    List.of(),
                    ""));
    doThrow(new ConstraintViolationException(violations))
        .when(csvService)
        .importCSV(any(), any(), any(), any(), any());

    mockMvc
        .perform(
            multipart("/api/v1/accounts/1/csv")
                .file(new MockMultipartFile("file", "a.csv", "text/csv", new byte[] {1}))
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.detail").value("Transaction name (payee) must be at most 255 characters!"));
  }
}
