package com.aver.camel.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** A rebate, serialized as a plain JSON string, e.g. {@code "10% off"}. */
public class Rebate {
	private final String description;

	@JsonCreator
	public Rebate(String description) {
		this.description = description;
	}

	@JsonValue
	public String getDescription() {
		return description;
	}

	@Override
	public String toString() {
		return description;
	}
}
