/**
 * The ccaPL interpreter that is integrated into the CCA Editor.
 *
 * <p>It is based on the ccaPL Interpreter 2.0 by François Siewe (De Montfort University).
 * {@link com.university.cca.interpreter.CcaInterpreter} is the only entry point that the
 * rest of the application needs. The work is split into the following packages:</p>
 *
 * <ul>
 *   <li>{@code parser} - reads the ccaPL text and builds the model</li>
 *   <li>{@code model} - ambients, capabilities, abstractions and context expressions</li>
 *   <li>{@code execution} - the reduction rules that execute the model</li>
 *   <li>{@code output} - the execution trace and the display of the model as ccaPL code</li>
 * </ul>
 *
 * <p>This is version 2.1, the Rusev Edition. It is developed further in the CCA Editor, so it differs from {@code lib/ccaPL.jar}:</p>
 *
 * <ul>
 *   <li>A process that continues with an ambient or an abstraction does not stop the execution
 *       with an error when another ambient looks for a partner.</li>
 *   <li>A search that is copied by a replication or by a call finds values for its variables.</li>
 *   <li>A replicated search or restriction, such as <code>!new n P</code>, is copied again only
 *       after the process that it contains continues. Before, it was copied without end.</li>
 *   <li>A call with a continuation accepts an abstraction whose body is an empty block. It keeps
 *       an ambient or an abstraction in the body, and the continuation also follows nested blocks.
 *       A block with parallel components at the end of the body is reported as an error.</li>
 *   <li>The execution stops after 30 seconds, or if the output is longer than 10 million characters.</li>
 * </ul>
 */
package com.university.cca.interpreter;
