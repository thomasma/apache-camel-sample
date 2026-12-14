package com.aver.camel.domain;

import java.util.List;

/** Test helper for building {@link Customer} records without repeating null arguments. */
public final class Customers {

	private Customers() {
	}

	public static Customer of(String id, String name, String type) {
		return new Customer(id, name, null, null, null, type, null);
	}

	public static Customer withRebates(String id, String name, String type, Rebate... rebates) {
		return new Customer(id, name, null, null, null, type, List.of(rebates));
	}
}
