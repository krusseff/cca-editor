package com.university.cca.interpreter.output;

import java.util.List;
import java.util.stream.Collectors;

import com.university.cca.interpreter.model.Abstraction;
import com.university.cca.interpreter.model.Ambient;
import com.university.cca.interpreter.model.Body;
import com.university.cca.interpreter.model.Capability;
import com.university.cca.interpreter.model.CapabilityKind;
import com.university.cca.interpreter.model.ContextExpression;
import com.university.cca.interpreter.model.Definition;
import com.university.cca.interpreter.model.Direction;
import com.university.cca.interpreter.model.Environment;
import com.university.cca.interpreter.model.Program;
import com.university.cca.interpreter.model.Term;

/**
 * Prints a program, or a part of it, as ccaPL code with the current values of the names.
 */
public class TermPrinter {

	private static final String INDENT = "   ";
	private static final String NIL = "0";

	private final Program program;
	private final CcaOutput output;

	public TermPrinter(Program program, CcaOutput output) {
		this.program = program;
		this.output = output;
	}

	/**
	 * Prints the declarations and the current state of all ambients.
	 */
	public void printProgram() {
		Body body = program.getRoot().getBody();
		body.normalise();

		output.print(" \n");
		if (program.hasDeclarations()) {
			output.print(" BEGIN_DECLS\n\n");
			for (Definition definition : program.getDefinitions()) {
				printDefinition(definition, 1);
				output.print(" \n");
			}
			output.print("\n END_DECLS\n");
		}
		output.print(" \n");
		printBody(body, body.isCompound() ? 1 : 0);
		output.print(" \n\n");
	}

	private void printDefinition(Definition definition, int indent) {
		output.print(indent(indent) + "def " + definition.name()
			+ "(" + String.join(",", definition.parameters()) + ") = {");
		printExpression(definition.expression());
		output.print("}");
	}

	private void printAmbient(Ambient ambient, int indent) {
		Body body = ambient.getBody();
		body.normalise();
		output.print(indent(indent));
		printAmbientContent(ambient, indent + 1, indent);
	}

	/**
	 * Prints the name and the body of an ambient, on several lines if the body is compound.
	 */
	private void printAmbientContent(Ambient ambient, int bodyIndent, int closingIndent) {
		Body body = ambient.getBody();
		output.print(ambient.getCurrentName() + "[ ");
		if (body.isCompound()) {
			output.print("\n");
			printBody(body, bodyIndent);
			output.print("\n" + indent(closingIndent) + "]");
		} else {
			printBody(body, 0);
			output.print(" ]");
		}
	}

	private void printAbstraction(Abstraction abstraction, int bodyIndent) {
		Environment environment = abstraction.environment();
		output.print("proc " + environment.valueOf(abstraction.name())
			+ "(" + valuesOf(abstraction.parameters(), environment) + ") ");
		printBody(abstraction.body(), bodyIndent);
	}

	private void printBody(Body body, int indent) {
		body.normalise();
		if (body.isEmpty()) {
			output.print(indent(indent) + NIL);
			return;
		}

		List<Ambient> children = body.getChildren();
		List<Abstraction> abstractions = body.getAbstractions();
		List<List<Term>> processes = body.getProcesses();
		String lineSeparator = "\n" + indent(indent) + "| \n";
		String processSeparator = "\n" + indent(indent) + "|  ";

		for (int i = 0; i < children.size(); i++) {
			printAmbient(children.get(i), indent + 1);
			if (i < children.size() - 1) {
				output.print(lineSeparator);
			}
		}
		if (!children.isEmpty() && !abstractions.isEmpty()) {
			output.print(lineSeparator);
		}
		for (int i = 0; i < abstractions.size(); i++) {
			output.print(indent(indent + 1));
			printAbstraction(abstractions.get(i), indent);
			if (i < abstractions.size() - 1) {
				output.print(lineSeparator);
			}
		}
		if ((!children.isEmpty() || !abstractions.isEmpty()) && !processes.isEmpty()) {
			output.print(processSeparator);
		}
		for (int i = 0; i < processes.size(); i++) {
			boolean startsLine = i == 0 && children.isEmpty() && abstractions.isEmpty() && processes.size() > 1;
			printProcess(processes.get(i), indent, startsLine);
			if (i < processes.size() - 1) {
				output.print(processSeparator);
			}
		}
	}

	/**
	 * Prints a sequential process.
	 *
	 * @param startsLine whether the process is the first of several lines and has to be indented
	 */
	private void printProcess(List<Term> process, int indent, boolean startsLine) {
		for (int j = 0; j < process.size(); j++) {
			int nestedIndent = indent + j + 2;
			switch (process.get(j)) {
				case Ambient ambient -> printAmbientContent(ambient, nestedIndent, nestedIndent - 1);
				case Abstraction abstraction -> printAbstraction(abstraction, nestedIndent);
				case Capability capability -> {
					if (startsLine && j == 0 && isPrintedOnOneLine(capability)) {
						output.print(indent(indent + 1));
					}
					printNestedCapability(capability, nestedIndent);
				}
			}
		}
		if (!process.isEmpty() && process.getLast() instanceof Capability last && !last.getKind().hasOwnProcess()) {
			output.print(NIL);
		}
	}

