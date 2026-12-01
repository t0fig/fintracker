package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.dto.CategoryDTO;
import me.t0fig.fintracker.model.dto.CategoryOrderDTO;
import me.t0fig.fintracker.service.CategoryService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

  private final CategoryService categoryService;
  private final UserService userService;

  public CategoryController(CategoryService categoryService, UserService userService) {
    this.categoryService = categoryService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<CategoryDTO>> getAll(Authentication auth) {
    return ResponseEntity.ok(
        categoryService.getAllByAccount(userService.getCurrentAccountOfUser(auth)).stream()
            .map(Category::toDTO)
            .toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<CategoryDTO> get(Authentication auth, @PathVariable Long id) {
    return ResponseEntity.ok(
        categoryService.getByIdAndAccount(id, userService.getCurrentAccountOfUser(auth)).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(
      Authentication auth, @Valid @RequestBody CategoryDTO categoryDTO) {
    Long id =
        categoryService.add(userService.getCurrentAccountOfUser(auth), categoryDTO.toCategory());
    return ResponseEntity.created(URI.create("/api/v1/categories/" + id)).body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/order")
  public ResponseEntity<Void> reorder(
      Authentication auth, @Valid @RequestBody CategoryOrderDTO order) {
    categoryService.reorder(userService.getCurrentAccountOfUser(auth), order.ids());
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Authentication auth, @PathVariable Long id, @Valid @RequestBody CategoryDTO categoryDTO) {
    categoryService.updateByIdAndAccount(
        id, userService.getCurrentAccountOfUser(auth), categoryDTO.toCategory());
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    categoryService.deleteByIdAndAccount(id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.noContent().build();
  }
}
