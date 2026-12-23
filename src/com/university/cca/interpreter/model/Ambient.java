package com.university.cca.interpreter.model;

/**
 * An ambient: a named place that contains processes, abstractions and other ambients.
 */
public final class Ambient implements Term {

	private final String name;
	private final Environment environment;
	private Ambient parent;
	private Body body;

	public Ambient(String name, Environment environment, Ambient parent) {
		this.name = name;
		this.environment = environment;
		this.parent = parent;
		this.body = new Body();
	}

	public String getName() {
		return name;
	}

	/**
	 * Returns the value of the ambient's name in its environment.
	 */
	public String getCurrentName() {
		return environment.valueOf(name);
	}

	/**
	 * Tells whether the name, as seen from the given environment, is the name of this ambient.
	 */
	public boolean isNamed(Environment otherEnvironment, String otherName) {
		return environment.isSameName(name, otherEnvironment, otherName);
	}

	@Override
	public Environment getEnvironment() {
		return environment;
	}

	/**
	 * Returns the parent ambient, or <code>null</code> for the root of the program.
	 */
	public Ambient getParent() {
		return parent;
	}

	/**
	 * Moves this ambient with all its content into another ambient.
	 */
	public void moveInto(Ambient newParent) {
		parent.getBody().getChildren().remove(this);
		newParent.getBody().getChildren().add(this);
		parent = newParent;
	}

	public Body getBody() {
		return body;
	}

	public void setBody(Body body) {
		this.body = body;
	}
}
