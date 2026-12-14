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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import com.aver.camel.Application;

/** Route logic test: no broker, no Docker, no file IO. */
@CamelSpringBootTest
@SpringBootTest(classes = Application.class)
@UseAdviceWith
@TestPropertySource(properties = {
		"app.output-dir=target/unit-test-output",
		"app.customer-topic=unit-test-topic"
})
class CustomerRoutesTest {

	@Autowired
	CamelContext context;

	@Autowired
	ProducerTemplate template;

	@EndpointInject("mock:preferred")
	MockEndpoint preferred;

	@EndpointInject("mock:regular")
	MockEndpoint regular;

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
	}

	private void send(String json, int expectedPreferred, int expectedRegular) throws Exception {
		preferred.expectedMessageCount(expectedPreferred);
		regular.expectedMessageCount(expectedRegular);
		template.sendBody("direct:start", json);
		preferred.assertIsSatisfied();
		regular.assertIsSatisfied();
	}

	@Test
	void typePGoesToPreferred() throws Exception {
		String json = "{\"id\":\"1\",\"name\":\"Ann\",\"type\":\"P\"}";
		preferred.expectedBodiesReceived(json);
		send(json, 1, 0);
	}

	@Test
	void typeRGoesToRegular() throws Exception {
		String json = "{\"id\":\"2\",\"name\":\"Bob\",\"type\":\"R\"}";
		regular.expectedBodiesReceived(json);
		send(json, 0, 1);
	}

	@Test
	void missingTypeGoesToRegular() throws Exception {
		send("{\"id\":\"3\",\"name\":\"Cy\"}", 0, 1);
	}

	@Test
	void nestedTypeGoesToRegular() throws Exception {
		send("{\"id\":\"4\",\"name\":\"Di\",\"details\":{\"type\":\"P\"}}", 0, 1);
	}

	@Test
	void lowercaseTypeGoesToRegular() throws Exception {
		send("{\"id\":\"5\",\"type\":\"p\"}", 0, 1);
	}
}
