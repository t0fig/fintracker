package me.t0fig.fintracker.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import me.t0fig.fintracker.controller.DemoLeaseController;
import me.t0fig.fintracker.controller.DemoSessionController;
import me.t0fig.fintracker.exception.DemoEndedException;
import me.t0fig.fintracker.exception.ForbiddenException;
import me.t0fig.fintracker.service.DemoService;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

public class DemoAccessInterceptor implements HandlerInterceptor {

  private final DemoService demoService;

  public DemoAccessInterceptor(DemoService demoService) {
    this.demoService = demoService;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (!(auth instanceof JwtAuthenticationToken jwt)) {
      return true;
    }
    Class<?> controller = handler instanceof HandlerMethod method ? method.getBeanType() : null;
    boolean broker = hasRole(auth, DemoService.BROKER_ROLE);
    if (broker != (controller == DemoLeaseController.class)) {
      throw new ForbiddenException();
    }
    if (broker) {
      return true;
    }
    boolean demo = hasRole(auth, DemoService.DEMO_ROLE);
    boolean session = controller == DemoSessionController.class;
    if (session && !demo) {
      throw new ForbiddenException();
    }
    boolean binding = session && HttpMethod.PUT.matches(request.getMethod());
    if (demo && !demoService.admits(jwt.getToken(), binding)) {
      throw new DemoEndedException();
    }
    return true;
  }

  private static boolean hasRole(Authentication auth, String role) {
    return auth.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .anyMatch(role::equals);
  }
}
