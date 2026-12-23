package com.university.cca.interpreter.execution;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Binding;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.ContextExpression;
import com.university.cca.interpreter.model.Definition;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.model.Term;

/**
 * Evaluates context expressions against the current state of a program.
 */
class ContextExpressionEvaluator {

	private final Program program;

	ContextExpressionEvaluator(Program program) {
		this.program = program;
	}

	/**
	 * Tells whether the guard of a capability holds. A capability without a guard is always enabled.
	 */
	boolean isEnabled(Capability capability) {
		return capability.getCondition() == null || holds(capability.getCondition(), capability);
	}

	/**
	 * Tells whether the expression holds for the whole program.
	 *
	 * @param hole the capability that evaluates the expression, which is the meaning of <code>this</code>
	 */
	boolean holds(ContextExpression expression, Capability hole) {
		return holds(expression, program.getRoot(), hole);
	}

	private boolean holds(ContextExpression expression, Ambient context, Capability hole) {
		return switch (expression) {
			case ContextExpression.Parallel parallel -> holdsInParallel(parallel, context, hole);
			case ContextExpression.And and -> holds(and.left(), context, hole) && holds(and.right(), context, hole);
			case ContextExpression.Or or -> holds(or.left(), context, hole) || holds(or.right(), context, hole);
			case ContextExpression.Not not -> !holds(not.operand(), context, hole);
			case ContextExpression.True ignored -> true;
			case ContextExpression.False ignored -> false;
			case ContextExpression.Hole ignored -> isHole(context, hole);
			case ContextExpression.Next next -> hasSingleChild(context)
				&& holds(next.operand(), context.getBody().getChildren().get(0), hole);
			case ContextExpression.Somewhere somewhere -> holdsSomewhere(somewhere, context, hole);
			case ContextExpression.Located located -> holdsInside(located, context, hole);
			case ContextExpression.NameMatch match -> match.environment().valueOf(match.left())
				.equals(match.environment().valueOf(match.right()));
			case ContextExpression.DefinitionCall call -> holdsByDefinition(call, context, hole);
		};
	}

	private static boolean isHole(Ambient context, Capability hole) {
		List<List<Term>> processes = context.getBody().getProcesses();
		if (processes.size() != 1 || processes.get(0).isEmpty()) {
			return false;
		}
		return processes.get(0).get(0) == hole;
	}

	private static boolean hasSingleChild(Ambient context) {
		return context.getBody().getChildren().size() == 1;
	}

	private boolean holdsSomewhere(ContextExpression.Somewhere somewhere, Ambient context, Capability hole) {
		if (holds(somewhere.operand(), context, hole)) {
			return true;
		}
		for (Ambient child : context.getBody().getChildren()) {
			if (holds(somewhere, child, hole)) {
				return true;
			}
		}
		return false;
	}

	private boolean holdsInside(ContextExpression.Located located, Ambient context, Capability hole) {
		if (!hasSingleChild(context)) {
			return false;
		}
		Ambient child = context.getBody().getChildren().get(0);
		return child.getCurrentName().equals(located.environment().valueOf(located.name()))
			&& holds(located.content(), child, hole);
	}

	private boolean holdsByDefinition(ContextExpression.DefinitionCall call, Ambient context, Capability hole) {
		Environment environment = call.environment();
		String name = environment.valueOf(call.name());
		List<String> arguments = call.arguments();

		for (Definition definition : program.getDefinitions()) {
			List<String> parameters = definition.parameters();
			if (name.equals(definition.name()) && parameters.size() == arguments.size()) {
				Environment extended = new Environment();
				for (int i = 0; i < parameters.size(); i++) {
					String argument = arguments.get(i);
					extended.addLast(new Binding(
						parameters.get(i), environment.valueOf(argument), environment.idOf(argument)));
				}
				extended.addAll(environment);
				return holds(definition.expression().withEnvironment(extended), context, hole);
			}
		}
		return false;
	}

	/**
	 * Tells whether the components of the context can be divided among the parallel expressions.
	 *
	 * <p>Expressions that also hold for an empty ambient do not need a component. The others need at least
	 * one component each, and expressions that match the same components need as many of them as there
	 * are such expressions.</p>
	 */
	private boolean holdsInParallel(ContextExpression.Parallel parallel, Ambient context, Capability hole) {
		List<ContextExpression> expressions = parallel.components();
		if (expressions.size() == 1) {
			return holds(expressions.get(0), context, hole);
		}

		Ambient empty = new Ambient(context.getName(), null, null);
		List<Integer> demanding = new ArrayList<>();
		for (int i = 0; i < expressions.size(); i++) {
			if (!holds(expressions.get(i), empty, hole)) {
				demanding.add(i);
			}
		}

		Body body = context.getBody();
		int components = body.getChildren().size() + body.getProcesses().size();
		if (demanding.isEmpty()) {
			return true;
		}
		if (demanding.size() > components) {
			return false;
		}
		if (demanding.size() == expressions.size() && expressions.size() != components) {
			return false;
		}

		List<List<Boolean>> matches = new ArrayList<>();
		for (ContextExpression expression : expressions) {
			List<Boolean> row = matchComponents(expression, context, hole);
			if (!row.contains(true)) {
				return false;
			}
			matches.add(row);
		}
		return hasEnoughComponents(demanding, matches);
	}

	/**
	 * Evaluates the expression for each child ambient and each process of the context separately.
	 */
	private List<Boolean> matchComponents(ContextExpression expression, Ambient context, Capability hole) {
		List<Boolean> row = new ArrayList<>();
		for (Ambient child : context.getBody().getChildren()) {
			Ambient single = new Ambient(context.getName(), context.getEnvironment(), context.getParent());
			single.getBody().getChildren().add(child);
			row.add(holds(expression, single, hole));
		}
		for (List<Term> process : context.getBody().getProcesses()) {
			Ambient single = new Ambient(context.getName(), context.getEnvironment(), context.getParent());
			single.getBody().getProcesses().add(process);
			row.add(holds(expression, single, hole));
		}
		return row;
	}

	private static boolean hasEnoughComponents(List<Integer> demanding, List<List<Boolean>> matches) {
		List<List<Boolean>> rows = demanding.stream().map(matches::get).toList();
		for (List<Boolean> row : rows) {
			if (Collections.frequency(rows, row) > Collections.frequency(row, true)) {
				return false;
			}
		}
		return true;
	}
}
