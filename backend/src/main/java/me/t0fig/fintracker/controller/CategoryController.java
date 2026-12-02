package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.dto.CategoryDTO;
import me.t0fig.fintracker.model.dto.CategoryOrderDTO;
import me.t0fig.fintracker.service.CategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/accounts/{accountId}/categories")
public class CategoryController {

  private final CategoryService categoryService;

  public CategoryController(CategoryService categoryService) {
    this.categoryService = categoryService;
  }

  @GetMapping
  public ResponseEntity<List<CategoryDTO>> getAll(Account account) {
    return ResponseEntity.ok(
        categoryService.getAllByAccount(account).stream().map(Category::toDTO).toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<CategoryDTO> get(Account account, @PathVariable Long id) {
    return ResponseEntity.ok(categoryService.getByIdAndAccount(id, account).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(Account account, @Valid @RequestBody CategoryDTO categoryDTO) {
    Long id = categoryService.add(account, categoryDTO.toCategory());
    return ResponseEntity.created(
            URI.create("/api/v1/accounts/" + account.getId() + "/categories/" + id))
        .body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/order")
  public ResponseEntity<Void> reorder(Account account, @Valid @RequestBody CategoryOrderDTO order) {
    categoryService.reorder(account, order.ids());
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Account account, @PathVariable Long id, @Valid @RequestBody CategoryDTO categoryDTO) {
    categoryService.updateByIdAndAccount(id, account, categoryDTO.toCategory());
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Account account, @PathVariable Long id) {
    categoryService.deleteByIdAndAccount(id, account);
    return ResponseEntity.noContent().build();
  }
}
