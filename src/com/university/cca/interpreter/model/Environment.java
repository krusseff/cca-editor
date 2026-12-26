package com.university.cca.interpreter.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * An ordered list of bindings. If a name is bound more than once, the first binding counts.
 */
public class Environment {

	private final List<Binding> bindings = new ArrayList<>();

	/**
	 * Returns a new environment that shares the bindings of this one.
	 */
	public Environment extend() {
		Environment extended = new Environment();
		extended.addAll(this);
		return extended;
	}

	/**
	 * Returns a new environment with independent copies of the bindings.
	 */
	public Environment copy() {
		Environment copy = new Environment();
		bindings.forEach(binding -> copy.bindings.add(binding.copy()));
		return copy;
	}

	public void addFirst(Binding binding) {
		bindings.add(0, binding);
	}

	public void addLast(Binding binding) {
		bindings.add(binding);
	}

	/**
	 * Adds the bindings of another environment after the existing ones. The bindings are shared.
	 */
	public void addAll(Environment other) {
		bindings.addAll(other.bindings);
	}

	/**
	 * Declares the names one by one, so that the last one becomes the first binding.
	 */
	public void declareAll(List<String> names, IdSequence ids) {
		names.forEach(name -> addFirst(Binding.declare(name, ids)));
	}

	public int size() {
		return bindings.size();
	}

	public Binding get(int index) {
		return bindings.get(index);
	}

	public boolean contains(String name) {
		return find(name).isPresent();
	}

	/**
	 * Returns the value of the name, or the name itself if it is not bound.
	 */
	public String valueOf(String name) {
		return find(name).map(Binding::getValue).orElse(name);
	}

	/**
	 * Returns the identifier of the name, or {@link Binding#FREE_NAME_ID} if it is not bound.
	 */
	public int idOf(String name) {
		return find(name).map(Binding::getId).orElse(Binding.FREE_NAME_ID);
	}

	/**
	 * Changes the first binding of the name. Does nothing if the name is not bound.
	 */
	public void assign(String name, String value, int id) {
		find(name).ifPresent(binding -> binding.assign(value, id));
	}

	/**
	 * Tells whether a name of this environment and a name of another one are the same name.
	 */
	public boolean isSameName(String name, Environment other, String otherName) {
		return valueOf(name).equals(other.valueOf(otherName)) && idOf(name) == other.idOf(otherName);
	}

	private Optional<Binding> find(String name) {
		for (Binding binding : bindings) {
			if (binding.getName().equals(name)) {
				return Optional.of(binding);
			}
		}
		return Optional.empty();
	}
}
