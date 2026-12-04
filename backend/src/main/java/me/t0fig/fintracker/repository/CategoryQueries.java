package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.CATEGORIES_SEQ;
import static me.t0fig.fintracker.jooq.Tables.CATEGORIES;
import static me.t0fig.fintracker.jooq.Tables.REPETITIONS;
import static me.t0fig.fintracker.jooq.Tables.TRANSACTIONS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.val;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import me.t0fig.fintracker.jooq.tables.records.CategoriesRecord;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class CategoryQueries {

  private final DSLContext db;

  public CategoryQueries(DSLContext db) {
    this.db = db;
  }

  public List<Category> all(Account account) {
    return db.selectFrom(CATEGORIES)
        .where(CATEGORIES.ACCOUNT_ID.eq(account.getId()))
        .orderBy(CATEGORIES.POSITION, CATEGORIES.ID)
        .fetch(CategoryQueries::toCategory);
  }

  public Optional<Category> byId(Long id, Account account) {
    return db.selectFrom(CATEGORIES)
        .where(CATEGORIES.ID.eq(id))
        .and(CATEGORIES.ACCOUNT_ID.eq(account.getId()))
        .fetchOptional(CategoryQueries::toCategory);
  }

  public boolean nameTaken(String name, Account account) {
    return db.fetchExists(
        CATEGORIES, CATEGORIES.NAME.eq(name).and(CATEGORIES.ACCOUNT_ID.eq(account.getId())));
  }

  public boolean inUse(Long id) {
    return db.fetchExists(TRANSACTIONS, TRANSACTIONS.CATEGORY_ID.eq(id))
        || db.fetchExists(REPETITIONS, REPETITIONS.CATEGORY_ID.eq(id));
  }

  public Long insert(Account account, Category category) {
    Integer position =
        category.getPosition() != null
            ? category.getPosition()
            : db.select(coalesce(max(CATEGORIES.POSITION).plus(1), val(0)))
                .from(CATEGORIES)
                .where(CATEGORIES.ACCOUNT_ID.eq(account.getId()))
                .fetchSingle()
                .value1();
    return db.insertInto(CATEGORIES)
        .set(CATEGORIES.ID, CATEGORIES_SEQ.nextval())
        .set(CATEGORIES.ACCOUNT_ID, account.getId())
        .set(CATEGORIES.NAME, category.getName())
        .set(CATEGORIES.GROUP_NAME, category.getGroupName())
        .set(CATEGORIES.KIND, category.getKind())
        .set(CATEGORIES.COLOR, category.getColor())
        .set(CATEGORIES.ICON, category.getIcon())
        .set(CATEGORIES.POSITION, position)
        .set(CATEGORIES.MONTHLY_LIMIT, category.getMonthlyLimit())
        .returning(CATEGORIES.ID)
        .fetchSingle(CATEGORIES.ID);
  }

  public void update(Category category) {
    db.update(CATEGORIES)
        .set(CATEGORIES.NAME, category.getName())
        .set(CATEGORIES.GROUP_NAME, category.getGroupName())
        .set(CATEGORIES.KIND, category.getKind())
        .set(CATEGORIES.COLOR, category.getColor())
        .set(CATEGORIES.ICON, category.getIcon())
        .set(CATEGORIES.POSITION, category.getPosition())
        .set(CATEGORIES.MONTHLY_LIMIT, category.getMonthlyLimit())
        .where(CATEGORIES.ID.eq(category.getId()))
        .execute();
  }

  public void reorder(List<Long> ids) {
    db.batch(
            IntStream.range(0, ids.size())
                .mapToObj(position ->
                    db.update(CATEGORIES)
                        .set(CATEGORIES.POSITION, position)
                        .where(CATEGORIES.ID.eq(ids.get(position))))
                .toList())
        .execute();
  }

  public void delete(Long id) {
    db.deleteFrom(CATEGORIES).where(CATEGORIES.ID.eq(id)).execute();
  }

  private static Category toCategory(CategoriesRecord record) {
    Category category =
        new Category(
            record.getName(),
            record.getGroupName(),
            record.getKind(),
            record.getColor(),
            record.getIcon(),
            record.getPosition());
    category.setId(record.getId());
    category.setMonthlyLimit(record.getMonthlyLimit());
    return category;
  }
}
