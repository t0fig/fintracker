package me.t0fig.fintracker.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.repository.TagQueries;
import me.t0fig.fintracker.repository.TagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TagService {

  private final TagQueries tagQueries;
  private final TagRepository tagRepository;

  public TagService(TagQueries tagQueries, TagRepository tagRepository) {
    this.tagQueries = tagQueries;
    this.tagRepository = tagRepository;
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

  public Set<Tag> resolve(Account account, Collection<Tag> requested) {
    Set<String> names =
        requested.stream()
            .map(Tag::getName)
            .filter(name -> name != null && !name.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));
    if (names.isEmpty()) {
      return new LinkedHashSet<>();
    }
    Map<String, Tag> existing =
        tagRepository.findAllByAccountAndNameIn(account, names).stream()
            .collect(Collectors.toMap(Tag::getName, Function.identity()));
    Set<Tag> tags = new LinkedHashSet<>();
    for (String name : names) {
      Tag tag = existing.get(name);
      if (tag == null) {
        tag = new Tag(name);
        account.addTag(tag);
        tag = tagRepository.save(tag);
      }
      tags.add(tag);
    }
    return tags;
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    tagQueries.delete(getByIdAndAccount(id, account).getId());
  }

  @Transactional(readOnly = true)
  public Map<Long, Long> transactionCounts(Account account) {
    return tagQueries.transactionCounts(account);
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
