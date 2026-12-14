# apache-camel-sample

A small Apache Camel route on Spring Boot. It listens on an ActiveMQ topic for customer JSON messages and writes each one to a file folder. Customers whose top-level `type` field is `"P"` go to `preferred/`. All others go to `regular/`.

```
ActiveMQ topic "customer" --> content-based router --> <output-dir>/preferred/<file>
                                                   \-> <output-dir>/regular/<file>
```

Stack: Java 25, Spring Boot 4.2.0, Camel 4.24.0 (camel-spring-boot, camel-activemq, camel-jackson, camel-jsonpath).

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

The first run downloads dependencies and the ActiveMQ Docker image, so it takes a few minutes. When it works you see `Tests run: 10` (unit) and `Tests run: 2` (integration), each with `Failures: 0, Errors: 0`, followed by `BUILD SUCCESS`.

### 3. Run the app

Use two terminals. In the first, start a broker:

```sh
docker run --rm --name camel-sample-broker -p 61616:61616 -p 8161:8161 apache/activemq-classic
```

In the second, start the app:

```sh
mvn spring-boot:run
```

It is ready when the log shows `Started customer-router (activemq://topic:customer)`. Messages go to `./data/cameloutput/{preferred,regular}` by default.

### 4. Send a message

Keep the app running, because topic messages are not kept for subscribers that are not connected. Publish from the command line, using the broker's default `admin` / `admin` login:

```sh
curl -u admin:admin -X POST -H "Content-Type: application/json" \
  -d '{"id":"1","name":"Ann Lee","type":"P"}' \
  "http://localhost:8161/api/message/customer?type=topic"
```

Then look in the output folders. A `P` message appears under `data/cameloutput/preferred/` and any other under `data/cameloutput/regular/`. Files are named after the JMS message id, with no extension.

```sh
find data/cameloutput -type f
```

You can also send from the ActiveMQ console at http://localhost:8161/admin (see [Sample message](#sample-message)).

### 5. Stop

Press Ctrl+C in the app terminal. Stop the broker with `docker stop camel-sample-broker` (or Ctrl+C in its terminal).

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

To publish one from the console instead of `curl`:

1. Keep the app running.
2. Open the ActiveMQ console at http://localhost:8161/admin (default login `admin` / `admin`).
3. Go to Topics, choose `customer` (or create it), then use "Send To" and paste the JSON as the message body.

A message whose top-level `type` is `"P"` is written to `data/cameloutput/preferred/`. Any other message is written to `data/cameloutput/regular/`.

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
src/main/java/com/aver/camel/domain/                    Customer, Rebate (Jackson model)
src/main/resources/application.properties              configuration
src/test/java/com/aver/camel/                           unit tests and route/CustomerRoutesIT.java
```

## What changed from the 2013 version

The original used Camel 2.11, Spring 3.2, Java 7, Spring XML config (`camel-server.xml`), a hand-written `main` class, and hard-coded paths (`/Users/mathew/temp/cameloutput`). It is now:

- Spring Boot 4.2.0 and Camel 4.24.0 on Java 25, with the Spring XML replaced by annotations and `application.properties`.
- Configurable broker URL, credentials, topic and output directory, with no hard-coded paths.
- Messages moved from XML (JAXB) to JSON (Jackson); routing uses JSONPath instead of XPath.
- The XStream annotations and the Spring `@Component` on the domain classes were removed.
- The `jms:` endpoint prefix became `activemq:`.
- Added unit tests and Testcontainers-based integration tests.

### Routing bug fix

The old route used the XPath `/customer[type='P']`. That looks for a child element named `type`, but `type` was an XML attribute, so it never matched and every message went to `regular`. With the move to JSON the route uses the JSONPath `$[?(@.type == 'P')]`, which matches the top-level `type` field. A `type` nested inside another object does not match.
