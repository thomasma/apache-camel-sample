package com.aver.camel;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Application settings, bound from {@code app.*} and validated at startup.
 *
 * @param customerQueue      JMS queue the route consumes customers from
 * @param deadLetterEndpoint Camel endpoint for messages that cannot be processed
 * @param outputDir          folder that receives the {@code preferred} and {@code regular} subfolders
 * @param maxRedeliveries    retries for transient failures before dead-lettering
 * @param redeliveryDelayMs  pause between those retries
 * @param concurrentConsumers parallel JMS consumers (use 1 if message order matters)
 */
@Validated
@ConfigurationProperties("app")
public record AppProperties(
		@NotBlank String customerQueue,
		@NotBlank String deadLetterEndpoint,
		@NotBlank String outputDir,
		@Min(0) int maxRedeliveries,
		@Min(0) long redeliveryDelayMs,
		@Min(1) int concurrentConsumers) {
}