	private static boolean isPrintedOnOneLine(Capability capability) {
		return switch (capability.getKind()) {
			case BLOCK -> false;
			case REPLICATION -> !capability.getProcess().isCompound();
			default -> true;
		};
	}

	private void printNestedCapability(Capability capability, int nestedIndent) {
		CapabilityKind kind = capability.getKind();
		if (kind == CapabilityKind.BLOCK && capability.getProcess().isCompound()) {
			output.print("{\n");
			printCapability(capability, nestedIndent);
			output.print("\n" + indent(nestedIndent - 1) + "}");
		} else if (kind == CapabilityKind.BLOCK) {
			output.print("{ ");
			printCapability(capability, 0);
			output.print(" }");
		} else if (kind == CapabilityKind.REPLICATION && capability.getProcess().isCompound()) {
			printCapability(capability, nestedIndent);
		} else {
			printCapability(capability, 0);
		}
	}

	private void printCapability(Capability capability, int indent) {
		CapabilityKind kind = capability.getKind();
		if (capability.getCondition() != null && kind != CapabilityKind.SEARCH) {
			output.print("< ");
			printExpression(capability.getCondition());
			output.print(" > ");
		}
		switch (kind) {
			case SEARCH -> {
				output.print("find " + valuesOf(capability.getParameters(), capability.getEnvironment()) + " : ");
				printExpression(capability.getCondition());
				output.print(" for ");
				printBody(capability.getProcess(), 0);
			}
			case RESTRICTION -> {
				output.print("new " + capability.getCurrentName() + " ");
				printBody(capability.getProcess(), 0);
			}
			case REPLICATION -> {
				output.print("! ");
				printBody(capability.getProcess(), indent + 3);
			}
			case BLOCK -> printBody(capability.getProcess(), indent);
			case CALL -> printCall(capability);
			case RECEIVE -> printCommunication(capability, "recv");
			case SEND -> printCommunication(capability, "send");
			case DELETE -> output.print("del " + capability.getCurrentName() + ".");
			case ENTER -> output.print("in " + capability.getCurrentName() + ".");
			case EXIT -> output.print("out.");
			default -> throw new IllegalStateException("Unexpected capability: " + kind);
		}
	}

	private void printCommunication(Capability capability, String keyword) {
		output.print(prefixOf(capability) + keyword
			+ "(" + valuesOf(capability.getParameters(), capability.getEnvironment()) + ").");
	}

	/**
	 * Prints a call. As in the original interpreter, a local call and a call to any sibling show
	 * the name as it is written in the program, and the latter also shows its arguments that way.
	 */
	private void printCall(Capability call) {
		boolean isLocal = call.getDirection() == Direction.LOCAL;
		boolean isAnySibling = call.getDirection() == Direction.SIBLING && !call.hasLocation();
		String name = isLocal || isAnySibling ? call.getName() : call.getCurrentName();
		String arguments = isAnySibling
			? String.join(",", call.getParameters())
			: valuesOf(call.getParameters(), call.getEnvironment());
		output.print(prefixOf(call) + name + "(" + arguments + ").");
	}

	private static String prefixOf(Capability capability) {
		String location = capability.hasLocation()
			? capability.getEnvironment().valueOf(capability.getLocation())
			: "";
		return location + capability.getDirection().getSymbol();
	}

	private void printExpression(ContextExpression expression) {
		switch (expression) {
			case ContextExpression.Parallel parallel -> {
				List<ContextExpression> components = parallel.components();
				for (int i = 0; i < components.size(); i++) {
					printExpression(components.get(i));
					if (i < components.size() - 1) {
						output.print(" | ");
					}
				}
			}
			case ContextExpression.And and -> {
				printOperand("", and.left());
				printOperand(" and ", and.right());
			}
			case ContextExpression.Or or -> {
				printOperand("", or.left());
				printOperand(" or ", or.right());
			}
			case ContextExpression.Not not -> printOperand(" not ", not.operand());
			case ContextExpression.Next next -> printOperand(" next ", next.operand());
			case ContextExpression.Somewhere somewhere -> printOperand(" somewhere ", somewhere.operand());
			case ContextExpression.True ignored -> output.print("true");
			case ContextExpression.False ignored -> output.print("false");
			case ContextExpression.Hole ignored -> output.print("this");
			case ContextExpression.Located located -> {
				output.print(located.environment().valueOf(located.name()) + "[ ");
				printExpression(located.content());
				output.print(" ]");
			}
			case ContextExpression.NameMatch match -> output.print(
				match.environment().valueOf(match.left()) + "=" + match.environment().valueOf(match.right()));
			case ContextExpression.DefinitionCall call -> output.print(
				call.environment().valueOf(call.name()) + "(" + valuesOf(call.arguments(), call.environment()) + ")");
		}
	}

	private void printOperand(String operator, ContextExpression operand) {
		output.print(operator + "(");
		printExpression(operand);
		output.print(")");
	}

	private static String valuesOf(List<String> names, Environment environment) {
		return names.stream().map(environment::valueOf).collect(Collectors.joining(","));
	}

	private static String indent(int level) {
		return INDENT.repeat(level);
	}
}
