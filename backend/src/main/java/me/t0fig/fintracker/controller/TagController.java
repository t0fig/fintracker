package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.util.List;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.dto.TagDTO;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
    return ResponseEntity.ok(
        tagService.getAllByAccount(userService.getCurrentAccountOfUser(auth)).stream()
            .map(Tag::toDTO)
            .toList());
  }

  @PostMapping
  public ResponseEntity<Long> add(Authentication auth, @Valid @RequestBody TagDTO tagDTO) {
    return ResponseEntity.ok(
        tagService.add(tagDTO.name(), userService.getCurrentAccountOfUser(auth)));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> get(Authentication auth, @PathVariable Long id) {
    tagService.deleteByIdAndAccount(id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.ok().build();
  }
}
