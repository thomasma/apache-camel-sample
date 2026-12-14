# AGENTS.md

Spring Boot 4.2.0 + Camel 4.24.0 + Java 25. A route reads customer JSON from an ActiveMQ Artemis queue, parses it into `Customer` only to validate and route, and writes the original message as `<id>.json` to `preferred/` or `regular/`. Bad messages go to a dead-letter queue. See `README.md` for details.

## Commands

- `mvn test` runs unit tests (`*Test.java`, Surefire). No Docker needed.
- `mvn verify` runs unit tests, then integration tests (`*IT.java`, Failsafe). **Docker must be running**, because the ITs start an Artemis container via `camel-test-infra-artemis` and Testcontainers.
- `mvn spring-boot:run` runs the app. It needs a broker: `docker run --rm --name camel-sample-broker -p 61616:61616 -p 8161:8161 apache/activemq-artemis:latest`, then set `APP_BROKER_USER=artemis APP_BROKER_PASSWORD=artemis`.

## Layout

- `src/main/java/com/aver/camel/Application.java` is the entry point.
- `.../route/CustomerRoutes.java` is the only route (`@Component` `RouteBuilder`), with its error handling.
- `.../domain/` holds the immutable record types `Customer` and `Rebate` (Jackson-annotated). Tests build them with `src/test/.../domain/Customers`.
- `src/main/resources/application.properties` holds config.
- Tests mirror the main packages under `src/test/java/com/aver/camel/`. The integration test is `route/CustomerRoutesIT.java`.

## Conventions

- Configuration comes from `application.properties`, with `APP_*` env var overrides. Reference values in routes with `{{property}}` placeholders. Where a Camel builder needs a typed value (redelivery count, delay, dead-letter endpoint) inject it with `@Value`.
- The broker is configured with `spring.artemis.*`. Spring Boot builds a pooled connection factory (`pooled-jms`) and Camel's `jms` component picks it up. Do not add a hand-written `ConnectionFactory` bean.
- Never hard-code paths, broker URLs or queue names. Tests override `app.output-dir` (use a temp dir) and the broker URL (the container's).
- Domain types are records. `Customer` normalizes `rebates` in its compact constructor (null becomes empty, null entries dropped, list made unmodifiable). To "change" one, build a new instance.
- Messages are JSON. Use Jackson annotations (`com.fasterxml.jackson.annotation`); the domain classes have no XML/JAXB annotations.
- Keep Camel and Spring Boot versions managed through the POM (`camel-spring-boot-bom`, the Boot parent). Do not pin individual Camel artifact versions, except `camel-test-spring-junit5` and `camel-test-infra-artemis`, which are not in the Spring Boot BOM and are pinned to `${camel.version}`.
- Name new unit tests `*Test` and integration tests `*IT`. The suffix decides which plugin runs them.

## Gotchas

- Docker is required for `*IT`. Without it `mvn verify` fails. `mvn test` still works.
- `camel-test-infra-activemq` stops at Camel 3.22 and cannot be used here. That is why the project uses Artemis.
- `spring-boot-starter-webmvc` is needed for more than health checks. Without a web server the app exits right after startup, because nothing keeps the JVM alive. The tests do not catch this, so run the app for real after dependency changes.
- Unit tests redirect the dead-letter endpoint with `app.dead-letter-endpoint=mock:dlq`. `AdviceWith` does not intercept endpoints used by `onException` or the error handler.
- Bad data (`JsonProcessingException`, `ValidationException`) is dead-lettered with no retries. Other failures are retried `app.max-redeliveries` times first.
- Output files are named `<id>.json`. The id must match `CustomerRoutes.ID_PATTERN` (it is a file name), and a second message with the same `id` overwrites the first. The file holds the original message, not the re-serialized `Customer`, so do not put a `marshal()` back before the file endpoint.
- The JMS consumer uses `transacted=true` and the file endpoints use `tempPrefix=.`. Keep both: the first avoids losing a message that was received but not handled, the second avoids partial files.
- Actuator runs on its own port (`management.server.port`, default 8081) and shows no details unless authorized. The main web port (8080) exists only to keep the JVM alive.
- `data/` and a stray `Users/` directory are Camel file output and are git-ignored. Do not commit them.
- Do not reintroduce the removed legacy files (`camel-server.xml`, `RunSample`, `BrokerConfig`, XStream/JAXB annotations).
