package com.university.cca.interpreter.model;

import java.util.List;

/**
 * A context expression, used in guards, in searches and in definitions.
 */
public sealed interface ContextExpression {

	/**
	 * Returns the same expression with the names taken from another environment.
	 */
	default ContextExpression withEnvironment(Environment environment) {
		return this;
	}

	/** <code>true</code> */
	record True() implements ContextExpression {
	}

	/** <code>false</code> */
	record False() implements ContextExpression {
	}

	/** <code>this</code>, the position of the process that evaluates the expression. */
	record Hole() implements ContextExpression {
	}

	/** <code>E1 | E2 | ...</code> A single basic expression is also a parallel composition. */
	record Parallel(List<ContextExpression> components) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new Parallel(components.stream().map(e -> e.withEnvironment(environment)).toList());
		}
	}

	/** <code>E1 and E2</code> */
	record And(ContextExpression left, ContextExpression right) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new And(left.withEnvironment(environment), right.withEnvironment(environment));
		}
	}

	/** <code>E1 or E2</code> */
	record Or(ContextExpression left, ContextExpression right) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new Or(left.withEnvironment(environment), right.withEnvironment(environment));
		}
	}

	/** <code>not E</code> */
	record Not(ContextExpression operand) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new Not(operand.withEnvironment(environment));
		}
	}

	/** <code>next E</code>, which is true if E holds inside the only child ambient. */
	record Next(ContextExpression operand) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new Next(operand.withEnvironment(environment));
		}
	}

	/** <code>somewhere E</code>, which is true if E holds here or in a nested ambient. */
	record Somewhere(ContextExpression operand) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment environment) {
			return new Somewhere(operand.withEnvironment(environment));
		}
	}

	/** <code>n[E]</code> */
	record Located(String name, ContextExpression content, Environment environment) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment newEnvironment) {
			return new Located(name, content.withEnvironment(newEnvironment), newEnvironment);
		}
	}

	/** <code>n = m</code> */
	record NameMatch(String left, String right, Environment environment) implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment newEnvironment) {
			return new NameMatch(left, right, newEnvironment);
		}
	}

	/** <code>d(x, y)</code>, a call to a {@link Definition}. */
	record DefinitionCall(String name, List<String> arguments, Environment environment)
			implements ContextExpression {

		@Override
		public ContextExpression withEnvironment(Environment newEnvironment) {
			return new DefinitionCall(name, arguments, newEnvironment);
		}
	}
}
