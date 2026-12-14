package com.aver.camel.route;

import org.apache.camel.ValidationException;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.aver.camel.domain.Customer;
import com.fasterxml.jackson.core.JsonProcessingException;

/**
 * Consumes customer JSON from a JMS queue and writes the <em>original</em> message to
 * {@code <id>.json} in the {@code preferred} or {@code regular} folder. The JSON is parsed
 * into a {@link Customer} only to validate it and decide where it goes.
 *
 * <p>Reliability:
 * <ul>
 * <li>The JMS consumer is transacted, so a message that was received but not fully handled
 * (crash, or the dead-letter send failing) is redelivered instead of lost.</li>
 * <li>Messages that are not valid customers go straight to the dead-letter endpoint.
 * Transient failures (for example a file I/O error) are retried first, then the original
 * message is dead-lettered.</li>
 * <li>Files are written under a temporary dot-name and renamed, so readers never see a
 * partly written file.</li>
 * </ul>
 * All endpoints are configurable so tests can redirect them.
 */
@Component
public class CustomerRoutes extends RouteBuilder {
	public static final String ROUTE_ID = "customer-router";

	/** Customer ids become file names, so allow only safe characters. */
	static final String ID_PATTERN = "^[A-Za-z0-9_-]{1,64}$";

	private static final String ORIGINAL = "originalMessage";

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

		from("jms:queue:{{app.customer-queue}}?transacted=true").routeId(ROUTE_ID)
			.convertBodyTo(String.class)
			.setProperty(ORIGINAL, body())
			.unmarshal().json(Customer.class)
			.validate(simple("${body.id} regex '" + ID_PATTERN + "'"))
			.setHeader("CamelFileName", simple("${body.id}.json"))
			.setHeader("preferred", simple("${body.preferred}"))
			.setBody(exchangeProperty(ORIGINAL))
			.choice()
				.when(simple("${header.preferred} == true"))
					.to("file:{{app.output-dir}}/preferred?tempPrefix=.")
				.otherwise()
					.to("file:{{app.output-dir}}/regular?tempPrefix=.")
			.end();
	}
}
