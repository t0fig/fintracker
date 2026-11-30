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
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TagUsage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TagService {

  private final TagRepository tagRepository;

  public TagService(TagRepository tagRepository) {
    this.tagRepository = tagRepository;
  }

  @Transactional(readOnly = true)
  public List<Tag> getAllByAccount(Account account) {
    return tagRepository.findAllByAccount(account);
  }

  @Transactional(readOnly = true)
  public Tag getByIdAndAccount(Long id, Account account) {
    return tagRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(() -> new NotFoundException(String.format("Tag with id %d not found!", id)));
  }

  public Long add(String name, Account account) {
    if (tagRepository.existsByNameAndAccount(name, account)) {
      throw new InvalidInputException(String.format("Tag with name %s already exists!", name));
    }
    Tag tag = new Tag(name);
    account.addTag(tag);
    return tagRepository.save(tag).getId();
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
    Tag tag = getByIdAndAccount(id, account);
    for (Transaction transaction : List.copyOf(tag.getTransactions())) {
      transaction.getTags().remove(tag);
    }
    account.removeTag(tag);
  }

  @Transactional(readOnly = true)
  public Map<Long, Long> transactionCounts(Account account) {
    return tagRepository.countTransactions(account).stream()
        .collect(Collectors.toMap(TagUsage::getId, TagUsage::getCount));
  }

  public void rename(Long id, String name, boolean merge, Account account) {
    Tag tag = getByIdAndAccount(id, account);
    String newName = name.strip();
    if (tag.getName().equals(newName)) {
      return;
    }
    Optional<Tag> other = tagRepository.findByNameAndAccount(newName, account);
    if (other.isEmpty()) {
      tag.setName(newName);
      return;
    }
    if (!merge) {
      throw new InvalidInputException(String.format("Tag with name %s already exists!", newName));
    }
    Tag target = other.get();
    for (Transaction transaction : List.copyOf(tag.getTransactions())) {
      transaction.getTags().remove(tag);
      transaction.getTags().add(target);
    }
    account.removeTag(tag);
  }
}
