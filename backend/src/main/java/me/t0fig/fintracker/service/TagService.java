package me.t0fig.fintracker.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.TagUses;
import me.t0fig.fintracker.repository.TagQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TagService {

  private final TagQueries tagQueries;

  public TagService(TagQueries tagQueries) {
    this.tagQueries = tagQueries;
  }

  @Transactional(readOnly = true)
  public List<Tag> getAllByAccount(Account account) {
    return tagQueries.all(account);
  }

  @Transactional(readOnly = true)
  public Tag getByIdAndAccount(Long id, Account account) {
    return tagQueries
        .byId(id, account)
        .orElseThrow(() -> new NotFoundException(String.format("Tag with id %d not found!", id)));
  }

  public Long add(String name, Account account) {
    if (tagQueries.byName(name, account).isPresent()) {
      throw new InvalidInputException(String.format("Tag with name %s already exists!", name));
    }
    return tagQueries.insert(name, account);
  }

  public Map<String, Long> resolve(Long accountId, Collection<Tag> requested) {
    Set<String> names =
        requested.stream()
            .map(Tag::getName)
            .filter(name -> name != null && !name.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));
    return names.isEmpty() ? Map.of() : tagQueries.resolve(accountId, names);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    tagQueries.delete(getByIdAndAccount(id, account).getId());
  }

  @Transactional(readOnly = true)
  public Map<Long, TagUses> useCounts(Account account) {
    return tagQueries.useCounts(account);
  }

  public void rename(Long id, String name, boolean merge, Account account) {
    Tag tag = getByIdAndAccount(id, account);
    String newName = name.strip();
    if (tag.getName().equals(newName)) {
      return;
    }
    Optional<Tag> other = tagQueries.byName(newName, account);
    if (other.isEmpty()) {
      tagQueries.rename(tag.getId(), newName);
      return;
    }
    if (!merge) {
      throw new InvalidInputException(String.format("Tag with name %s already exists!", newName));
    }
    tagQueries.moveTransactions(tag.getId(), other.get().getId());
    tagQueries.delete(tag.getId());
  }
}
