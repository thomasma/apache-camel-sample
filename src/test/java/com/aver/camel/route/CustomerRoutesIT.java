package com.aver.camel.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.ServiceStatus;
import com.aver.camel.domain.Customer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.activemq.ActiveMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** End-to-end test of {@link CustomerRoutes} against a real ActiveMQ broker. */
@Testcontainers
@SpringBootTest
class CustomerRoutesIT {

	@Container
	static final ActiveMQContainer BROKER = new ActiveMQContainer("apache/activemq-classic:6.1.2");

	// Created eagerly: the Spring context may load before JUnit injects @TempDir fields.
	private static final ObjectMapper MAPPER = new ObjectMapper();

	static final Path OUTPUT_DIR = createTempDir();

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		registry.add("app.broker.url", BROKER::getBrokerUrl);
		registry.add("app.broker.username", BROKER::getUser);
		registry.add("app.broker.password", BROKER::getPassword);
		registry.add("app.output-dir", () -> OUTPUT_DIR.toString());
	}

	@Autowired
	CamelContext camelContext;

	@Autowired
	ProducerTemplate producer;

	@BeforeEach
	void waitForRoute() {
		await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
			assertThat(camelContext.getRouteController().getRouteStatus(CustomerRoutes.ROUTE_ID))
				.isEqualTo(ServiceStatus.Started));
	}

	@Test
	void preferredCustomerIsWrittenToPreferredFolder() throws Exception {
		String json = toJson("1", "Ann", "P");
		publishUntilFileAppears(json, OUTPUT_DIR.resolve("preferred"));
		assertThat(contentsIn(OUTPUT_DIR.resolve("regular"))).doesNotContain(json);
	}

	@Test
	void regularCustomerIsWrittenToRegularFolder() throws Exception {
		String json = toJson("2", "Bob", "R");
		publishUntilFileAppears(json, OUTPUT_DIR.resolve("regular"));
		assertThat(contentsIn(OUTPUT_DIR.resolve("preferred"))).doesNotContain(json);
	}

	/**
	 * Topic subscriptions are non-durable, so a message sent before the consumer has
	 * subscribed is lost. Re-send until a file shows up in the expected folder.
	 */
	private String toJson(String id, String name, String type) throws Exception {
		Customer customer = new Customer();
		customer.setId(id);
		customer.setName(name);
		customer.setType(type);
		return MAPPER.writeValueAsString(customer);
	}

	private void publishUntilFileAppears(String json, Path folder) {
		await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(500)).untilAsserted(() -> {
			if (!contentsIn(folder).contains(json)) {
				producer.sendBody("activemq:topic:customer", json);
			}
			assertThat(contentsIn(folder)).contains(json);
		});
	}

	private static List<String> contentsIn(Path folder) throws IOException {
		List<String> contents = new ArrayList<>();
		for (Path file : filesIn(folder)) {
			contents.add(Files.readString(file));
		}
		return contents;
	}

	private static List<Path> filesIn(Path folder) throws IOException {
		if (!Files.isDirectory(folder)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(folder)) {
			return files.filter(Files::isRegularFile).toList();
		}
	}

	private static Path createTempDir() {
		try {
			return Files.createTempDirectory("camel-it-");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
