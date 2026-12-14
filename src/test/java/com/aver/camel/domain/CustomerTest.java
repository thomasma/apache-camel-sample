package com.aver.camel.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class CustomerTest {

	private final ObjectMapper mapper = new ObjectMapper();

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void roundTripPreservesAllFields() throws Exception {
		Customer c = new Customer("1", "Ann", "1 Main St", "Springfield", "IL", "P",
				List.of(new Rebate("10% off"), new Rebate("free shipping")));

		Customer back = mapper.readValue(mapper.writeValueAsString(c), Customer.class);

		assertEquals(c, back);
		assertEquals("1 Main St", back.streetAddress());
		assertEquals("Springfield", back.city());
		assertEquals("IL", back.state());
		assertEquals("10% off", back.rebates().get(0).description());
		assertEquals("free shipping", back.rebates().get(1).description());
	}

	@Test
	void serializesScalarsAsFieldsAndRebatesAsStringArray() throws Exception {
		Customer c = Customers.withRebates("7", "Bob", "R", new Rebate("coupon"));

		JsonNode json = mapper.readTree(mapper.writeValueAsString(c));

		assertEquals("7", json.get("id").asText());
		assertEquals("Bob", json.get("name").asText());
		assertEquals("R", json.get("type").asText());
		assertEquals("coupon", json.get("rebates").get(0).asText());
		assertFalse(json.has("preferred"), "derived property must not be serialized");
		assertFalse(json.has("city"), "null fields must be omitted");
	}

	@Test
	void deserializesHandWrittenJson() throws Exception {
		ObjectNode node = mapper.createObjectNode().put("id", "5").put("name", "Cy").put("type", "P");
		node.putArray("rebates").add("a").add("b");

		Customer c = mapper.readValue(mapper.writeValueAsString(node), Customer.class);

		assertEquals("5", c.id());
		assertEquals(List.of(new Rebate("a"), new Rebate("b")), c.rebates());
		assertTrue(c.isPreferred());
	}

	@Test
	void ignoresUnknownFields() throws Exception {
		ObjectNode node = mapper.createObjectNode().put("id", "6").put("surprise", "x");

		Customer c = mapper.readValue(mapper.writeValueAsString(node), Customer.class);

		assertEquals("6", c.id());
	}

	@Test
	void missingRebatesBecomeEmptyList() throws Exception {
		Customer c = mapper.readValue("{\"id\":\"8\"}", Customer.class);

		assertTrue(c.rebates().isEmpty());
	}

	@Test
	void isPreferredOnlyForTypeP() {
		assertFalse(Customers.of("1", "A", null).isPreferred());
		assertFalse(Customers.of("1", "A", "R").isPreferred());
		assertFalse(Customers.of("1", "A", "p").isPreferred());
		assertTrue(Customers.of("1", "A", "P").isPreferred());
	}

	@Test
	void constructorDropsNullRebatesAndNullList() {
		Customer withNulls = new Customer("1", "A", null, null, null, "P",
				Arrays.asList(null, new Rebate("x"), null));
		assertEquals(List.of(new Rebate("x")), withNulls.rebates());

		assertTrue(new Customer("1", "A", null, null, null, "P", null).rebates().isEmpty());
	}

	@Test
	void rebatesAreImmutable() {
		List<Rebate> source = new ArrayList<>(List.of(new Rebate("x")));
		Customer c = new Customer("1", "A", null, null, null, "P", source);

		source.add(new Rebate("y"));

		assertEquals(1, c.rebates().size(), "later changes to the source list must not leak in");
		assertThrows(UnsupportedOperationException.class, () -> c.rebates().add(new Rebate("z")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1", "abc", "A_b-9" })
	void validIdPassesValidation(String id) {
		assertTrue(validator.validate(Customers.of(id, "A", "P")).isEmpty());
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "a/b", "../x", "a b", "x.json" })
	void unsafeIdFailsValidation(String id) {
		var violations = validator.validate(Customers.of(id, "A", "P"));

		assertFalse(violations.isEmpty());
		assertTrue(violations.stream().allMatch(v -> v.getPropertyPath().toString().equals("id")));
	}

	@Test
	void missingIdFailsValidation() {
		assertFalse(validator.validate(Customers.of(null, "A", "P")).isEmpty());
	}
}
