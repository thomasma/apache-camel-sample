# apache-camel-sample

A small Apache Camel route on Spring Boot. It reads customer JSON messages from an ActiveMQ Artemis queue and writes each one, unchanged, to `<id>.json` in a file folder. The JSON is parsed into a `Customer` only to validate it and to choose the folder. Customers whose `type` is `"P"` go to `preferred/`. All others go to `regular/`. Messages that are not valid customers go to a dead-letter queue.

```
queue "customer" --> parse JSON --> validate id --> content-based router --> <output-dir>/preferred/<id>.json (original message)
                        |                |                              \-> <output-dir>/regular/<id>.json
                        +----------------+--> queue "customer.dlq"  (bad JSON, missing id, or repeated failures)
```

Stack: Java 25, Spring Boot 4.2.0, Camel 4.24.0 (camel-spring-boot, camel-jms, camel-jackson, camel-jsonpath), ActiveMQ Artemis with a pooled connection factory (`pooled-jms`), Spring Boot Actuator.

## Getting started

### 1. Install the tools

- Java 25 (a JDK, not just a JRE). For example with SDKMAN: `sdk install java 25-tem`, or with Homebrew: `brew install openjdk@25`.
- Maven 3.9+. For example `brew install maven` or `sdk install maven`.
- Docker, installed **and running**. The local broker and the integration tests both use it.

Check them:

```sh
java -version     # should report 25
mvn -v            # should report Maven 3.9+ and Java 25
docker info       # should print server details, not an error
```

If `mvn -v` reports a different Java, point `JAVA_HOME` at your Java 25 install.

### 2. Clone and verify the setup

```sh
git clone <repository-url>
cd apache-camel-sample
mvn verify
```

The first run downloads dependencies and the Artemis test image (`quay.io/artemiscloud/activemq-artemis-broker`), so it takes a few minutes. When it works you see `Tests run: 29` (unit) and `Tests run: 8` (integration), each with `Failures: 0, Errors: 0`, followed by `BUILD SUCCESS`.

### 3. Run the app

