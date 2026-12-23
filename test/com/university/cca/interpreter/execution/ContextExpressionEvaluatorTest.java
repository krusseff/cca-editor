package com.university.cca.interpreter.execution;

import static com.university.cca.interpreter.InterpreterRunner.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for the context expressions. Each expression is the guard of a <code>send</code> in the ambient
 * <code>h</code>, so the message is passed only if the expression holds for the whole program.
 */
class ContextExpressionEvaluatorTest {

	private static final String DECLARATIONS = """
		BEGIN_DECLS
			def has(x) = { somewhere (x[true] | true) }
			def both(x,y) = { has(x) and has(y) }
			def never() = { false }
		END_DECLS
		""";

	private static boolean holds(String expression) {
		return !steps(DECLARATIONS
			+ "h[ <" + expression + "> send(m).0 | recv(x).0 | i[ j[ 0 ] ] ] | k[ 0 ]").isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"true",
		"not false",
		"true and true",
		"false or true",
		"a = a",
		"h[true] | k[true]",
		"k[true] | h[true]",
		"h[true] | true",
		"true | true",
		"h[i[j[true]] | true] | true",
		"somewhere (this | true)",
		"h[this | true] | true",
		"somewhere (i[j[true]] | true)",
		"somewhere (next (next (true)))",
		"has(j)",
		"both(k,j)"
	})
	void expressionHolds(String expression) {
		assertEquals(true, holds(expression), expression);
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"false",
		"not true",
		"true and false",
		"false or false",
		"a = b",
		"h[true]",
		"h[true] | h[true]",
		"h[true] | k[true] | j[true]",
		"h[true] | k[true] | h[true] | true",
		"q[true] | true",
		"next (true)",
		"this",
		"h[this] | true",
		"somewhere (q[true] | true)",
		"has(q)",
		"both(k,q)",
		"never()",
		"has(h,k)",
		"unknown(h)"
	})
	void expressionDoesNotHold(String expression) {
		assertEquals(false, holds(expression), expression);
	}
}
