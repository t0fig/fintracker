package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.assertj.core.api.Assertions.assertThat;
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
import java.math.BigDecimal;
import java.util.List;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.service.CategoryService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CategoryController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class CategoryControllerTest {

  private static final String PETS =
      """
      {"name": " Pets ", "group": "Other", "kind": "expense", "color": "teal", "icon": "🐾"}
      """;

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CategoryService categoryService;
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
  void listingUsesLowercaseWireValuesAndTheGroupName() throws Exception {
    Category salary =
        new Category("Salary", "Income", CategoryKind.INCOME, CategoryColor.EMERALD, "💼", 0);
    salary.setId(3L);
    when(categoryService.getAllByAccount(account)).thenReturn(List.of(salary));

    mockMvc
        .perform(get("/api/v1/accounts/1/categories").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(3))
        .andExpect(jsonPath("$[0].name").value("Salary"))
        .andExpect(jsonPath("$[0].group").value("Income"))
        .andExpect(jsonPath("$[0].kind").value("income"))
        .andExpect(jsonPath("$[0].color").value("emerald"))
        .andExpect(jsonPath("$[0].icon").value("💼"))
        .andExpect(jsonPath("$[0].position").value(0));
  }

  @Test
  void creatingReturnsCreatedWithLocationAndTrimsTheText() throws Exception {
    ArgumentCaptor<Category> created = ArgumentCaptor.forClass(Category.class);
    when(categoryService.add(eq(account), created.capture())).thenReturn(9L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS)
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/accounts/1/categories/9"))
        .andExpect(content().string("9"));

    assertThat(created.getValue().getName()).isEqualTo("Pets");
    assertThat(created.getValue().getKind()).isEqualTo(CategoryKind.EXPENSE);
    assertThat(created.getValue().getColor()).isEqualTo(CategoryColor.TEAL);
    assertThat(created.getValue().getPosition()).isNull();
  }

  @Test
  void aMonthlyLimitIsRoundedToCentsAndListed() throws Exception {
    ArgumentCaptor<Category> created = ArgumentCaptor.forClass(Category.class);
    when(categoryService.add(eq(account), created.capture())).thenReturn(9L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS.replace("}", ", \"monthly_limit\": 400.005}"))
                .with(bearer()))
        .andExpect(status().isCreated());

    assertThat(created.getValue().getMonthlyLimit()).isEqualTo(new BigDecimal("400.01"));
    when(categoryService.getAllByAccount(account)).thenReturn(List.of(created.getValue()));
    mockMvc
        .perform(get("/api/v1/accounts/1/categories").with(bearer()))
        .andExpect(jsonPath("$[0].monthly_limit").value(400.01));
  }

  @Test
  void onlyASpendingCategoryCanHaveAMonthlyLimit() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS.replace("expense", "income").replace("}", ", \"monthly_limit\": 50}"))
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.detail").value("Only a spending category can have a monthly limit!"));
  }

  @Test
  void aMonthlyLimitMustBeLessThanTheAmountCap() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS.replace("}", ", \"monthly_limit\": 999999999.995}"))
                .with(bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value(Matchers.containsString("less than 1000000000")));
  }

  @Test
  void anUnknownColorIsABadRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/accounts/1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS.replace("teal", "gold"))
                .with(bearer()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void updatingAndDeletingReturnNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/accounts/1/categories/4")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PETS)
                .with(bearer()))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(delete("/api/v1/accounts/1/categories/4").with(bearer()))
        .andExpect(status().isNoContent());

    verify(categoryService).updateByIdAndAccount(eq(4L), eq(account), any());
    verify(categoryService).deleteByIdAndAccount(4L, account);
  }

  @Test
  void anotherAccountsCategoryIsNotFound() throws Exception {
    when(categoryService.getByIdAndAccount(7L, account))
        .thenThrow(new NotFoundException("Category with id 7 not found!"));

    mockMvc
        .perform(get("/api/v1/accounts/1/categories/7").with(bearer()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.detail").value("Category with id 7 not found!"));
  }
}
