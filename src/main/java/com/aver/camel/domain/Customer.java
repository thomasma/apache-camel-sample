package com.aver.camel.domain;

import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;

/** A customer message, e.g. {@code <customer id="1" name="Ann" type="P"/>}. */
@XmlRootElement(name = "customer")
@XmlAccessorType(XmlAccessType.FIELD)
public class Customer {
	/** Customer type marking a preferred customer. */
	public static final String TYPE_PREFERRED = "P";

	@XmlAttribute
	private String id;
	@XmlAttribute
	private String name;
	@XmlAttribute
	private String streetAddress;
	@XmlAttribute
	private String city;
	@XmlAttribute
	private String state;
	@XmlAttribute
	private String type;

	@XmlElementWrapper(name = "rebates")
	@XmlElement(name = "rebate")
	private List<Rebate> rebates = new ArrayList<>();

	public String getId() { return id; }
	public void setId(String id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getStreetAddress() { return streetAddress; }
	public void setStreetAddress(String streetAddress) { this.streetAddress = streetAddress; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getState() { return state; }
	public void setState(String state) { this.state = state; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public List<Rebate> getRebates() { return rebates; }

	public void addRebate(Rebate rebate) {
		if (rebate != null) {
			rebates.add(rebate);
		}
	}

	public boolean isPreferred() {
		return TYPE_PREFERRED.equals(type);
	}

	@Override
	public String toString() {
		return "Customer[id=" + id + ", name=" + name + ", type=" + type + ", rebates=" + rebates + "]";
	}
}
