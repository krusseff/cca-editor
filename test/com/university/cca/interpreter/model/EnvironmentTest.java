package com.university.cca.interpreter.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class EnvironmentTest {

	private final Environment environment = new Environment();

	@Test
	void unknownNameIsItsOwnValue() {
		assertFalse(environment.contains("x"));
		assertEquals("x", environment.valueOf("x"));
		assertEquals(Binding.FREE_NAME_ID, environment.idOf("x"));
	}

	@Test
	void firstBindingCounts() {
		environment.addLast(new Binding("x", "old", 1));
		environment.addFirst(new Binding("x", "new", 2));

		assertEquals("new", environment.valueOf("x"));
		assertEquals(2, environment.idOf("x"));
	}

	@Test
	void declaresNamesInFrontOfOthers() {
		environment.declareAll(List.of("x", "y"), new IdSequence());

		assertEquals(2, environment.size());
		assertEquals("y", environment.get(0).getName());
		assertEquals(1, environment.idOf("y"));
		assertEquals(0, environment.idOf("x"));
	}

	@Test
	void assignsOnlyFirstBinding() {
		environment.addLast(new Binding("x", "a", 1));
		environment.addLast(new Binding("x", "b", 2));

		environment.assign("x", "c", 3);
		environment.assign("y", "c", 3);

		assertEquals("c", environment.get(0).getValue());
		assertEquals("b", environment.get(1).getValue());
		assertFalse(environment.contains("y"));
	}

	@Test
	void extendedEnvironmentSharesBindings() {
		environment.addLast(new Binding("x", "x", 1));
		Environment extended = environment.extend();
		extended.addFirst(new Binding("y", "y", 2));

		extended.assign("x", "a", 3);

		assertSame(environment.get(0), extended.get(1));
		assertEquals("a", environment.valueOf("x"));
		assertFalse(environment.contains("y"));
	}

	@Test
	void copyIsIndependent() {
		environment.addLast(new Binding("x", "x", 1));
		Environment copy = environment.copy();

		copy.assign("x", "a", 3);

		assertNotSame(environment.get(0), copy.get(0));
		assertEquals("x", environment.valueOf("x"));
		assertEquals(1, environment.idOf("x"));
	}

	@Test
	void sameNameNeedsSameValueAndId() {
		environment.addLast(new Binding("x", "n", 1));
		Environment other = new Environment();
		other.addLast(new Binding("y", "n", 1));
		other.addLast(new Binding("z", "n", 2));

		assertTrue(environment.isSameName("x", other, "y"));
		assertFalse(environment.isSameName("x", other, "z"));
		assertFalse(environment.isSameName("x", other, "n"));
		assertTrue(environment.isSameName("free", other, "free"));
	}
}
