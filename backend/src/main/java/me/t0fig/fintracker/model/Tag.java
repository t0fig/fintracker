package me.t0fig.fintracker.model;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import me.t0fig.fintracker.model.dto.TagDTO;

@Data
@NoArgsConstructor
public class Tag {

  private Long id;

  @Size(max = 255, message = "Tag name must be at most 255 characters!")
  private String name;

  public Tag(@NonNull String name) {
    this.name = name;
  }

  public TagDTO toDTO() {
    return new TagDTO(id, name, null);
  }

  public TagDTO toDTO(long transactionCount) {
    return new TagDTO(id, name, transactionCount);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Tag)) {
      return false;
    }
    return id != null && id.equals(((Tag) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
