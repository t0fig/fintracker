package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.service.CSVImportExportService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CSVImportExportController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class CSVImportExportControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CSVImportExportService csvImportExportService;
  @MockitoBean private UserService userService;

  private Account account;

  @BeforeEach
  void setUp() {
    account = new Account("main");
    when(userService.getCurrentAccountOfUser(any())).thenReturn(account);
  }

  @Test
  void exportRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/csv")).andExpect(status().isUnauthorized());
  }

  @Test
  void exportIsServedAsACsvAttachment() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("Name,Category\ncoffee,EXPENSE\n");

    mockMvc
        .perform(get("/api/v1/csv").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
        .andExpect(
            header()
                .string(
                    "Content-Disposition",
                    org.hamcrest.Matchers.containsString("-fintracker-export.csv")))
        .andExpect(content().string("Name,Category\ncoffee,EXPENSE\n"));
  }

  @Test
  void theCamelCaseSeparatorParameterIsIgnored() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("");

    mockMvc
        .perform(get("/api/v1/csv").param("fieldSeparator", ";").with(bearer()))
        .andExpect(status().isOk());

    verify(csvImportExportService).export(eq(account), any(), isNull(), any(), any(), any());
  }

  @Test
  void theSeparatorParameterIsSnakeCase() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("");

    mockMvc
        .perform(get("/api/v1/csv").param("field_separator", ";").with(bearer()))
        .andExpect(status().isOk());

    verify(csvImportExportService).export(eq(account), any(), eq(";"), any(), any(), any());
  }

  @Test
  void theHeaderFlagIsSnakeCaseToo() throws Exception {
    when(csvImportExportService.export(eq(account), any(), any(), any(), any(), any()))
        .thenReturn("");

    mockMvc
        .perform(get("/api/v1/csv").param("include_header", "false").with(bearer()))
        .andExpect(status().isOk());

    verify(csvImportExportService).export(eq(account), any(), any(), eq(false), any(), any());
  }

  @Test
  void importAcceptsAMultipartUpload() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.csv", "text/csv", "Name\ncoffee\n".getBytes());

    mockMvc
        .perform(multipart("/api/v1/csv").file(file).with(bearer()))
        .andExpect(status().isNoContent());

    verify(csvImportExportService).importCSV(eq(account), any(), isNull(), isNull(), isNull());
  }

  @Test
  void importRejectsANonCsvFile() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.txt", "text/plain", "x".getBytes());

    mockMvc
        .perform(multipart("/api/v1/csv").file(file).with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.detail")
                .value("The file type should be csv!"));
    org.mockito.Mockito.verifyNoInteractions(csvImportExportService);
  }

  @Test
  void aCsvFileIsRecognisedByItsNameWhateverItsContentType() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "export.CSV", "application/octet-stream", "x".getBytes());

    mockMvc
        .perform(multipart("/api/v1/csv").file(file).with(bearer()))
        .andExpect(status().isNoContent());
  }
}
