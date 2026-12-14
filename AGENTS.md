# AGENTS.md

Spring Boot 4.2.0 + Camel 4.24.0 + Java 25. A route reads customer JSON from an ActiveMQ topic and writes files to `preferred/` or `regular/` folders. See `README.md` for details.

## Commands

- `mvn test` runs unit tests (`*Test.java`, Surefire). No Docker needed.
- `mvn verify` runs unit tests, then integration tests (`*IT.java`, Failsafe). **Docker must be running**, because the ITs use a Testcontainers ActiveMQ container.
- `mvn spring-boot:run` runs the app. It needs a broker (`docker run -p 61616:61616 -p 8161:8161 apache/activemq-classic`).

## Layout

- `src/main/java/com/aver/camel/Application.java` is the entry point.
- `.../route/CustomerRoutes.java` is the only route (`@Component` `RouteBuilder`).
- `.../domain/` holds the Jackson model classes `Customer` and `Rebate`.
- `src/main/resources/application.properties` holds config.
- Tests mirror the main packages under `src/test/java/com/aver/camel/`. The integration test is `route/CustomerRoutesIT.java`.

## Conventions

- Configuration comes from `application.properties` (`app.*`; the broker comes from `app.broker.*` via `BrokerConfig`, because `camel.component.activemq.broker-url` alone leaves the connection factory on `vm://localhost`), with `APP_*` env var overrides. Reference values in routes with `{{property}}` placeholders.
- Never hard-code paths, broker URLs or topic names. Tests override `app.output-dir` (use a temp dir) and the broker URL (the container's).
- Messages are JSON. Use Jackson annotations (`com.fasterxml.jackson.annotation`); the domain classes have no XML/JAXB annotations.
- Keep Camel and Spring Boot versions managed through the POM (`camel-spring-boot-bom`, the Boot parent). Do not pin individual Camel artifact versions, except `camel-test-spring-junit5`, which is already pinned.
- Name new unit tests `*Test` and integration tests `*IT`. The suffix decides which plugin runs them.

## Gotchas

- Docker is required for `*IT`. Without it `mvn verify` fails. `mvn test` still works.
- Routing uses the JSONPath `$[?(@.type == 'P')]` on the top-level `type` field. The 2013 XPath `[type='P']` never matched, so everything fell through to `regular`. Keep the match on the exact top-level field.
- JMS topics are not durable by default. A message published before the route is subscribed is lost, so tests must wait for the route to start before sending.
- `data/` and a stray `Users/` directory are Camel file output and are git-ignored. Do not commit them.
- Do not reintroduce the removed legacy files (`camel-server.xml`, `RunSample`, XStream/JAXB annotations).
