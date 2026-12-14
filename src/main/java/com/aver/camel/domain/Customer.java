package com.aver.camel.domain;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/** A customer message, e.g. {@code {"id":"1","name":"Ann","type":"P"}}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Customer {
	/** Customer type marking a preferred customer. */
	public static final String TYPE_PREFERRED = "P";

	private String id;
	private String name;
	private String streetAddress;
	private String city;
	private String state;
	private String type;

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

	@JsonIgnore
	public boolean isPreferred() {
		return TYPE_PREFERRED.equals(type);
	}

	@Override
	public String toString() {
		return "Customer[id=" + id + ", name=" + name + ", type=" + type + ", rebates=" + rebates + "]";
	}
}
