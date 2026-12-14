package com.aver.camel.route;

import org.apache.camel.ValidationException;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.model.dataformat.JsonLibrary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.aver.camel.domain.Customer;
import com.fasterxml.jackson.core.JsonProcessingException;

/**
 * Consumes customer JSON from a JMS queue, parses it into a {@link Customer} and
 * writes {@code <id>.json} to the {@code preferred} or {@code regular} folder.
 *
 * <p>Messages that are not valid customers go straight to the dead-letter queue.
 * Transient failures (for example a file I/O error) are retried before the original
 * message is dead-lettered. All endpoints are configurable so tests can redirect them.
 */
@Component
public class CustomerRoutes extends RouteBuilder {
	public static final String ROUTE_ID = "customer-router";

	@Value("${app.dead-letter-endpoint}")
	private String deadLetter;

	@Value("${app.max-redeliveries}")
	private int maxRedeliveries;

	@Value("${app.redelivery-delay-ms}")
	private long redeliveryDelayMs;

	@Override
	public void configure() {
		// Transient failures: retry, then dead-letter the original message.
		errorHandler(deadLetterChannel(deadLetter)
				.maximumRedeliveries(maxRedeliveries)
				.redeliveryDelay(redeliveryDelayMs)
				.useOriginalMessage());

		// Bad data never succeeds on retry, so dead-letter it immediately.
		onException(JsonProcessingException.class, ValidationException.class)
				.maximumRedeliveries(0)
				.useOriginalMessage()
				.handled(true)
				.to(deadLetter);

		from("jms:queue:{{app.customer-queue}}").routeId(ROUTE_ID)
			.unmarshal().json(JsonLibrary.Jackson, Customer.class)
			.validate(simple("${body.id} != null && ${body.id} != ''"))
			.setHeader("CamelFileName", simple("${body.id}.json"))
			.choice()
				.when(simple("${body.preferred}"))
					.marshal().json(JsonLibrary.Jackson)
					.to("file:{{app.output-dir}}/preferred")
				.otherwise()
					.marshal().json(JsonLibrary.Jackson)
					.to("file:{{app.output-dir}}/regular")
			.end();
	}
}
