package com.aver.camel.route;

import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

/**
 * Consumes customer XML from a JMS topic and writes it to the {@code preferred}
 * or {@code regular} folder depending on the customer's {@code type} attribute.
 * All endpoints are configurable so tests can point the route elsewhere.
 */
@Component
public class CustomerRoutes extends RouteBuilder {
	public static final String ROUTE_ID = "customer-router";

	@Override
	public void configure() {
		from("activemq:topic:{{app.customer-topic}}").routeId(ROUTE_ID)
			.choice()
				.when(xpath("/customer[@type='P']"))
					.to("file:{{app.output-dir}}/preferred")
				.otherwise()
					.to("file:{{app.output-dir}}/regular")
			.end();
	}
}
