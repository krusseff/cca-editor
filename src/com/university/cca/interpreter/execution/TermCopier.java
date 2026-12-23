package com.university.cca.interpreter.execution;

import java.util.ArrayList;
import java.util.List;

import com.university.cca.interpreter.model.Abstraction;
import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Binding;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.IdSequence;
import com.university.cca.interpreter.model.ReplicationLock;
import com.university.cca.interpreter.model.Term;

/**
 * Copies processes for replication and for calls to process abstractions.
 * Names that are bound inside a copy get new identifiers, so copies do not share them.
 */
class TermCopier {

	private final IdSequence ids;

	TermCopier(IdSequence ids) {
		this.ids = ids;
	}

	/**
	 * Copies a body.
	 *
	 * @param body        the body to copy
	 * @param newParent   the ambient that will contain the copy
	 * @param environment the environment of the copy
	 */
	Body copy(Body body, Ambient newParent, Environment environment) {
		Body copy = new Body();
		for (Ambient child : body.getChildren()) {
			copy.getChildren().add(copy(child, newParent, environment));
		}
		for (Abstraction abstraction : body.getAbstractions()) {
			copy.getAbstractions().add(copy(abstraction, newParent, environment));
		}
		for (List<Term> process : body.getProcesses()) {
			copy.getProcesses().add(copyProcess(process, newParent, environment));
		}
		return copy;
	}

	/**
	 * Copies an abstraction. The names of its body environment keep their identifiers.
	 */
	Abstraction copy(Abstraction abstraction, Ambient newParent, Environment environment) {
		Environment bodyEnvironment = abstraction.bodyEnvironment().copy();
		Body body = copy(abstraction.body(), newParent, bodyEnvironment);
		return new Abstraction(abstraction.name(), abstraction.parameters(), environment, bodyEnvironment, body);
	}

	/**
	 * Copies a sequential process. Each term sees the names that the terms before it declare.
	 */
	private List<Term> copyProcess(List<Term> process, Ambient newParent, Environment environment) {
		List<Term> copy = new ArrayList<>();
		Environment current = environment;
		for (Term term : process) {
			Term termCopy = switch (term) {
				case Ambient ambient -> copy(ambient, newParent, current);
				case Abstraction abstraction -> copy(abstraction, newParent, current);
				case Capability capability -> copy(capability, newParent, current);
			};
			copy.add(termCopy);
			current = termCopy.getEnvironment();
		}
		return copy;
	}

	private Ambient copy(Ambient ambient, Ambient newParent, Environment environment) {
		Ambient copy = new Ambient(ambient.getName(), environment, newParent);
		copy.setBody(copy(ambient.getBody(), copy, environment));
		return copy;
	}

	private Capability copy(Capability capability, Ambient newParent, Environment environment) {
		Capability copy = capability.withEnvironment(environmentOfCopy(capability, environment));
		if (capability.getCondition() != null) {
			// The condition of a search uses the variables of the search. A guard is evaluated before
			// its capability is executed, so it does not see the names that the capability declares.
			boolean isSearch = capability.getKind() == CapabilityKind.SEARCH;
			copy.setCondition(capability.getCondition().withEnvironment(
				isSearch ? copy.getEnvironment() : environment));
		}
		switch (capability.getKind()) {
			case REPLICATION -> {
				copy.setLock(new ReplicationLock(false));
				copyContainedProcess(capability, copy, newParent);
			}
			case RESTRICTION, SEARCH, BLOCK -> copyContainedProcess(capability, copy, newParent);
			default -> {
				// The other capabilities do not contain a process.
			}
		}
		return copy;
	}

	private void copyContainedProcess(Capability source, Capability target, Ambient newParent) {
		target.setProcess(copy(source.getProcess(), newParent, target.getEnvironment()));
	}

	/**
	 * Returns the environment of a copied capability, extended with new bindings for the names it declares.
	 */
	private Environment environmentOfCopy(Capability capability, Environment environment) {
		return switch (capability.getKind()) {
			case RESTRICTION -> {
				Binding declared = capability.getEnvironment().get(0);
				Environment extended = environment.extend();
				extended.addFirst(new Binding(declared.getName(), declared.getValue(), ids.next()));
				yield extended;
			}
			case SEARCH, RECEIVE -> {
				Environment extended = environment.extend();
				extended.declareAll(capability.getParameters(), ids);
				yield extended;
			}
			default -> environment;
		};
	}
}
