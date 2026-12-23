package com.university.cca.interpreter.model;

import java.util.List;

/**
 * A process abstraction: <code>proc name(parameters) body</code>.
 *
 * @param name            the name of the abstraction
 * @param parameters      the names of the parameters
 * @param environment     the environment in which the abstraction is defined
 * @param bodyEnvironment the environment of the body, which contains the parameters
 * @param body            the process that a call executes
 */
public record Abstraction(String name, List<String> parameters, Environment environment,
						  Environment bodyEnvironment, Body body) implements Term {

	@Override
	public Environment getEnvironment() {
		return environment;
	}
}
