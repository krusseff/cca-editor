package com.university.cca.interpreter.execution;

import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.Direction;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Term;

/**
 * Executes <code>send</code> and <code>recv</code>: finds a partner and passes the message.
 */
class CommunicationRule {

	private final ContextExpressionEvaluator evaluator;

	CommunicationRule(ContextExpressionEvaluator evaluator) {
		this.evaluator = evaluator;
	}

	/**
	 * Tries to execute the first capability of a process.
	 *
	 * @param ambient the ambient that contains the process
	 * @param index   the position of the process in the ambient
	 * @return the description of the step, or empty if there is no partner
	 */
	Optional<String> apply(Ambient ambient, int index) {
		List<List<Term>> processes = ambient.getBody().getProcesses();
		List<Term> process = processes.get(index);
		Capability capability = (Capability) process.get(0);

		if (capability.getDirection() == Direction.LOCAL) {
			// Pairs with an earlier process were already tried from the side of that process.
			return communicate(ambient, process, ambient, processes.subList(index + 1, processes.size()));
		}
		for (Ambient neighbour : Neighbourhood.reachableFrom(ambient, capability)) {
			Optional<String> step = communicate(ambient, process, neighbour, neighbour.getBody().getProcesses());
			if (step.isPresent()) {
				return step;
			}
		}
		return Optional.empty();
	}

	private Optional<String> communicate(Ambient ambient, List<Term> process,
										 Ambient partnerAmbient, List<List<Term>> candidates) {
		Capability capability = (Capability) process.get(0);
		for (List<Term> candidate : candidates) {
			// A process can also be finished, or continue with an ambient or an abstraction that is not unpacked yet.
			if (!candidate.isEmpty() && candidate.get(0) instanceof Capability partner
					&& canCommunicate(ambient, capability, partner)) {
				boolean isSender = capability.getKind() == CapabilityKind.SEND;
				String message = isSender ? pass(capability, partner) : pass(partner, capability);
				capability.openLock();
				partner.openLock();
				process.remove(0);
				candidate.remove(0);
				return Optional.of(isSender
					? describe(capability, ambient, message, partnerAmbient)
					: describe(partner, partnerAmbient, message, ambient));
			}
		}
		return Optional.empty();
	}

	private boolean canCommunicate(Ambient ambient, Capability capability, Capability partner) {
		return partner.getKind() == partnerKindOf(capability)
			&& partner.getDirection() == capability.getDirection().opposite()
			&& isAddressedTo(ambient, capability, partner)
			&& capability.getParameters().size() == partner.getParameters().size()
			&& evaluator.isEnabled(partner);
	}

	private static CapabilityKind partnerKindOf(Capability capability) {
		return capability.getKind() == CapabilityKind.SEND ? CapabilityKind.RECEIVE : CapabilityKind.SEND;
	}

	/**
	 * Tells whether the partner accepts any ambient or names the given one.
	 */
	private static boolean isAddressedTo(Ambient ambient, Capability capability, Capability partner) {
		return !partner.hasLocation() || capability.getEnvironment().isSameName(
			ambient.getName(), partner.getEnvironment(), partner.getLocation());
	}

	/**
	 * Gives the parameters of the receiver the values from the sender, and returns the message text.
	 */
	private static String pass(Capability sender, Capability receiver) {
		Environment source = sender.getEnvironment();
		StringJoiner message = new StringJoiner(",");
		for (int i = 0; i < sender.getParameters().size(); i++) {
			String argument = sender.getParameters().get(i);
			String value = source.valueOf(argument);
			message.add(value);
			receiver.getEnvironment().assign(receiver.getParameters().get(i), value, source.idOf(argument));
		}
		return message.toString();
	}

	private static String describe(Capability send, Ambient sender, String message, Ambient receiver) {
		String relationship = switch (send.getDirection()) {
			case LOCAL -> "Local: ";
			case PARENT -> "Child to parent: ";
			case CHILD -> "Parent to child: ";
			case SIBLING -> "Sibling to sibling: ";
		};
		return relationship + sender.getCurrentName() + " ===(" + message + ")===> " + receiver.getCurrentName();
	}
}
