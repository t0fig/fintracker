package me.t0fig.fintracker.model;

import lombok.Getter;

@Getter
public enum Category {
  INCOME(0),
  EXPENSE(1);

  private final int categoryId;

  Category(int categoryId) {
    this.categoryId = categoryId;
  }

  public static Category fromId(int id) {
    for (Category category : values()) {
      if (category.categoryId == id) {
        return category;
      }
    }
    throw new IllegalArgumentException(
        String.format("Invalid categoryId id with value %d was provided!", id));
  }
}
