package com.aver.camel.route;

import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

import com.aver.camel.AppProperties;
import com.aver.camel.domain.Customer;

/**
 * Consumes customer JSON from a JMS queue and writes the <em>original</em> message to
 * {@code <id>.json} in the {@code preferred} or {@code regular} folder. The JSON is parsed
 * into a {@link Customer} only to validate it and decide where it goes.
 *
 * <p>Reliability:
 * <ul>
 * <li>The JMS consumer is transacted, so a message that was received but not fully handled
 * (crash, or the dead-letter send failing) is redelivered instead of lost.</li>
 * <li>Invalid customers and transient failures are handled by
 * {@link CustomerRouteConfiguration}.</li>
 * <li>Files are written under a temporary dot-name and renamed, so readers never see a
 * partly written file.</li>
 * </ul>
 * All endpoints are configurable so tests can redirect them.
 */
@Component
public class CustomerRoutes extends RouteBuilder {
	public static final String ROUTE_ID = "customer-router";

	private static final String ORIGINAL = "originalMessage";

	private final AppProperties props;

	public CustomerRoutes(AppProperties props) {
		this.props = props;
	}

	@Override
	public void configure() {
		from("jms:queue:" + props.customerQueue()
				+ "?transacted=true&concurrentConsumers=" + props.concurrentConsumers())
			.routeId(ROUTE_ID)
			.routeConfigurationId(CustomerRouteConfiguration.ID)
			.convertBodyTo(String.class)
			.setProperty(ORIGINAL, body())
			.unmarshal().json(Customer.class)
			.to("bean-validator:customer")
			.setHeader("CamelFileName", simple("${body.id}.json"))
			.setHeader("preferred", simple("${body.preferred}"))
			.setBody(exchangeProperty(ORIGINAL))
			.choice()
				.when(simple("${header.preferred} == true"))
					.to("file:" + props.outputDir() + "/preferred?tempPrefix=.")
				.otherwise()
					.to("file:" + props.outputDir() + "/regular?tempPrefix=.")
			.end();
	}
}
