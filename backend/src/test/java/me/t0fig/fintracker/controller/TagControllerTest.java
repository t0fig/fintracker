package me.t0fig.fintracker.controller;

import static me.t0fig.fintracker.controller.JwtFixture.bearer;
import static org.mockito.ArgumentMatchers.any;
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
import java.util.Map;
import me.t0fig.fintracker.config.ClockConfig;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.TagUses;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TagController.class)
@AutoConfigureAddonsWebmvcResourceServerSecurity
@Import(ClockConfig.class)
class TagControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TagService tagService;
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
  void listingReturnsIdAndName() throws Exception {
    Tag tag = new Tag("food");
    tag.setId(3L);
    Tag unused = new Tag("old");
    unused.setId(4L);
    when(tagService.getAllByAccount(account)).thenReturn(List.of(tag, unused));
    when(tagService.useCounts(account)).thenReturn(Map.of(3L, new TagUses(12, 1)));

    mockMvc
        .perform(get("/api/v1/accounts/1/tags").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(3))
        .andExpect(jsonPath("$[0].name").value("food"))
        .andExpect(jsonPath("$[0].transaction_count").value(12))
        .andExpect(jsonPath("$[0].recurring_count").value(1))
        .andExpect(jsonPath("$[1].transaction_count").value(0))
        .andExpect(jsonPath("$[1].recurring_count").value(0));
  }

  @Test
  void renamingPassesTheNameAndWhetherToMerge() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/accounts/1/tags/3")
                .contentType("application/json")
                .content("{\"name\":\"groceries\"}")
                .with(bearer()))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(
            put("/api/v1/accounts/1/tags/3")
                .param("merge", "true")
                .contentType("application/json")
                .content("{\"name\":\"food\"}")
                .with(bearer()))
        .andExpect(status().isNoContent());

    verify(tagService).rename(3L, "groceries", false, account);
    verify(tagService).rename(3L, "food", true, account);
  }

  @Test
  void tagsAreScopedToTheCurrentAccount() throws Exception {
    when(tagService.getAllByAccount(account)).thenReturn(List.of());

    mockMvc.perform(get("/api/v1/accounts/1/tags").with(bearer())).andExpect(status().isOk());

    verify(tagService).getAllByAccount(account);
    verify(tagService).useCounts(account);
  }

  @Test
  void creatingReturnsCreatedWithLocationAndId() throws Exception {
    when(tagService.add("food", account)).thenReturn(4L);

    mockMvc
        .perform(
            post("/api/v1/accounts/1/tags")
                .contentType("application/json")
                .content("{\"name\":\"food\"}")
                .with(bearer()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/accounts/1/tags/4"))
        .andExpect(content().string("4"));
  }

  @Test
  void deletingReturnsNoContent() throws Exception {
    mockMvc
        .perform(delete("/api/v1/accounts/1/tags/3").with(bearer()))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));

    verify(tagService).deleteByIdAndAccount(3L, account);
  }

  @Test
  void aTagCanBeReadByItsId() throws Exception {
    Tag tag = new Tag("food");
    tag.setId(3L);
    when(tagService.getByIdAndAccount(3L, account)).thenReturn(tag);

    mockMvc
        .perform(get("/api/v1/accounts/1/tags/3").with(bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("food"));
  }

  @Test
  void anotherAccountsTagIsNotFound() throws Exception {
    when(tagService.getByIdAndAccount(4L, account))
        .thenThrow(new NotFoundException("Tag with id 4 not found!"));

    mockMvc
        .perform(get("/api/v1/accounts/1/tags/4").with(bearer()))
        .andExpect(status().isNotFound());
  }
}
