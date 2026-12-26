package com.university.cca.interpreter.execution;

import java.util.List;

import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Capability;

/**
 * Finds the ambients that a capability can reach.
 */
final class Neighbourhood {

	private Neighbourhood() {
		// Prevent creating an object of type Neighbourhood class
	}

	/**
	 * Returns the ambients in the direction of the capability.
	 * If the capability has a location, only the ambients with that name are included.
	 */
	static List<Ambient> reachableFrom(Ambient ambient, Capability capability) {
		List<Ambient> neighbours = switch (capability.getDirection()) {
			case LOCAL -> List.of(ambient);
			case PARENT -> ambient.getParent() == null ? List.of() : List.of(ambient.getParent());
			case CHILD -> ambient.getBody().getChildren();
			case SIBLING -> siblingsOf(ambient);
		};
		if (!capability.hasLocation()) {
			return neighbours;
		}
		return neighbours.stream()
			.filter(neighbour -> neighbour.isNamed(capability.getEnvironment(), capability.getLocation()))
			.toList();
	}

	static List<Ambient> siblingsOf(Ambient ambient) {
		if (ambient.getParent() == null) {
			return List.of();
		}
		return ambient.getParent().getBody().getChildren().stream()
			.filter(child -> child != ambient)
			.toList();
	}
}
