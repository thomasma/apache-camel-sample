package com.aver.camel.domain;

import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A customer message, e.g. {@code {"id":"1","name":"Ann","type":"P"}}.
 * Unknown JSON fields are ignored, and a missing or null {@code rebates} becomes empty.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Customer(
		String id,
		String name,
		String streetAddress,
		String city,
		String state,
		String type,
		List<Rebate> rebates) {

	/** Customer type marking a preferred customer. */
	public static final String TYPE_PREFERRED = "P";

	/** Makes {@code rebates} non-null, unmodifiable, and free of null entries. */
	public Customer {
		rebates = rebates == null ? List.of() : rebates.stream().filter(Objects::nonNull).toList();
	}

	@JsonIgnore
	public boolean isPreferred() {
		return TYPE_PREFERRED.equals(type);
	}
}
