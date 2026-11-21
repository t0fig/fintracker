package me.t0fig.fintracker.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

final class JwtFixture {

  static final String KEYCLOAK_ID = "11111111-2222-4333-8444-555555555555";
  static final String USERNAME = "jane";

  private JwtFixture() {}

  static RequestPostProcessor bearer() {
    return bearer(KEYCLOAK_ID, USERNAME);
  }

  static RequestPostProcessor bearer(String subject, String preferredUsername) {
    return jwt()
        .jwt(
            builder ->
                builder.claim("sub", subject).claim("preferred_username", preferredUsername));
  }
}
