package com.university.cca.interpreter.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class BodyTest {

	private final Environment environment = new Environment();
	private final Body body = new Body();

	private static List<Term> process(Term... terms) {
		return new ArrayList<>(List.of(terms));
	}

	private Capability send() {
		return Capability.communication(
			CapabilityKind.SEND, Direction.LOCAL, null, List.of(), environment);
	}

	private Ambient ambient() {
		return new Ambient("a", environment, null);
	}

	@Test
	void newBodyIsEmpty() {
		assertTrue(body.isEmpty());
		assertFalse(body.isCompound());
	}

	@Test
	void oneProcessIsNotCompound() {
		body.getProcesses().add(process(send()));
		assertFalse(body.isCompound());
		assertEquals(1, body.size());

		body.getChildren().add(ambient());
		assertTrue(body.isCompound());
		assertEquals(2, body.size());
	}

	@Test
	void normaliseMovesTermsToTheirLists() {
		Abstraction abstraction = new Abstraction("f", List.of(), environment, environment, new Body());
		Body nested = new Body();
		nested.getChildren().add(ambient());
		nested.getProcesses().add(process(send()));
		body.getProcesses().add(process());
		body.getProcesses().add(process(ambient()));
		body.getProcesses().add(process(abstraction));
		body.getProcesses().add(process(Capability.block(nested, environment)));

		body.normalise();

		assertEquals(2, body.getChildren().size());
		assertSame(abstraction, body.getAbstractions().get(0));
		assertEquals(1, body.getProcesses().size());
	}

	@Test
	void lockIsAppliedToFirstCapabilities() {
		Capability first = send();
		Capability second = send();
		Capability inChild = send();
		Capability inBlock = send();
		Ambient child = ambient();
		child.getBody().getProcesses().add(process(inChild));
		Body block = new Body();
		block.getProcesses().add(process(inBlock));
		body.getChildren().add(child);
		body.getProcesses().add(process(first, second));
		body.getProcesses().add(process(Capability.block(block, environment)));

		ReplicationLock lock = new ReplicationLock(true);
		body.applyLock(lock);

		assertSame(lock, first.getLock());
		assertSame(lock, inChild.getLock());
		assertSame(lock, inBlock.getLock());
		assertNull(second.getLock());

		first.openLock();
		second.openLock();
		assertFalse(lock.isClosed());
	}
}
