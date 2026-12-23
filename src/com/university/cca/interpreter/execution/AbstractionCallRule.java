package com.university.cca.interpreter.execution;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.university.cca.interpreter.CcaException;
import com.university.cca.interpreter.model.Abstraction;
import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.Direction;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Term;
import com.university.cca.interpreter.output.CcaOutput;

/**
 * Executes a call to a process abstraction: replaces the call with a copy of the abstraction's body.
 */
class AbstractionCallRule {

	private final TermCopier copier;
	private final CcaOutput output;

	AbstractionCallRule(TermCopier copier, CcaOutput output) {
		this.copier = copier;
		this.output = output;
	}

	/**
	 * Tries to execute the call that is the first capability of the process.
	 *
	 * @param ambient the ambient that contains the process
	 * @return the description of the step, or empty if no reachable abstraction fits
	 * @throws CcaException if the call has a continuation but the abstraction contains parallel components
	 */
	Optional<String> apply(Ambient ambient, List<Term> process) {
		Capability call = (Capability) process.get(0);
		Environment environment = call.getEnvironment();

		for (Ambient owner : Neighbourhood.reachableFrom(ambient, call)) {
			for (Abstraction abstraction : owner.getBody().getAbstractions()) {
				if (!abstraction.environment().isSameName(abstraction.name(), environment, call.getName())) {
					continue;
				}
				checkContinuation(call, process, abstraction.body());
				if (call.getParameters().size() == abstraction.parameters().size()) {
					Body expansion = expand(call, abstraction, ambient);
					call.openLock();
					process.remove(0);
					replaceCall(process, expansion, ambient);
					return Optional.of(describe(call, owner, ambient));
				}
			}
		}
		return Optional.empty();
	}

	/**
	 * Copies the body of the abstraction and gives its parameters the values of the arguments.
	 */
	private Body expand(Capability call, Abstraction abstraction, Ambient ambient) {
		Environment environment = call.getEnvironment();
		Abstraction copy = copier.copy(abstraction, ambient, environment);
		for (int i = 0; i < copy.parameters().size(); i++) {
			String argument = call.getParameters().get(i);
			copy.bodyEnvironment().assign(
				copy.parameters().get(i), environment.valueOf(argument), environment.idOf(argument));
		}
		return copy.body();
	}

	/**
	 * Puts the expansion in the place of the call. If the call has a continuation,
	 * the expansion has at most one component and the continuation follows it.
	 */
	private static void replaceCall(List<Term> continuation, Body expansion, Ambient ambient) {
		if (!continuation.isEmpty()) {
			expansion.normalise();
			if (!expansion.getProcesses().isEmpty()) {
				continuation.addAll(0, unpackLastBlock(expansion.getProcesses().remove(0)));
			}
		}
		ambient.getBody().merge(expansion);
	}

	/**
	 * Replaces a block at the end of the process with its only component, so that another process can follow.
	 */
	private static List<Term> unpackLastBlock(List<Term> process) {
		List<Term> unpacked = new ArrayList<>(process);
		while (!unpacked.isEmpty() && isBlock(unpacked.getLast())) {
			Body block = ((Capability) unpacked.removeLast()).getProcess();
			block.normalise();
			unpacked.addAll(block.getChildren());
			unpacked.addAll(block.getAbstractions());
			block.getProcesses().forEach(unpacked::addAll);
		}
		return unpacked;
	}

	private static boolean isBlock(Term term) {
		return term instanceof Capability capability && capability.getKind() == CapabilityKind.BLOCK;
	}

	private void checkContinuation(Capability call, List<Term> process, Body abstractionBody) {
		boolean hasContinuation = process.size() > 1;
		if (!hasContinuation) {
			return;
		}
		if (abstractionBody.size() > 1) {
			// The spelling is kept from the original interpreter, because it is part of the output.
			reportContinuation(call, "prcess");
		} else if (endsWithParallelComponents(abstractionBody)) {
			boolean isNamedParent = call.getDirection() == Direction.PARENT && call.hasLocation();
			reportContinuation(call, isNamedParent ? "process" : "prcess");
		}
	}

	/**
	 * Tells whether the body has parallel components, also in a block at the end of its only process.
	 */
	private static boolean endsWithParallelComponents(Body body) {
		if (body.size() != 1 || body.getProcesses().isEmpty()) {
			return body.size() > 1;
		}
		Term last = body.getProcesses().get(0).getLast();
		return isBlock(last) && endsWithParallelComponents(((Capability) last).getProcess());
	}

	private void reportContinuation(Capability call, String processWord) {
		output.print("\nERROR: a call to the " + processWord + " abstraction  \"" + call.getCurrentName()
			+ "\" cannot have a continuation.\n This process abstraction contains parallel components.\n");
		throw new CcaException("CCA interpreter error");
	}

	private static String describe(Capability call, Ambient owner, Ambient caller) {
		String caption = "\" in the ambient \"" + caller.getCurrentName() + "\"";
		if (call.getDirection() == Direction.LOCAL) {
			return "local call to the abstraction \"" + call.getCurrentName() + caption;
		}
		return "call to the abstraction \"" + owner.getCurrentName() + call.getDirection().getSymbol()
			+ call.getCurrentName() + caption;
	}
}
