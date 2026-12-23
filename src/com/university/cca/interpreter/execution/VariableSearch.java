package com.university.cca.interpreter.execution;

import java.util.List;

import com.university.cca.interpreter.model.Binding;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Program;

/**
 * Executes <code>find x,y : E for P</code>: looks for values of the variables that make the condition true.
 */
class VariableSearch {

	private final Program program;
	private final ContextExpressionEvaluator evaluator;
	private final Runnable limitCheck;

	/**
	 * @param limitCheck is called for each combination of values, because their number grows
	 *                   exponentially with the number of variables
	 */
	VariableSearch(Program program, ContextExpressionEvaluator evaluator, Runnable limitCheck) {
		this.program = program;
		this.evaluator = evaluator;
		this.limitCheck = limitCheck;
	}

	/**
	 * Tries to bind the variables of the search. If it succeeds, the variables keep the values that were found.
	 */
	boolean bindVariables(Capability search) {
		return bindVariables(search, 0);
	}

	private boolean bindVariables(Capability search, int first) {
		List<String> variables = search.getParameters();
		if (first >= variables.size()) {
			limitCheck.run();
			return evaluator.holds(search.getCondition(), search);
		}

		Environment environment = search.getEnvironment();
		String variable = variables.get(first);
		String originalValue = environment.valueOf(variable);
		int originalId = environment.idOf(variable);

		for (int i = first; i < variables.size(); i++) {
			if (tryValues(environment, variables.get(i), search, first)
					|| tryValues(program.getRoot().getEnvironment(), variables.get(i), search, first)) {
				return true;
			}
		}
		environment.assign(variable, originalValue, originalId);
		return false;
	}

	/**
	 * Gives the variable each value of the source environment, starting from the last binding.
	 */
	private boolean tryValues(Environment source, String variable, Capability search, int first) {
		for (int i = source.size() - 1; i >= 0; i--) {
			Binding candidate = source.get(i);
			search.getEnvironment().assign(variable, candidate.getValue(), candidate.getId());
			if (bindVariables(search, first + 1)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Describes the values that were found, for example <code>x -> bob, y -> alice</code>.
	 */
	String describeBinding(Capability search) {
		return String.join(", ", search.getParameters().stream()
			.map(variable -> variable + " -> " + search.getEnvironment().valueOf(variable))
			.toList());
	}
}
