# AGENTS.md

Spring Boot 4.2.0 + Camel 4.24.0 + Java 25. A route reads customer JSON from an ActiveMQ Artemis queue, parses it into `Customer` only to validate and route, and writes the original message as `<id>.json` to `preferred/` or `regular/`. Bad messages go to a dead-letter queue. See `README.md` for details.

## Commands

- `mvn test` runs unit tests (`*Test.java`, Surefire). No Docker needed.
- `mvn verify` runs unit tests, then integration tests (`*IT.java`, Failsafe). **Docker must be running**, because the ITs start an Artemis container via `camel-test-infra-artemis` and Testcontainers.
- `mvn spring-boot:run` runs the app. With Docker running it starts an Artemis broker from `compose.yaml` and uses its connection details, so no broker settings are needed. To use your own broker set `APP_DOCKER_COMPOSE=false` plus `APP_BROKER_URL`, `APP_BROKER_USER` and `APP_BROKER_PASSWORD`.
- `mvn -DskipTests package` then `docker build -t apache-camel-sample .` builds the image. The image needs `curl` for its `HEALTHCHECK` (the base image has neither `curl` nor `wget`), and the Dockerfile matches any jar version, so keep both when editing it.

## Layout

- `src/main/java/com/aver/camel/Application.java` is the entry point.
- `.../route/CustomerRoutes.java` is the only route (`@Component` `RouteBuilder`).
- `.../route/CustomerRouteConfiguration.java` holds its error handling as a Camel route configuration (retries, dead letter). The route opts in with `routeConfigurationId`.
- `.../AppProperties.java` is the validated `app.*` settings record, constructor-injected into the route and route configuration.
- `.../domain/` holds the immutable record types `Customer` and `Rebate` (Jackson-annotated). Tests build them with `src/test/.../domain/Customers`.
- `src/main/resources/application.properties` holds config.
- Tests mirror the main packages under `src/test/java/com/aver/camel/`. The integration test is `route/CustomerRoutesIT.java`.

## Conventions

- Configuration comes from `application.properties`, with `APP_*` env var overrides. Add new `app.*` settings to `AppProperties` (with validation) and inject that record. Do not scatter `@Value` fields.
- The broker is configured with `spring.artemis.*`. Spring Boot builds a pooled connection factory (`pooled-jms`) and Camel's `jms` component picks it up. Do not add a hand-written `ConnectionFactory` bean.
- Never hard-code paths, broker URLs or queue names. Tests override `app.output-dir` (use a temp dir) and the broker URL (the container's).
- `id` rules live on the `Customer` record (`Customer.ID_PATTERN`, `@NotBlank`, `@Pattern`) and are enforced by the route through `bean-validator:customer`. Do not duplicate them in the route.
- JVM flags (`-XX:+UseCompactObjectHeaders`, `--enable-native-access=ALL-UNNAMED`) are set once in the pom properties and reused for `spring-boot:run` and the tests. The jar gets `Enable-Native-Access` from its manifest. Mockito is attached as a `-javaagent` by Surefire and Failsafe.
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
- Output files are named `<id>.json`. The id must match `Customer.ID_PATTERN` (it is a file name), and a second message with the same `id` overwrites the first. The file holds the original message, not the re-serialized `Customer`, so do not put a `marshal()` back before the file endpoint.
- The JMS consumer uses `transacted=true` and the file endpoints use `tempPrefix=.`. Keep both: the first avoids losing a message that was received but not handled, the second avoids partial files.
- Actuator runs on its own port (`management.server.port`, default 8081) and shows no details unless authorized. The main web port (8080) exists only to keep the JVM alive.
- `data/` and a stray `Users/` directory are Camel file output and are git-ignored. Do not commit them.
- `routeConfiguration(ID)` can be called only once per id. Calling it twice fails at startup with "Route configuration already exists". Keep one `var config = routeConfiguration(ID)` and add to it.
- Docker Compose support is on by default and only active outside tests. It needs Docker. It is turned off in the `prod` profile and in the Docker image, and the dependency is optional, so it is not in the packaged jar.
- Dead-lettered messages count as succeeded exchanges in Camel metrics (they are handled). Use the DLQ depth on the broker to track rejections.
- Maven enforces Java 25+ and Maven 3.9+.
- Not applied on purpose: `@MockEndpoints` instead of `AdviceWith` (`AdviceWith` is still needed to replace the consumer), `@ServiceConnection` (does not fit the test-infra container), and an AOT cache (only worth it if startup time matters).
- Route-internal values (the original message, the preferred flag) are exchange variables (`setVariable` / `variable(...)`, Camel 4.4+), not properties or headers. Only values the file endpoint needs, such as `Exchange.FILE_NAME`, are headers.
- Do not reintroduce the removed legacy files (`camel-server.xml`, `RunSample`, `BrokerConfig`, XStream/JAXB annotations).
