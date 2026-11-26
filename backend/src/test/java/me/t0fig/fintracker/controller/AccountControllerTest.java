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
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AccountController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class AccountControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AccountService accountService;
  @MockitoBean private UserService userService;

  private User user;

  @BeforeEach
  void setUp() {
    user = new User(JwtFixture.USERNAME, JwtFixture.KEYCLOAK_ID);
    when(userService.getUser(any())).thenReturn(user);
  }

  private static Account account(long id, String name) {
    Account account = new Account(name);
    account.setId(id);
    return account;
  }

  @Test
  void listingRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
  }

  @Test
  void listingReturnsIdAndName() throws Exception {
    when(accountService.getAllByOwner(user))
        .thenReturn(List.of(account(1L, "MAIN"), account(2L, "SAVINGS")));

    mockMvc
        .perform(get("/api/v1/accounts").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1))
        .andExpect(jsonPath("$[0].name").value("MAIN"))
        .andExpect(jsonPath("$[1].id").value(2))
        .andExpect(jsonPath("$[1].name").value("SAVINGS"));
  }

  @Test
  void accountsAreScopedToTheResolvedOwner() throws Exception {
    when(accountService.getAllByOwner(user)).thenReturn(List.of());

    mockMvc.perform(get("/api/v1/accounts").with(bearer())).andExpect(status().isOk());

    verify(accountService).getAllByOwner(user);
  }

  @Test
  void creatingReturnsCreatedWithLocationAndId() throws Exception {
    when(accountService.add("SAVINGS", user)).thenReturn(9L);

    mockMvc
        .perform(
            post("/api/v1/accounts")
                .contentType("application/json")
                .content("{\"name\":\"SAVINGS\"}")
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/accounts/9"))
        .andExpect(content().string("9"));
  }

  @Test
  void renamingReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/accounts/1")
                .contentType("application/json")
                .content("{\"id\":1,\"name\":\"RENAMED\"}")
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(accountService).renameByIdAndOwner(eq(1L), eq("RENAMED"), eq(user));
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/accounts/1").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(accountService).deleteByIdAndOwner(1L, user);
  }

  @Test
  void aNonNumericIdIsABadRequest() throws Exception {
    mockMvc
        .perform(delete("/api/v1/accounts/not-a-number").with(bearer()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void anAccountCanBeReadByItsId() throws Exception {
    when(accountService.getByIdAndOwner(2L, user)).thenReturn(account(2, "SAVINGS"));

    mockMvc
        .perform(get("/api/v1/accounts/2").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(2))
        .andExpect(jsonPath("$.name").value("SAVINGS"));
  }

  @Test
  void anotherOwnersAccountIsNotFound() throws Exception {
    when(accountService.getByIdAndOwner(3L, user))
        .thenThrow(
            new me.t0fig.fintracker.exception.NotFoundException("Account with id 3 not found!"));

    mockMvc.perform(get("/api/v1/accounts/3").with(bearer())).andExpect(status().isNotFound());
  }
}
