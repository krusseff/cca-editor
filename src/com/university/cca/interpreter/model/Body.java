package com.university.cca.interpreter.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The parallel components of an ambient, an abstraction or a block:
 * child ambients, process abstractions and sequential processes.
 */
public class Body {

	private final List<Ambient> children = new ArrayList<>();
	private final List<Abstraction> abstractions = new ArrayList<>();
	private final List<List<Term>> processes = new ArrayList<>();

	public List<Ambient> getChildren() {
		return children;
	}

	public List<Abstraction> getAbstractions() {
		return abstractions;
	}

	/**
	 * Returns the sequential processes. Each one is a list of terms, and its first term is executed next.
	 */
	public List<List<Term>> getProcesses() {
		return processes;
	}

	public int size() {
		return children.size() + abstractions.size() + processes.size();
	}

	public boolean isEmpty() {
		return size() == 0;
	}

	/**
	 * Tells whether the body needs more than one line when it is displayed.
	 */
	public boolean isCompound() {
		return processes.size() > 1 || !children.isEmpty() || !abstractions.isEmpty();
	}

	/**
	 * Adds the components of another body to this one.
	 */
	public void merge(Body other) {
		children.addAll(other.children);
		processes.addAll(other.processes);
		abstractions.addAll(other.abstractions);
	}

	/**
	 * Removes finished processes, unpacks blocks, and moves ambients and abstractions
	 * that are next in a process to the lists where they belong.
	 */
	public void normalise() {
		int i = 0;
		while (i < processes.size()) {
			List<Term> process = processes.get(i);
			if (process.isEmpty()) {
				processes.remove(i);
				continue;
			}
			switch (process.get(0)) {
				case Ambient ambient -> {
					children.add(ambient);
					process.remove(0);
				}
				case Abstraction abstraction -> {
					abstractions.add(abstraction);
					process.remove(0);
				}
				case Capability capability when capability.getKind() == CapabilityKind.BLOCK -> {
					merge(capability.getProcess());
					processes.remove(i);
				}
				case Capability capability -> i++;
			}
		}
	}

	/**
	 * Applies the lock to the capabilities that can be executed first, also in child ambients.
	 */
	public void applyLock(ReplicationLock lock) {
		children.forEach(child -> child.getBody().applyLock(lock));
		for (List<Term> process : processes) {
			if (!process.isEmpty() && process.get(0) instanceof Capability capability) {
				capability.applyLock(lock);
			}
		}
	}
}