Use two terminals. In the first, start an Artemis broker (the image's default login is `artemis` / `artemis`):

```sh
docker run --rm --name camel-sample-broker -p 61616:61616 -p 8161:8161 apache/activemq-artemis:latest
```

In the second, start the app with those credentials:

```sh
APP_BROKER_USER=artemis APP_BROKER_PASSWORD=artemis mvn spring-boot:run
```

It is ready when the log shows `Started customer-router (jms://queue:customer)`, or when `curl -s localhost:8081/actuator/health` reports `"status":"UP"`. Messages go to `./data/cameloutput/{preferred,regular}` by default.

### 4. Send a message

Publish with the broker's own CLI:

```sh
docker exec camel-sample-broker /var/lib/artemis-instance/bin/artemis producer \
  --user artemis --password artemis --destination queue://customer --message-count 1 \
  --message '{"id":"1","name":"Ann Lee","type":"P"}'
```

Then look in the output folders. A `P` message appears as `data/cameloutput/preferred/1.json` and any other as `data/cameloutput/regular/<id>.json`.

```sh
find data/cameloutput -type f
```

Because `customer` is a queue, a message sent while the app is down is delivered when it starts again. To see a rejected message, send `{not json` the same way and check the `customer.dlq` queue in the broker console at http://localhost:8161/console (login `artemis` / `artemis`).

### 5. Stop

Press Ctrl+C in the app terminal. Stop the broker with `docker stop camel-sample-broker` (or Ctrl+C in its terminal).

## Configuration

Set in `src/main/resources/application.properties`. Each can be overridden with an environment variable or a standard Spring property.

| Property | Env var | Default |
|---|---|---|
| `spring.artemis.broker-url` | `APP_BROKER_URL` | `tcp://localhost:61616` |
| `spring.artemis.user` | `APP_BROKER_USER` | empty |
| `spring.artemis.password` | `APP_BROKER_PASSWORD` | empty |
| `spring.artemis.pool.max-connections` | `APP_BROKER_POOL_SIZE` | `5` |
| `app.output-dir` | `APP_OUTPUT_DIR` | `./data/cameloutput` |
| `management.server.port` | `APP_MANAGEMENT_PORT` | `8081` |
| `app.customer-queue` | (none) | `customer` |
| `app.dead-letter-endpoint` | (none) | `jms:queue:customer.dlq` |
| `app.max-redeliveries` | (none) | `3` |
| `app.redelivery-delay-ms` | (none) | `1000` |

Example: `APP_OUTPUT_DIR=/tmp/out mvn spring-boot:run`

## Sample message

```json
{
  "id": "1",
  "name": "Ann Lee",
  "streetAddress": "1 Main St",
  "city": "Boston",
  "state": "MA",
  "type": "P",
  "rebates": ["10% off next order"]
}
```

The `id` names the output file, so it must match `^[A-Za-z0-9_-]{1,64}$`. Anything else, such as `a/b`, `../x`, an empty or very long id, or a missing id, is dead-lettered. Other fields are optional, and unknown fields are ignored for routing but kept in the output file. A `type` nested inside another object is not the top-level `type`, so that message goes to `regular/`.

## Tests

```sh
mvn test      # unit tests (*Test.java), no Docker needed
mvn verify    # also runs integration tests (*IT.java) via Failsafe; needs Docker
```

The unit tests replace the broker and file endpoints with mocks. They cover routing, file naming, and both dead-letter cases.

The integration tests (`CustomerRoutesIT`) start a real Artemis broker with the `ArtemisContainer` from `camel-test-infra-artemis`, run by Testcontainers. They check routing and file contents, that the file is the original payload with no temp file left, that a message sent while the route is stopped is still delivered, that bad messages reach `customer.dlq`, that a failing file write is retried and then dead-lettered, and that the connection factory is pooled.

## Layout

```
pom.xml
src/main/java/com/aver/camel/Application.java          Spring Boot entry point
src/main/java/com/aver/camel/route/CustomerRoutes.java the Camel route
src/main/java/com/aver/camel/domain/                    Customer, Rebate (Jackson-annotated records)
src/main/resources/application.properties              configuration (broker, queues, output dir)
src/test/java/com/aver/camel/                           unit tests and route/CustomerRoutesIT.java
```

## What changed from the 2013 version

The original used Camel 2.11, Spring 3.2, Java 7, Spring XML config (`camel-server.xml`), a hand-written `main` class, and hard-coded paths (`/Users/mathew/temp/cameloutput`). It is now:

- Spring Boot 4.2.0 and Camel 4.24.0 on Java 25, with the Spring XML replaced by annotations and `application.properties`.
- Configurable broker, credentials, queue names and output directory, with no hard-coded paths.
- Messages moved from XML (JAXB) to JSON (Jackson), and `Customer` and `Rebate` are immutable Java records. The route unmarshals each message into `Customer`, and routes on the object with `simple("${body.preferred}")`.
- A durable queue replaced the non-durable topic, so messages are not lost while the app is down.
- Error handling: bad messages go straight to a dead-letter queue, and transient failures are retried before they are dead-lettered. The JMS consumer is transacted, so a message is not lost if the app dies mid-processing.
- The output file is the original message, not a re-serialized copy, and it is written under a temporary dot-name and then renamed, so readers never see a partial file.
- Output files are named `<id>.json` instead of the JMS message id, and the id is validated first.
- ActiveMQ Classic was replaced by ActiveMQ Artemis with a pooled connection factory, and Actuator serves health status at `http://localhost:8081/actuator/health` (a separate management port, with no details unless authorized).
- Tests: unit tests plus Testcontainers integration tests using `camel-test-infra-artemis`.

### Why Artemis

`camel-test-infra-activemq` is only published up to Camel 3.22, so it cannot be used with Camel 4. The only Camel 4 messaging broker test infra for ActiveMQ is `camel-test-infra-artemis`, so the project moved to Artemis, which is the Apache successor to ActiveMQ Classic.

### Routing bug fix

The old route used the XPath `/customer[type='P']`. That looks for a child element named `type`, but `type` was an XML attribute, so it never matched and every message went to `regular`. The route now reads `type` from the parsed `Customer`, so preferred customers are routed correctly.
