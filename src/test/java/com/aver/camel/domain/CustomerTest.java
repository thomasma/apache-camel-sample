package com.aver.camel.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Marshaller;

class CustomerTest {

	private final JAXBContext ctx = jaxb();

	private static JAXBContext jaxb() {
		try {
			return JAXBContext.newInstance(Customer.class);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private String marshal(Customer c) throws Exception {
		Marshaller m = ctx.createMarshaller();
		StringWriter w = new StringWriter();
		m.marshal(c, w);
		return w.toString();
	}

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

		Customer back = (Customer) ctx.createUnmarshaller().unmarshal(new StringReader(marshal(c)));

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
	void marshalsScalarsAsAttributesAndRebatesInWrapper() throws Exception {
		Customer c = new Customer();
		c.setId("7");
		c.setName("Bob");
		c.setType("R");
		c.addRebate(new Rebate("coupon"));

		String xml = marshal(c);

		assertTrue(xml.contains("<customer "), xml);
		assertTrue(xml.contains("id=\"7\""), xml);
		assertTrue(xml.contains("name=\"Bob\""), xml);
		assertTrue(xml.contains("type=\"R\""), xml);
		assertTrue(xml.contains("<rebates><rebate>coupon</rebate></rebates>"), xml);
	}

	@Test
	void unmarshalsHandWrittenXml() throws Exception {
		String xml = "<customer id=\"5\" name=\"Cy\" type=\"P\">"
				+ "<rebates><rebate>a</rebate><rebate>b</rebate></rebates></customer>";
		Customer c = (Customer) ctx.createUnmarshaller().unmarshal(new StringReader(xml));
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
