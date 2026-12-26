package com.university.cca.interpreter.parser;

import java.util.ArrayList;
import java.util.List;

import com.university.cca.interpreter.CcaException;
import com.university.cca.interpreter.model.Abstraction;
import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Binding;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.ContextExpression;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.model.Term;
import com.university.cca.interpreter.output.CcaOutput;

/**
 * Builds the model while the generated parser reads a program,
 * and reports the mistakes that the grammar itself does not exclude.
 */
class ModelBuilder {

	private final Program program = new Program();
	private final CcaOutput output;

	ModelBuilder(CcaOutput output) {
		this.output = output;
	}

	Program getProgram() {
		return program;
	}

	/**
	 * Returns an environment in which the names are declared in addition to those of the given environment.
	 */
	Environment declare(List<String> names, Environment environment) {
		Environment extended = environment.extend();
		extended.declareAll(names, program.getIds());
		return extended;
	}

	/**
	 * Creates an ambient without a body. If its name is not declared, it becomes a free name of the program.
	 */
	Ambient ambient(String name, Environment environment, Ambient parent) {
		Environment rootEnvironment = program.getRoot().getEnvironment();
		if (!environment.contains(name) && !rootEnvironment.contains(name)) {
			rootEnvironment.addLast(new Binding(name, name, Binding.FREE_NAME_ID));
		}
		return new Ambient(name, environment, parent);
	}

	/**
	 * Puts a sequential process into a body of its own.
	 */
	Body toBody(List<Term> process) {
		Body body = new Body();
		if (process.isEmpty()) {
			return body;
		}
		switch (process.get(0)) {
			case Ambient ambient -> body.getChildren().add(ambient);
			case Abstraction abstraction -> body.getAbstractions().add(abstraction);
			case Capability ignored -> body.getProcesses().add(process);
		}
		return body;
	}

	/**
	 * Adds a guard to the first capability of the process.
	 *
	 * @throws CcaException if the process does not start with a capability that can have a guard
	 */
	void addGuard(ContextExpression guard, List<Term> process) {
		if (process.isEmpty() || !(process.get(0) instanceof Capability capability)) {
			throw error("a guard must be followed by a capability.");
		}
		if (capability.getKind() == CapabilityKind.BLOCK) {
			throw error("a guard cannot be followed by a \"{\".");
		}
		if (capability.getCondition() != null) {
			throw error("cascading guards not allowed.");
		}
		capability.setCondition(guard);
	}

	ContextExpression.Parallel parallel(ContextExpression component) {
		return new ContextExpression.Parallel(List.of(component));
	}

	/**
	 * Puts a context expression in parallel with the ones that follow it.
	 */
	ContextExpression.Parallel compose(ContextExpression first, ContextExpression.Parallel others) {
		checkComposable(others.components().getLast());
		List<ContextExpression> components = new ArrayList<>();
		components.add(first);
		components.addAll(others.components());
		return new ContextExpression.Parallel(components);
	}

	/**
	 * Checks that a component of a parallel context expression is not a call to a definition.
	 */
	void checkComposable(ContextExpression component) {
		if (component instanceof ContextExpression.DefinitionCall call) {
			throw error("Definition \"" + call.name() + "\" cannot be composed in parallel.");
		}
	}

	private CcaException error(String description) {
		output.print("\nERROR: " + description + "\n");
		return new CcaException("CCA interpreter error");
	}
}
