# apache-camel-sample

A small Apache Camel route on Spring Boot. It listens on an ActiveMQ topic for customer XML messages and writes each one to a file folder. Preferred customers (`type="P"`) go to `preferred/`. All others go to `regular/`.

```
ActiveMQ topic "customer" --> content-based router --> <output-dir>/preferred/<file>
                                                   \-> <output-dir>/regular/<file>
```

Stack: Java 25, Spring Boot 4.2.0, Camel 4.24.0 (camel-spring-boot, camel-activemq, camel-jaxb).

## Prerequisites

- Java 25
- Maven 3.9+
- Docker, for a local ActiveMQ broker and for the integration tests

## Run

Start a broker:

```sh
docker run --rm -p 61616:61616 -p 8161:8161 apache/activemq-classic
```

Start the app:

```sh
mvn spring-boot:run
```

Messages go to `./data/cameloutput/{preferred,regular}` by default.

## Configuration

Set in `src/main/resources/application.properties`. Each can be overridden with an environment variable or a standard Spring property.

| Property | Env var | Default |
|---|---|---|
| `app.broker.url` | `APP_BROKER_URL` | `tcp://localhost:61616` |
| `app.broker.username` | `APP_BROKER_USER` | empty |
| `app.broker.password` | `APP_BROKER_PASSWORD` | empty |
| `app.output-dir` | `APP_OUTPUT_DIR` | `./data/cameloutput` |
| `app.customer-topic` | (none) | `customer` |

Example: `APP_OUTPUT_DIR=/tmp/out mvn spring-boot:run`

## Sample message

```xml
<customer id="1" name="Ann Lee" streetAddress="1 Main St" city="Boston" state="MA" type="P">
  <rebates>
    <rebate>10% off next order</rebate>
  </rebates>
</customer>
```

To publish one:

1. Keep the app running. Topic messages are not retained for subscribers that are not connected.
2. Open the ActiveMQ console at http://localhost:8161/admin (default login `admin` / `admin`).
3. Go to Topics, choose `customer` (or create it), then use "Send To" and paste the XML as the message body.

A message with `type="P"` is written to `data/cameloutput/preferred/`. Any other message is written to `data/cameloutput/regular/`.

## Tests

```sh
mvn test      # unit tests (*Test.java), no Docker needed
mvn verify    # also runs integration tests (*IT.java) via Failsafe; needs Docker
```

The integration tests (`CustomerRoutesIT`) start an ActiveMQ container with Testcontainers. They publish customer messages and assert which output folder each one lands in.

## Layout

```
pom.xml
src/main/java/com/aver/camel/Application.java          Spring Boot entry point
src/main/java/com/aver/camel/route/CustomerRoutes.java the Camel route
src/main/java/com/aver/camel/domain/                    Customer, Rebate (JAXB model)
src/main/resources/application.properties              configuration
src/test/java/com/aver/camel/                           unit tests and route/CustomerRoutesIT.java
```

## What changed from the 2013 version

The original used Camel 2.11, Spring 3.2, Java 7, Spring XML config (`camel-server.xml`), a hand-written `main` class, and hard-coded paths (`/Users/mathew/temp/cameloutput`). It is now:

- Spring Boot 4.2.0 and Camel 4.24.0 on Java 25, with the Spring XML replaced by annotations and `application.properties`.
- Configurable broker URL, credentials, topic and output directory, with no hard-coded paths.
- JAXB moved from `javax.xml.bind` to `jakarta.xml.bind`.
- The XStream annotations and the Spring `@Component` on the domain classes were removed.
- The `jms:` endpoint prefix became `activemq:`.
- Added unit tests and Testcontainers-based integration tests.

### XPath bug fix

The old route used `/customer[type='P']`. That looks for a child element named `type`, but `type` is an XML attribute. It never matched, so every message went to `regular`. The route now uses `/customer[@type='P']`, so preferred customers are routed correctly.
