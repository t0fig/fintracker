package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.TransactionSystemException;

// Shape rules on request bodies: rejected with a 400 problem whose detail names
// the field, before any service runs. Lengths match the varchar(255) columns,
// so an oversized value is a 400 rather than a database error.
@WebMvcTest({
  AccountController.class,
  TagController.class,
  TransactionController.class,
  RepetitionController.class,
  CSVImportExportController.class
})
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class RequestValidationTest {

  private static final String LONG = "x".repeat(256);

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;
  @MockitoBean private AccountService accountService;
  @MockitoBean private TagService tagService;
  @MockitoBean private TransactionService transactionService;
  @MockitoBean private RepetitionService repetitionService;
  @MockitoBean private CSVImportExportService csvService;

  @BeforeEach
  void setUp() {
    when(userService.getCurrentAccountOfUser(any())).thenReturn(new Account("main"));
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
    rejects(post("/api/v1/tags"), "{\"name\":\"\"}", "Tag name is not provided!");
    verifyNoInteractions(tagService);
  }

  @Test
  void aTagNameFitsItsColumn() throws Exception {
    rejects(
        post("/api/v1/tags"),
        "{\"name\":\"" + LONG + "\"}",
        "Tag name must be at most 255 characters!");
  }

  @Test
  void transactionTextFieldsFitTheirColumns() throws Exception {
    rejects(
        post("/api/v1/transactions"),
        "{\"name\":\"" + LONG + "\",\"amount\":1}",
        "Transaction name must be at most 255 characters!");
    rejects(
        put("/api/v1/transactions/1"),
        "{\"name\":\"a\",\"amount\":1,\"description\":\"" + LONG + "\"}",
        "Transaction description must be at most 255 characters!");
    rejects(
        post("/api/v1/transactions"),
        "{\"name\":\"a\",\"amount\":1,\"tags\":[\"" + LONG + "\"]}",
        "Tag name must be at most 255 characters!");
    verifyNoInteractions(transactionService);
  }

  @Test
  void aTransactionAmountFitsItsColumn() throws Exception {
    rejects(
        post("/api/v1/transactions"),
        "{\"name\":\"a\",\"amount\":100000000000000000}",
        "Transaction amount must be less than 100000000000000000!");
  }

  @Test
  void aRepetitionValidatesItsTemplateTransaction() throws Exception {
    rejects(
        post("/api/v1/repetitions"),
        "{\"transaction\":{\"name\":\"" + LONG + "\",\"amount\":1}}",
        "Transaction name must be at most 255 characters!");
    verifyNoInteractions(repetitionService);
  }

  // CSV import has no request DTO: the entity check fires at commit, wrapped in
  // a TransactionSystemException, and must still surface as a 400.
  @Test
  void anEntityViolationAtCommitIsABadRequest() throws Exception {
    var violations =
        Validation.buildDefaultValidatorFactory()
            .getValidator()
            .validate(
                Transaction.builder()
                    .name(LONG)
                    .category(Category.EXPENSE)
                    .amount(BigDecimal.ONE)
                    .date(LocalDate.now())
                    .build());
    doThrow(
            new TransactionSystemException(
                "Could not commit JPA transaction", new ConstraintViolationException(violations)))
        .when(csvService)
        .importCSV(any(), any(), any(), any(), any());

    mockMvc
        .perform(
            multipart("/api/v1/csv")
                .file(new MockMultipartFile("file", "a.csv", "text/csv", new byte[] {1}))
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Transaction name must be at most 255 characters!"));
  }
}
