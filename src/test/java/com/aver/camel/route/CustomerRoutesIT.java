package com.aver.camel.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.apache.camel.CamelContext;
import org.apache.camel.ConsumerTemplate;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.ServiceStatus;
import org.apache.camel.test.infra.artemis.services.ArtemisContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.messaginghub.pooled.jms.JmsPoolConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.aver.camel.domain.Customers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.jms.ConnectionFactory;

/**
 * End-to-end test of {@link CustomerRoutes} against a real ActiveMQ Artemis broker.
 * The broker is the container from {@code camel-test-infra-artemis}, run by Testcontainers.
 */
@Testcontainers
@SpringBootTest
class CustomerRoutesIT {

	@Container
	static final ArtemisContainer BROKER = new ArtemisContainer();

	private static final ObjectMapper MAPPER = new ObjectMapper();

	// Created eagerly: the Spring context may load before JUnit injects @TempDir fields.
	static final Path OUTPUT_DIR = createTempDir();

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		registry.add("spring.artemis.broker-url", BROKER::defaultEndpoint);
		registry.add("spring.artemis.user", BROKER::username);
		registry.add("spring.artemis.password", BROKER::password);
		registry.add("app.output-dir", () -> OUTPUT_DIR.toString());
		registry.add("app.redelivery-delay-ms", () -> "10");
	}

	@Autowired
	CamelContext camelContext;

	@Autowired
	ProducerTemplate producer;

	@Autowired
	ConsumerTemplate consumer;

	@Autowired
	ConnectionFactory connectionFactory;

	@BeforeEach
	void waitForRoute() {
		await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
			assertThat(camelContext.getRouteController().getRouteStatus(CustomerRoutes.ROUTE_ID))
				.isEqualTo(ServiceStatus.Started));
	}

	@Test
	void usesPooledConnectionFactory() {
		assertThat(connectionFactory).isInstanceOf(JmsPoolConnectionFactory.class);
	}

	@Test
	void preferredCustomerIsWrittenToPreferredFolder() throws Exception {
		String json = toJson("1", "Ann", "P");
		producer.sendBody("jms:queue:customer", json);

		assertFileContent(OUTPUT_DIR.resolve("preferred/1.json"), json);
		assertThat(OUTPUT_DIR.resolve("regular/1.json")).doesNotExist();
	}

	@Test
	void regularCustomerIsWrittenToRegularFolder() throws Exception {
		String json = toJson("2", "Bob", "R");
		producer.sendBody("jms:queue:customer", json);

		assertFileContent(OUTPUT_DIR.resolve("regular/2.json"), json);
		assertThat(OUTPUT_DIR.resolve("preferred/2.json")).doesNotExist();
	}

	@Test
	void fileIsTheOriginalPayloadAndNoTempFileRemains() throws Exception {
		ObjectNode node = MAPPER.createObjectNode().put("id", "20").put("type", "P").put("surprise", "keep me");
		String json = MAPPER.writeValueAsString(node);
		producer.sendBody("jms:queue:customer", json);

		assertFileContent(OUTPUT_DIR.resolve("preferred/20.json"), json);
		try (var files = Files.list(OUTPUT_DIR.resolve("preferred"))) {
			assertThat(files.map(f -> f.getFileName().toString()))
				.noneMatch(name -> name.startsWith("."));
		}
	}

	@Test
	void failedWriteIsRetriedThenDeadLettered() throws Exception {
		// A non-empty directory where the file should go makes every write attempt fail.
		Path blocker = OUTPUT_DIR.resolve("preferred/30.json");
		Files.createDirectories(blocker);
		Files.writeString(blocker.resolve("keep"), "x");
		String json = toJson("30", "Blocked", "P");
		producer.sendBody("jms:queue:customer", json);

		String dead = consumer.receiveBody("jms:queue:customer.dlq", 30_000, String.class);

		assertThat(dead).isEqualTo(json);
		assertThat(blocker).isDirectory();
	}

	@Test
	void messageSentWhileRouteIsStoppedIsNotLost() throws Exception {
		camelContext.getRouteController().stopRoute(CustomerRoutes.ROUTE_ID);
		String json = toJson("3", "Cy", "P");
		producer.sendBody("jms:queue:customer", json);
		assertThat(OUTPUT_DIR.resolve("preferred/3.json")).doesNotExist();

		camelContext.getRouteController().startRoute(CustomerRoutes.ROUTE_ID);

		assertFileContent(OUTPUT_DIR.resolve("preferred/3.json"), json);
	}

	@Test
	void malformedMessageIsDeadLettered() {
		String bad = "{not json";
		producer.sendBody("jms:queue:customer", bad);

		String dead = consumer.receiveBody("jms:queue:customer.dlq", 20_000, String.class);

		assertThat(dead).isEqualTo(bad);
	}

	@Test
	void customerWithoutIdIsDeadLettered() throws Exception {
		String json = toJson(null, "NoId", "P");
		producer.sendBody("jms:queue:customer", json);

		String dead = consumer.receiveBody("jms:queue:customer.dlq", 20_000, String.class);

		assertThat(dead).isEqualTo(json);
	}

	private static void assertFileContent(Path file, String expected) {
		await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
			assertThat(file).exists();
			assertThat(Files.readString(file)).isEqualTo(expected);
		});
	}

	private static String toJson(String id, String name, String type) throws Exception {
		return MAPPER.writeValueAsString(Customers.of(id, name, type));
	}

	private static Path createTempDir() {
		try {
			return Files.createTempDirectory("camel-it-");
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
