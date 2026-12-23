package com.university.cca.interpreter.model;

/**
 * Gives a value and an identifier to a name.
 *
 * <p>Two names are the same only if both their values and their identifiers are equal.
 * Environments share bindings, so a new value is visible in each environment that
 * contains the binding.</p>
 */
public class Binding {

	/** The identifier of a name that is not declared with <code>new</code>, a parameter or a variable. */
	public static final int FREE_NAME_ID = -1;

	private final String name;
	private String value;
	private int id;

	public Binding(String name, String value, int id) {
		this.name = name;
		this.value = value;
		this.id = id;
	}

	/**
	 * Creates the binding of a name that does not have another value yet.
	 */
	public static Binding declare(String name, IdSequence ids) {
		return new Binding(name, name, ids.next());
	}

	/**
	 * Returns an independent binding with the same name, value and identifier.
	 */
	public Binding copy() {
		return new Binding(name, value, id);
	}

	public String getName() {
		return name;
	}

	public String getValue() {
		return value;
	}

	public int getId() {
		return id;
	}

	void assign(String newValue, int newId) {
		this.value = newValue;
		this.id = newId;
	}
}
