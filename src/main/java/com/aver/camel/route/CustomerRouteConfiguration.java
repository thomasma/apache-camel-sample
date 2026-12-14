package com.aver.camel.route;

import org.apache.camel.ValidationException;
import org.apache.camel.builder.RouteConfigurationBuilder;
import org.springframework.stereotype.Component;

import com.aver.camel.AppProperties;
import com.fasterxml.jackson.core.JsonProcessingException;

/**
 * Error handling shared by the customer routes, kept apart from the routing itself.
 * Routes opt in with {@code routeConfigurationId(CustomerRouteConfiguration.ID)}.
 *
 * <ul>
 * <li>Transient failures (for example a file I/O error) are retried, then the original
 * message is dead-lettered.</li>
 * <li>Bad data never succeeds on retry, so it is dead-lettered immediately.</li>
 * </ul>
 */
@Component
public class CustomerRouteConfiguration extends RouteConfigurationBuilder {
	public static final String ID = "customer-errors";

	private final AppProperties props;

	public CustomerRouteConfiguration(AppProperties props) {
		this.props = props;
	}

	@Override
	public void configuration() {
		var config = routeConfiguration(ID);

		config.errorHandler(deadLetterChannel(props.deadLetterEndpoint())
				.maximumRedeliveries(props.maxRedeliveries())
				.redeliveryDelay(props.redeliveryDelayMs())
				.useOriginalMessage());

		// ValidationException covers the bean-validator failure as well as validate().
		config.onException(JsonProcessingException.class, ValidationException.class)
				.maximumRedeliveries(0)
				.useOriginalMessage()
				.handled(true)
				.to(props.deadLetterEndpoint());
	}
}
