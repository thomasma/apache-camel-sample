package com.aver.camel;

import org.apache.activemq.ActiveMQConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the ActiveMQ connection factory explicitly. Setting only
 * {@code camel.component.activemq.broker-url} leaves the factory on the default
 * {@code vm://localhost} URL, so the broker settings are applied here instead.
 */
@Configuration
public class BrokerConfig {

	@Bean
	ActiveMQConnectionFactory activeMqConnectionFactory(
			@Value("${app.broker.url}") String url,
			@Value("${app.broker.username:}") String username,
			@Value("${app.broker.password:}") String password) {
		ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(url);
		if (!username.isBlank()) {
			factory.setUserName(username);
			factory.setPassword(password);
		}
		return factory;
	}
}
