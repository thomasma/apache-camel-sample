package com.aver.camel.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** A rebate, serialized as a plain JSON string, e.g. {@code "10% off"}. */
public record Rebate(@JsonValue String description) {

	@JsonCreator(mode = JsonCreator.Mode.DELEGATING)
	public Rebate {
	}

	@Override
	public String toString() {
		return description;
	}
}
