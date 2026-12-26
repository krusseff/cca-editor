package com.university.cca.interpreter.output;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CcaOutputTest {

	@Test
	void newOutputIsEmpty() {
		assertEquals("", new CcaOutput().getOutput());
	}

	@Test
	void collectsText() {
		CcaOutput output = new CcaOutput();
		output.print("a");
		output.println("b");
		output.print("c");

		assertEquals("ab\nc", output.getOutput());
	}
}
