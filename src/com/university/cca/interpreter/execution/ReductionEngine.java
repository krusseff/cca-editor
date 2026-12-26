package com.university.cca.interpreter.execution;

import java.util.List;
import java.util.Optional;

import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.model.ReplicationLock;
import com.university.cca.interpreter.model.Term;
import com.university.cca.interpreter.output.CcaOutput;
import com.university.cca.interpreter.output.TermPrinter;

/**
 * Executes a ccaPL program step by step until no capability can be executed,
 * and writes each step to the output.
 *
 * <p>The order in which the ambients and their processes are tried is part of the
 * behaviour, because it decides which of several possible traces is produced.</p>
 */
public class ReductionEngine {

	private final Program program;
	private final CcaOutput output;
	private final ExecutionLimit limit;
	private final TermPrinter printer;
	private final TermCopier copier;
	private final ContextExpressionEvaluator evaluator;
	private final VariableSearch search;
	private final CommunicationRule communication;
	private final AbstractionCallRule abstractionCall;
	private final MobilityRule mobility;

	public ReductionEngine(Program program, CcaOutput output) {
		this(program, output, ExecutionLimit.createDefault());
	}

	public ReductionEngine(Program program, CcaOutput output, ExecutionLimit limit) {
		this.program = program;
		this.output = output;
		this.limit = limit;
		this.printer = new TermPrinter(program, output);
		this.copier = new TermCopier(program.getIds());
		this.evaluator = new ContextExpressionEvaluator(program);
		this.search = new VariableSearch(program, evaluator, () -> limit.check(output));
		this.communication = new CommunicationRule(evaluator);
		this.abstractionCall = new AbstractionCallRule(copier, output);
		this.mobility = new MobilityRule();
	}

	/**
	 * Executes the program until no step is possible.
	 *
	 * @throws ExecutionLimitException if the program does not end within the limit
	 */
	public void run() {
		Ambient root = program.getRoot();
		while (reduce(root)) {
			root.getBody().normalise();
		}
	}

	/**
	 * Executes all possible steps of the ambient, or else of the first child ambient that can make a step.
	 *
	 * @return whether at least one step was executed
	 */
	private boolean reduce(Ambient ambient) {
		boolean reduced = false;
		Optional<String> step = executeStep(ambient);
		while (step.isPresent()) {
			ambient.getBody().normalise();
			trace("--->  {" + step.get() + "}");
			reduced = true;
			step = executeStep(ambient);
		}

		List<Ambient> children = ambient.getBody().getChildren();
		for (int i = 0; i < children.size() && !reduced; i++) {
			reduced = reduce(children.get(i));
		}
		return reduced;
	}

	/**
	 * Executes the first capability of the ambient that can be executed.
	 *
	 * <p>Searches, restrictions and replications only change the structure of the ambient,
	 * so after one of them the method starts again with the first process.</p>
	 *
	 * @return the description of the step, or empty if no capability can be executed
	 */
	private Optional<String> executeStep(Ambient ambient) {
		Body body = ambient.getBody();
		body.normalise();

		int i = 0;
		while (i < body.getProcesses().size()) {
			limit.check(output);
			List<Term> process = body.getProcesses().get(i);
			Capability capability = (Capability) process.get(0);

			if (capability.getKind() != CapabilityKind.SEARCH && !evaluator.isEnabled(capability)) {
				i++;
				continue;
			}
			if (restructure(ambient, process, capability)) {
				body.normalise();
				i = 0;
				continue;
			}
			Optional<String> step = applyRule(ambient, i, capability);
			if (step.isPresent()) {
				return step;
			}
			i++;
		}
		return Optional.empty();
	}

	/**
	 * Executes a search, a restriction or a replication.
	 *
	 * @return whether the structure of the process changed
	 */
	private boolean restructure(Ambient ambient, List<Term> process, Capability capability) {
		switch (capability.getKind()) {
			case SEARCH:
				if (!search.bindVariables(capability)) {
					return false;
				}
				finishSearch(ambient.getBody(), process, capability);
				return true;
			case RESTRICTION:
				rename(ambient.getBody(), process, capability);
				return true;
			case REPLICATION:
				if (capability.getLock().isClosed()) {
					return false;
				}
				replicate(ambient, capability);
				return true;
			default:
				return false;
		}
	}

	private Optional<String> applyRule(Ambient ambient, int index, Capability capability) {
		List<Term> process = ambient.getBody().getProcesses().get(index);
		return switch (capability.getKind()) {
			case CALL -> abstractionCall.apply(ambient, process);
			case SEND, RECEIVE -> communication.apply(ambient, index);
			case ENTER -> mobility.enter(ambient, process);
			case EXIT -> mobility.exit(ambient, process);
			case DELETE -> mobility.delete(ambient, process);
			case SEARCH, RESTRICTION, REPLICATION, BLOCK -> Optional.empty();
		};
	}

	/**
	 * Replaces a capability with the process that it contains.
	 *
	 * <p>If the capability belongs to a copy that a replication made, the next copy has to wait until
	 * the contained process continues. Otherwise <code>!new n P</code> would make copies without end.</p>
	 */
	private static void unfold(Body body, List<Term> process, Capability capability) {
		if (capability.getLock() != null) {
			capability.getProcess().applyLock(capability.getLock());
		}
		body.merge(capability.getProcess());
		process.remove(0);
		body.normalise();
	}

	private void finishSearch(Body body, List<Term> process, Capability capability) {
		String binding = search.describeBinding(capability);
		unfold(body, process, capability);
		trace("--->  {binding: " + binding + "}");
	}

	/**
	 * Gives a restricted name a unique value.
	 */
	private void rename(Body body, List<Term> process, Capability restriction) {
		Environment environment = restriction.getEnvironment();
		String name = restriction.getName();
		int id = environment.idOf(name);
		environment.assign(name, environment.valueOf(name) + "$" + id, id);
		unfold(body, process, restriction);
		traceCongruence("renaming of a restricted name: " + name + " to " + environment.valueOf(name));
	}

	/**
	 * Adds a copy of the replicated process, and closes the lock until a capability of the copy is executed.
	 */
	private void replicate(Ambient ambient, Capability replication) {
		Body copy = copier.copy(replication.getProcess(), ambient, replication.getEnvironment());
		ReplicationLock lock = new ReplicationLock(true);
		replication.setLock(lock);
		copy.applyLock(lock);
		ambient.getBody().merge(copy);
		if (program.isCongruenceDisplayed()) {
			ambient.getBody().normalise();
			traceCongruence("replication");
		}
	}

	private void traceCongruence(String description) {
		if (program.isCongruenceDisplayed()) {
			trace("<--->  {" + description + "}");
		}
	}

	private void trace(String line) {
		output.print(line + "\n");
		if (program.isCodeDisplayed()) {
			printer.printProgram();
		}
	}
}
