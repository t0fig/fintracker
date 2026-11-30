package me.t0fig.fintracker.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.CategoryDTO;

@Entity
@Table(name = "categories")
@Data
@NoArgsConstructor
@ToString(exclude = {"account"})
public class Category {

  public static final int MAX_ICON_LENGTH = 16;
  public static final String UNCATEGORISED = "Uncategorized";
  private static final String IMPORTED_GROUP = "Imported";
  private static final String IMPORTED_ICON = "📥";

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "account_id")
  private Account account;

  @NotBlank(message = "Category name is not provided!")
  @Size(max = 255, message = "Category name must be at most 255 characters!")
  private String name;

  @NotBlank(message = "Category group is not provided!")
  @Size(max = 255, message = "Category group must be at most 255 characters!")
  private String groupName;

  @Enumerated(EnumType.STRING)
  private CategoryKind kind;

  @Enumerated(EnumType.STRING)
  private CategoryColor color;

  @NotBlank(message = "Category icon is not provided!")
  @Size(max = MAX_ICON_LENGTH, message = "Category icon must be at most 16 characters!")
  private String icon;

  private Integer position;

  public Category(
      @NonNull String name,
      @NonNull String groupName,
      @NonNull CategoryKind kind,
      @NonNull CategoryColor color,
      @NonNull String icon,
      Integer position) {
    this.name = name;
    this.groupName = groupName;
    this.kind = kind;
    this.color = color;
    this.icon = icon;
    this.position = position;
  }

  public static Category reference(Long id) {
    Category category = new Category();
    category.setId(id);
    return category;
  }

  public static Category named(String name) {
    Category category = new Category();
    category.setName(name);
    return category;
  }

  public static Category imported(String name, TransactionType type) {
    return new Category(
        name, IMPORTED_GROUP, CategoryKind.of(type), CategoryColor.SLATE, IMPORTED_ICON, null);
  }

  public static List<Category> defaults() {
    CategoryKind in = CategoryKind.INCOME;
    CategoryKind out = CategoryKind.EXPENSE;
    return List.of(
        new Category("Salary", "Income", in, CategoryColor.EMERALD, "💼", 0),
        new Category("Side income", "Income", in, CategoryColor.TEAL, "🧾", 1),
        new Category("Other income", "Income", in, CategoryColor.LIME, "💰", 2),
        new Category("Rent", "Housing", out, CategoryColor.INDIGO, "🏠", 3),
        new Category("Utilities", "Housing", out, CategoryColor.VIOLET, "💡", 4),
        new Category("Groceries", "Food", out, CategoryColor.AMBER, "🛒", 5),
        new Category("Eating out", "Food", out, CategoryColor.ORANGE, "🍽️", 6),
        new Category("Public transport", "Transport", out, CategoryColor.SKY, "🚆", 7),
        new Category("Car", "Transport", out, CategoryColor.CYAN, "⛽", 8),
        new Category("Subscriptions", "Leisure", out, CategoryColor.PINK, "🎧", 9),
        new Category("Entertainment", "Leisure", out, CategoryColor.FUCHSIA, "🎬", 10),
        new Category("Shopping", "Leisure", out, CategoryColor.ROSE, "🛍️", 11),
        new Category("Health", "Other", out, CategoryColor.RED, "💊", 12),
        new Category("Fees", "Other", out, CategoryColor.SLATE, "🏦", 13),
        new Category("Transfers", "Other", CategoryKind.TRANSFER, CategoryColor.BLUE, "🔁", 14));
  }

  public void applyFrom(Category changes) {
    name = changes.name;
    groupName = changes.groupName;
    kind = changes.kind;
    color = changes.color;
    icon = changes.icon;
    if (changes.position != null) {
      position = changes.position;
    }
  }

  public CategoryDTO toDTO() {
    return new CategoryDTO(id, name, groupName, kind, color, icon, position);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Category)) {
      return false;
    }
    return id != null && id.equals(((Category) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
