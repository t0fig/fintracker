package me.t0fig.fintracker.config;

import java.util.Map;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.HandlerMapping;

public class AccountArgumentResolver implements HandlerMethodArgumentResolver {

  private static final Logger log = LoggerFactory.getLogger(AccountArgumentResolver.class);

  public static final String ACCOUNT_ID = "accountId";

  private final UserService userService;
  private final RepetitionService repetitionService;

  public AccountArgumentResolver(UserService userService, RepetitionService repetitionService) {
    this.userService = userService;
    this.repetitionService = repetitionService;
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType().equals(Account.class);
  }

  @Override
  public Account resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest webRequest,
      WebDataBinderFactory binderFactory) {
    @SuppressWarnings("unchecked")
    Map<String, String> variables =
        (Map<String, String>)
            webRequest.getAttribute(
                HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    String raw = variables == null ? null : variables.get(ACCOUNT_ID);
    long id;
    try {
      id = Long.parseLong(raw);
    } catch (NumberFormatException e) {
      throw new NotFoundException(String.format("Account with id %s not found!", raw));
    }
    Account account =
        userService.getAccount(SecurityContextHolder.getContext().getAuthentication(), id);
    try {
      repetitionService.catchUp(account);
    } catch (OptimisticLockingFailureException e) {
      log.warn("Catching up recurring items of account {} lost a race", id, e);
    }
    return account;
  }
}
