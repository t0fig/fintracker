package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.TagDTO;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tags")
public class TagController {

  private final TagService tagService;

  private final UserService userService;

  public TagController(TagService tagService, UserService userService) {
    this.tagService = tagService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<TagDTO>> getAll(Authentication auth) {
    Account account = userService.getCurrentAccountOfUser(auth);
    Map<Long, Long> counts = tagService.transactionCounts(account);
    return ResponseEntity.ok(
        tagService.getAllByAccount(account).stream()
            .map(tag -> tag.toDTO(counts.getOrDefault(tag.getId(), 0L)))
            .toList());
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> rename(
      Authentication auth,
      @PathVariable Long id,
      @RequestParam(defaultValue = "false") boolean merge,
      @Valid @RequestBody TagDTO tagDTO) {
    tagService.rename(id, tagDTO.name(), merge, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{id}")
  public ResponseEntity<TagDTO> get(Authentication auth, @PathVariable Long id) {
    return ResponseEntity.ok(
        tagService.getByIdAndAccount(id, userService.getCurrentAccountOfUser(auth)).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(Authentication auth, @Valid @RequestBody TagDTO tagDTO) {
    Long id = tagService.add(tagDTO.name(), userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.created(URI.create("/api/v1/tags/" + id)).body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    tagService.deleteByIdAndAccount(id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.noContent().build();
  }
}
