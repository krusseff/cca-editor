package com.university.cca.interpreter.execution;

import java.util.List;
import java.util.Optional;

import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.Term;

/**
 * Executes <code>in</code>, <code>out</code> and <code>del</code>, which change the structure of the ambients.
 * Each method tries to execute the first capability of the process, and returns the description
 * of the step or empty if the capability cannot be executed.
 */
class MobilityRule {

	/**
	 * Moves the ambient into a sibling.
	 */
	Optional<String> enter(Ambient ambient, List<Term> process) {
		Capability capability = (Capability) process.get(0);
		Optional<Ambient> target = Neighbourhood.siblingsOf(ambient).stream()
			.filter(sibling -> sibling.isNamed(capability.getEnvironment(), capability.getName()))
			.findFirst();
		if (target.isEmpty()) {
			return Optional.empty();
		}
		ambient.moveInto(target.get());
		finish(process, capability);
		return Optional.of("ambient \"" + ambient.getCurrentName()
			+ "\" moves into ambient \"" + target.get().getCurrentName() + "\"");
	}

	/**
	 * Moves the ambient out of its parent. An ambient cannot leave the root of the program.
	 */
	Optional<String> exit(Ambient ambient, List<Term> process) {
		Ambient parent = ambient.getParent();
		if (parent == null || parent.getParent() == null) {
			return Optional.empty();
		}
		ambient.moveInto(parent.getParent());
		finish(process, (Capability) process.get(0));
		return Optional.of("ambient \"" + ambient.getCurrentName()
			+ "\" moves out of ambient \"" + parent.getCurrentName() + "\"");
	}

	/**
	 * Deletes an empty child ambient.
	 */
	Optional<String> delete(Ambient ambient, List<Term> process) {
		Capability capability = (Capability) process.get(0);
		Optional<Ambient> target = ambient.getBody().getChildren().stream()
			.filter(child -> child.isNamed(capability.getEnvironment(), capability.getName()))
			.filter(child -> child.getBody().isEmpty())
			.findFirst();
		if (target.isEmpty()) {
			return Optional.empty();
		}
		ambient.getBody().getChildren().remove(target.get());
		finish(process, capability);
		return Optional.of("delete ambient \"" + ambient.getEnvironment().valueOf(target.get().getName())
			+ "\" in ambient \"" + ambient.getCurrentName() + "\"");
	}

	private static void finish(List<Term> process, Capability capability) {
		capability.openLock();
		process.remove(0);
	}
}
