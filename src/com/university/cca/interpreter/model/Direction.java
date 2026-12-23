package com.university.cca.interpreter.model;

/**
 * The place where a capability looks for its partner, seen from the ambient that executes it.
 */
public enum Direction {

	/** The same ambient, for example <code>send(x)</code>. */
	LOCAL(""),

	/** The parent ambient, for example <code>@send(x)</code>. */
	PARENT("@"),

	/** A child ambient, for example <code>n#send(x)</code>. */
	CHILD("#"),

	/** A sibling ambient, for example <code>n::send(x)</code>. */
	SIBLING("::");

	private final String symbol;

	Direction(String symbol) {
		this.symbol = symbol;
	}

	/**
	 * Returns the ccaPL symbol of the direction.
	 */
	public String getSymbol() {
		return symbol;
	}

	/**
	 * Returns the direction in which the partner sees the ambient that executes the capability.
	 */
	public Direction opposite() {
		return switch (this) {
			case PARENT -> CHILD;
			case CHILD -> PARENT;
			case LOCAL, SIBLING -> this;
		};
	}
}
