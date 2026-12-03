package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.time.LocalDate;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.CsvExportDTO;
import me.t0fig.fintracker.service.CsvImportExportService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

@WebMvcTest(CsvImportExportController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class CsvImportExportControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CsvImportExportService csvImportExportService;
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
  void exportIsServedAsACsvAttachment() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("Name,Category\ncoffee,EXPENSE\n");

    mockMvc
        .perform(exportRequest("{}"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
        .andExpect(
            header()
                .string("Content-Disposition", Matchers.containsString("-fintracker-export.csv")))
        .andExpect(content().string("Name,Category\ncoffee,EXPENSE\n"));
  }

  @Test
  void theExportOptionsAreSnakeCaseFieldsOfTheBody() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("");

    mockMvc
        .perform(
            exportRequest(
                """
                {"start": "2026-01-01", "type": "income", "category_id": ["4", "none"],
                 "tags": ["food"], "q": "bonus",
                 "field_separator": ";", "include_header": false,
                 "encrypted": true, "password": "secret"}
                """))
        .andExpect(status().isOk());

    ArgumentCaptor<TransactionFilter> filter = ArgumentCaptor.forClass(TransactionFilter.class);
    verify(csvImportExportService)
        .export(eq(account), filter.capture(), eq(";"), eq(false), eq(true), eq("secret"));
    assertThat(filter.getValue().start()).isEqualTo(LocalDate.of(2026, 1, 1));
    assertThat(filter.getValue().type()).isEqualTo(TransactionType.INCOME);
    assertThat(filter.getValue().categoryIds()).containsExactly(4L);
    assertThat(filter.getValue().uncategorised()).isTrue();
    assertThat(filter.getValue().tags()).containsExactly("food");
    assertThat(filter.getValue().query()).isEqualTo("bonus");
  }

  @Test
  void theExportIsNoLongerAGetWithTheFiltersInTheUrl() throws Exception {
    mockMvc
        .perform(get("/api/v1/accounts/1/csv").param("password", "secret").with(bearer()))
        .andExpect(status().is4xxClientError());
    Mockito.verifyNoInteractions(csvImportExportService);
  }

  @Test
  void theExportRequestDoesNotPrintThePassword() {
    CsvExportDTO request =
        new CsvExportDTO(
            null, null, null, null, null, null, null, null, null, null, true, "secret");

    assertThat(request.toString()).doesNotContain("secret");
  }

  @Test
  void importAcceptsAMultipartUploadAndCountsTheRestoredRows() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.csv", "text/csv", "Name\ncoffee\n".getBytes());
    when(csvImportExportService.importCsv(eq(account), any(), isNull(), isNull(), isNull()))
        .thenReturn(1);

    mockMvc
        .perform(multipart("/api/v1/accounts/1/csv").file(file).with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.restored").value(1));

    verify(csvImportExportService).importCsv(eq(account), any(), isNull(), isNull(), isNull());
  }

  @Test
  void theImportPasswordIsReadFromTheBody() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.csv", "text/csv", "Name\ncoffee\n".getBytes());
    MockMultipartFile password =
        new MockMultipartFile("password", "", "text/plain", "secret".getBytes());

    mockMvc
        .perform(
            multipart("/api/v1/accounts/1/csv")
                .file(file)
                .file(password)
                .param("encrypted", "true")
                .with(bearer()))
        .andExpect(status().isOk());

    verify(csvImportExportService).importCsv(eq(account), any(), isNull(), eq(true), eq("secret"));
  }

  @Test
  void anImportPasswordInTheUrlIsIgnored() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.csv", "text/csv", "Name\ncoffee\n".getBytes());

    mockMvc
        .perform(
            multipart("/api/v1/accounts/1/csv")
                .file(file)
                .param("password", "secret")
                .with(bearer()))
        .andExpect(status().isOk());

    verify(csvImportExportService).importCsv(eq(account), any(), isNull(), isNull(), isNull());
  }

  private static MockHttpServletRequestBuilder exportRequest(String json) {
    return post("/api/v1/accounts/1/csv/export")
        .contentType(MediaType.APPLICATION_JSON)
        .content(json)
        .with(bearer());
  }

  @Test
  void importRejectsANonCsvFile() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.txt", "text/plain", "x".getBytes());

    mockMvc
        .perform(multipart("/api/v1/accounts/1/csv").file(file).with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(
            MockMvcResultMatchers.jsonPath("$.detail").value("The file type should be csv!"));
    Mockito.verifyNoInteractions(csvImportExportService);
  }

  @Test
  void aCsvFileIsRecognisedByItsNameWhateverItsContentType() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "export.CSV", "application/octet-stream", "x".getBytes());

    mockMvc
        .perform(multipart("/api/v1/accounts/1/csv").file(file).with(bearer()))
        .andExpect(status().isOk());
  }
}
