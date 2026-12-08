FROM quay.io/keycloak/keycloak:26.8.2
LABEL org.opencontainers.image.source="https://github.com/t0fig/fintracker"
ENV KC_DB=postgres \
    KC_HEALTH_ENABLED=true \
    KC_HTTP_RELATIVE_PATH=/auth \
    KC_CACHE=local
COPY themes/fintracker /opt/keycloak/themes/fintracker
RUN /opt/keycloak/bin/kc.sh build
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
