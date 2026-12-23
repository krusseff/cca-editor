package com.university.cca.interpreter.model;

/**
 * An element of a sequential process: a capability, an ambient or a process abstraction.
 */
public sealed interface Term permits Ambient, Abstraction, Capability {

	/**
	 * Returns the environment that gives the values of the names used by this term.
	 */
	Environment getEnvironment();
}
