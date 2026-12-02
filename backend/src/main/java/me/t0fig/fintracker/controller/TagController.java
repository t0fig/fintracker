package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TagUses;
import me.t0fig.fintracker.model.dto.TagDTO;
import me.t0fig.fintracker.service.TagService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/accounts/{accountId}/tags")
public class TagController {

  private final TagService tagService;

  public TagController(TagService tagService) {
    this.tagService = tagService;
  }

  @GetMapping
  public ResponseEntity<List<TagDTO>> getAll(Account account) {
    Map<Long, TagUses> counts = tagService.useCounts(account);
    return ResponseEntity.ok(
        tagService.getAllByAccount(account).stream()
            .map(tag -> tag.toDTO(counts.getOrDefault(tag.getId(), TagUses.NONE)))
            .toList());
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> rename(
      Account account,
      @PathVariable Long id,
      @RequestParam(defaultValue = "false") boolean merge,
      @Valid @RequestBody TagDTO tagDTO) {
    tagService.rename(id, tagDTO.name(), merge, account);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{id}")
  public ResponseEntity<TagDTO> get(Account account, @PathVariable Long id) {
    return ResponseEntity.ok(tagService.getByIdAndAccount(id, account).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(Account account, @Valid @RequestBody TagDTO tagDTO) {
    Long id = tagService.add(tagDTO.name(), account);
    return ResponseEntity.created(URI.create("/api/v1/accounts/" + account.getId() + "/tags/" + id))
        .body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Account account, @PathVariable Long id) {
    tagService.deleteByIdAndAccount(id, account);
    return ResponseEntity.noContent().build();
  }
}
