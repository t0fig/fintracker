package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oauth2.test.webmvc.AutoConfigureAddonsWebmvcResourceServerSecurity;
import java.time.Instant;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@org.springframework.context.annotation.Import(me.t0fig.fintracker.config.ClockConfig.class)
class UserControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private UserService userService;

  private User user;
  private Account current;

  @BeforeEach
  void setUp() {
    user = new User(JwtFixture.USERNAME, JwtFixture.KEYCLOAK_ID);
    current = new Account("MAIN");
    current.setId(1L);
    user.setCurrentAccount(current);
    when(userService.getUser(any())).thenReturn(user);
    when(userService.getCurrentAccountOfUser(any())).thenReturn(current);
  }

  @Test
  void theProfileRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/user")).andExpect(status().isUnauthorized());
  }

  @Test
  void theProfileUsesSnakeCaseAndTheTokenExpiry() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/user")
                .with(
                    org.springframework.security.test.web.servlet.request
                        .SecurityMockMvcRequestPostProcessors.jwt()
                        .jwt(
                            builder ->
                                builder
                                    .claim("sub", JwtFixture.KEYCLOAK_ID)
                                    .claim("preferred_username", JwtFixture.USERNAME)
                                    .expiresAt(Instant.parse("2026-03-09T10:15:30Z")))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value(JwtFixture.USERNAME))
        .andExpect(jsonPath("$.current_account").value("MAIN"))
        .andExpect(jsonPath("$.exp").value("2026-03-09T10:15:30Z"))
        .andExpect(jsonPath("$.currentAccountName").doesNotExist())
        .andExpect(jsonPath("$.sessionExpiryTime").doesNotExist());
  }

  @Test
  void theCurrentAccountEndpointReturnsIdAndName() throws Exception {
    mockMvc
        .perform(get("/api/v1/user/current-account").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.name").value("MAIN"));
  }

  @Test
  void switchingAccountTakesTheIdFromTheBody() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/user/current-account")
                .contentType("application/json")
                .content("{\"id\":2,\"name\":\"ignored\"}")
                .with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(userService).setCurrentAccountOfUser(2L, user);
  }

  @Test
  void deletingTheUserReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/user").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(userService).deleteUser(user);
  }

  @Test
  void aUserWithoutACurrentAccountStillHasAProfile() throws Exception {
    user.setCurrentAccount(null);

    mockMvc.perform(get("/api/v1/user").with(bearer())).andExpect(status().isOk());
  }
}
