package com.aver.camel.route;

import org.apache.camel.CamelContext;
import org.apache.camel.EndpointInject;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.builder.AdviceWith;
import org.apache.camel.component.mock.MockEndpoint;
import org.apache.camel.test.spring.junit5.CamelSpringBootTest;
import org.apache.camel.test.spring.junit5.UseAdviceWith;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import com.aver.camel.Application;
import com.aver.camel.domain.Customer;
import com.aver.camel.domain.Customers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Route logic test: no broker, no Docker, no file IO. */
@CamelSpringBootTest
@SpringBootTest(classes = Application.class)
@UseAdviceWith
@TestPropertySource(properties = {
		"app.output-dir=target/unit-test-output",
		"app.customer-queue=unit-test-queue",
		"app.dead-letter-endpoint=mock:dlq",
		"app.redelivery-delay-ms=1"
})
class CustomerRoutesTest {

	private final ObjectMapper mapper = new ObjectMapper();

	@Autowired
	CamelContext context;

	@Autowired
	ProducerTemplate template;

	@EndpointInject("mock:preferred")
	MockEndpoint preferred;

	@EndpointInject("mock:regular")
	MockEndpoint regular;

	@EndpointInject("mock:dlq")
	MockEndpoint deadLetter;

	@BeforeEach
	void setUp() throws Exception {
		if (!context.isStarted()) {
			AdviceWith.adviceWith(context, CustomerRoutes.ROUTE_ID, a -> {
				a.replaceFromWith("direct:start");
				a.interceptSendToEndpoint("file:.*preferred.*").skipSendToOriginalEndpoint().to("mock:preferred");
				a.interceptSendToEndpoint("file:.*regular.*").skipSendToOriginalEndpoint().to("mock:regular");
			});
			context.start();
		}
		preferred.reset();
		regular.reset();
		deadLetter.reset();
	}

	private static Customer customer(String id, String type) {
		return Customers.of(id, "Customer " + id, type);
	}

	private String toJson(Object value) throws Exception {
		return mapper.writeValueAsString(value);
	}

	private void send(String json, int expectedPreferred, int expectedRegular, int expectedDeadLetter)
			throws Exception {
		preferred.expectedMessageCount(expectedPreferred);
		regular.expectedMessageCount(expectedRegular);
		deadLetter.expectedMessageCount(expectedDeadLetter);
		template.sendBody("direct:start", json);
		preferred.assertIsSatisfied();
		regular.assertIsSatisfied();
		deadLetter.assertIsSatisfied();
	}

	@Test
	void typePGoesToPreferredNamedAfterId() throws Exception {
		String json = toJson(customer("1", "P"));
		preferred.expectedBodiesReceived(json);
		preferred.expectedHeaderReceived("CamelFileName", "1.json");
		send(json, 1, 0, 0);
	}

	@Test
	void typeRGoesToRegularNamedAfterId() throws Exception {
		String json = toJson(customer("2", "R"));
		regular.expectedBodiesReceived(json);
		regular.expectedHeaderReceived("CamelFileName", "2.json");
		send(json, 0, 1, 0);
	}

	@Test
	void missingTypeGoesToRegular() throws Exception {
		send(toJson(customer("3", null)), 0, 1, 0);
	}

	@Test
	void nestedTypeIsIgnoredAndGoesToRegular() throws Exception {
		ObjectNode node = mapper.createObjectNode().put("id", "4");
		node.putObject("details").put("type", "P");
		send(toJson(node), 0, 1, 0);
	}

	@Test
	void lowercaseTypeGoesToRegular() throws Exception {
		send(toJson(customer("5", "p")), 0, 1, 0);
	}

	@Test
	void malformedJsonIsDeadLettered() throws Exception {
		String bad = "{not json";
		deadLetter.expectedBodiesReceived(bad);
		send(bad, 0, 0, 1);
	}

	@Test
	void customerWithoutIdIsDeadLettered() throws Exception {
		String json = toJson(customer(null, "P"));
		deadLetter.expectedBodiesReceived(json);
		send(json, 0, 0, 1);
	}

	@Test
	void originalPayloadIsWrittenUnchanged() throws Exception {
		ObjectNode node = mapper.createObjectNode().put("id", "10").put("type", "P").put("surprise", "keep me");
		node.putArray("tags").add("a");
		String json = toJson(node);
		preferred.expectedBodiesReceived(json);
		send(json, 1, 0, 0);
	}

	@ParameterizedTest
	@ValueSource(strings = { "a/b", "../x", "..", " ", "", "a b", "x.json", "<script>",
			"0123456789012345678901234567890123456789012345678901234567890123456789" })
	void unsafeIdIsDeadLettered(String id) throws Exception {
		String json = toJson(mapper.createObjectNode().put("id", id).put("type", "P"));
		deadLetter.expectedBodiesReceived(json);
		send(json, 0, 0, 1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "1", "abc", "A_b-9", "0123456789012345678901234567890123456789012345678901234567890123" })
	void safeIdIsAccepted(String id) throws Exception {
		regular.expectedHeaderReceived("CamelFileName", id + ".json");
		send(toJson(customer(id, "R")), 0, 1, 0);
	}
}
