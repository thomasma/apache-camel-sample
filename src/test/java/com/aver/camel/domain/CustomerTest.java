package com.aver.camel.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

class CustomerTest {

	private final ObjectMapper mapper = new ObjectMapper();

	@Test
	void roundTripPreservesAllFields() throws Exception {
		Customer c = new Customer();
		c.setId("1");
		c.setName("Ann");
		c.setStreetAddress("1 Main St");
		c.setCity("Springfield");
		c.setState("IL");
		c.setType("P");
		c.addRebate(new Rebate("10% off"));
		c.addRebate(new Rebate("free shipping"));

		Customer back = mapper.readValue(mapper.writeValueAsString(c), Customer.class);

		assertEquals("1", back.getId());
		assertEquals("Ann", back.getName());
		assertEquals("1 Main St", back.getStreetAddress());
		assertEquals("Springfield", back.getCity());
		assertEquals("IL", back.getState());
		assertEquals("P", back.getType());
		assertEquals(2, back.getRebates().size());
		assertEquals("10% off", back.getRebates().get(0).getDescription());
		assertEquals("free shipping", back.getRebates().get(1).getDescription());
	}

	@Test
	void serializesScalarsAsFieldsAndRebatesAsStringArray() throws Exception {
		Customer c = new Customer();
		c.setId("7");
		c.setName("Bob");
		c.setType("R");
		c.addRebate(new Rebate("coupon"));

		JsonNode json = mapper.readTree(mapper.writeValueAsString(c));

		assertEquals("7", json.get("id").asText());
		assertEquals("Bob", json.get("name").asText());
		assertEquals("R", json.get("type").asText());
		assertEquals("coupon", json.get("rebates").get(0).asText());
		assertFalse(json.has("preferred"), "derived property must not be serialized");
	}

	@Test
	void deserializesHandWrittenJson() throws Exception {
		ObjectNode node = mapper.createObjectNode().put("id", "5").put("name", "Cy").put("type", "P");
		node.putArray("rebates").add("a").add("b");
		String json = mapper.writeValueAsString(node);
		Customer c = mapper.readValue(json, Customer.class);
		assertEquals("5", c.getId());
		assertEquals(2, c.getRebates().size());
		assertTrue(c.isPreferred());
	}

	@Test
	void isPreferredOnlyForTypeP() {
		Customer c = new Customer();
		assertFalse(c.isPreferred());
		c.setType("R");
		assertFalse(c.isPreferred());
		c.setType("p");
		assertFalse(c.isPreferred());
		c.setType("P");
		assertTrue(c.isPreferred());
	}

	@Test
	void addRebateIgnoresNull() {
		Customer c = new Customer();
		c.addRebate(null);
		assertTrue(c.getRebates().isEmpty());
		c.addRebate(new Rebate("x"));
		c.addRebate(null);
		assertEquals(1, c.getRebates().size());
	}
}
