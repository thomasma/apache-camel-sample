package com.aver.camel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;

class AppPropertiesTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
			.withUserConfiguration(Enable.class)
			.withPropertyValues(
					"app.customer-queue=customer",
					"app.dead-letter-endpoint=jms:queue:customer.dlq",
					"app.output-dir=target/props-test",
					"app.max-redeliveries=3",
					"app.redelivery-delay-ms=1000",
					"app.concurrent-consumers=1");

	@EnableConfigurationProperties(AppProperties.class)
	static class Enable {
	}

	@Test
	void bindsValidSettings() {
		runner.run(context -> {
			assertThat(context).hasNotFailed();
			AppProperties props = context.getBean(AppProperties.class);
			assertThat(props.customerQueue()).isEqualTo("customer");
			assertThat(props.deadLetterEndpoint()).isEqualTo("jms:queue:customer.dlq");
			assertThat(props.maxRedeliveries()).isEqualTo(3);
			assertThat(props.concurrentConsumers()).isEqualTo(1);
		});
	}

	@Test
	void rejectsZeroConsumers() {
		runner.withPropertyValues("app.concurrent-consumers=0")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void rejectsNegativeRedeliveries() {
		runner.withPropertyValues("app.max-redeliveries=-1")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void rejectsBlankQueue() {
		runner.withPropertyValues("app.customer-queue=")
				.run(context -> assertThat(context).hasFailed());
	}
}
