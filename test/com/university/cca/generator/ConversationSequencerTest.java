package com.university.cca.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.university.cca.entities.Ambient;
import com.university.cca.entities.Message;

/**
 * Tests which conversations are put in one sequence, and in which order.
 */
class ConversationSequencerTest {

	private static final List<Ambient> AMBIENTS = List.of(
		ambient("City", ""), ambient("A", "City"), ambient("B", "City"), ambient("C", "City"), ambient("D", "City"),
		ambient("Inner", "D")
	);

	private final Message question = new Message("A", "B", "null", "null", "q");
	private final Message forward = new Message("B", "C", "A", "null", "f");
	private final Message forwardAnswer = new Message("C", "B", "null", "f", "r");
	private final Message answer = new Message("B", "A", "null", "q", "r");
	private final Message ownQuestion = new Message("B", "C", "null", "null", "own");
	private final Message ownAnswer = new Message("C", "B", "null", "own", "r2");

	@Test
	void severalQuestionsWithoutForwardingAreSequenced() {
		Message second = new Message("B", "C", "null", "null", "own2");
		Message secondAnswer = new Message("C", "B", "null", "own2", "r3");

		assertSequences(List.of(List.of(ownQuestion, ownAnswer, second, secondAnswer)),
			List.of(ownQuestion, second, secondAnswer, ownAnswer));
	}

	@Test
	void questionsInOppositeDirectionsStayParallel() {
		assertSequences(List.of(), List.of(
			ownQuestion, ownAnswer, new Message("C", "B", "null", "null", "back"), new Message("B", "C", "null", "back", "r3")));
	}

	@Test
	void oneForwardedQuestionStaysParallel() {
		assertSequences(List.of(), List.of(question, forward, forwardAnswer, answer));
	}

	@Test
	void forwardedAndOwnQuestionToSameAmbientAreSequenced() {
		assertSequences(List.of(List.of(ownQuestion, ownAnswer, question, forward, forwardAnswer, answer)),
			List.of(ownQuestion, question, forward, answer, forwardAnswer, ownAnswer));
	}

	@Test
	void conversationWithSharedPairJoinsTheSequenceAndOthersStayParallel() {
		Message second = new Message("A", "B", "null", "null", "q2");
		Message secondAnswer = new Message("B", "A", "null", "q2", "r4");
		Message other = new Message("D", "A", "null", "null", "other");
		Message otherAnswer = new Message("A", "D", "null", "other", "r5");

		assertSequences(
			List.of(List.of(question, forward, forwardAnswer, answer, ownQuestion, ownAnswer, second, secondAnswer)),
			List.of(question, forward, forwardAnswer, answer, ownQuestion, ownAnswer, other, otherAnswer, second,
				secondAnswer));
	}

	@Test
	void questionsWithTheSameTextGetDifferentAnswers() {
		Message sameQuestion = new Message("B", "C", "null", "null", "own");
		Message secondAnswer = new Message("C", "B", "null", "own", "r3");

		assertSequences(
			List.of(List.of(question, forward, forwardAnswer, answer, ownQuestion, ownAnswer, sameQuestion, secondAnswer)),
			List.of(question, forward, forwardAnswer, answer, ownQuestion, sameQuestion, ownAnswer, secondAnswer));
	}

	@Test
	void unansweredQuestionGivesNoSequence() {
		assertSequences(List.of(), List.of(question, forward, forwardAnswer, answer, ownQuestion));
	}

	@Test
	void ambientsThatCannotCommunicateDoNotChangeOtherSequences() {
		assertSequences(List.of(List.of(question, forward, forwardAnswer, answer, ownQuestion, ownAnswer)),
			List.of(question, forward, forwardAnswer, answer, ownQuestion, ownAnswer,
				new Message("Inner", "A", "null", "null", "far"), new Message("A", "Inner", "null", "far", "r6")));
	}

	@Test
	void forwardedQuestionsInACircleGiveNoSequence() {
		// Both answers of B to A have the same text, so the forwarded question f3 is taken for the first one
		Message secondForward = new Message("C", "A", "B", "null", "f2");
		Message thirdForward = new Message("A", "B", "C", "null", "f3");

		assertSequences(List.of(), List.of(thirdForward, question, forward, secondForward,
			new Message("B", "A", "null", "f3", "r"), new Message("A", "C", "null", "f2", "r"), forwardAnswer, answer));
	}

	@Test
	void sameQuestionForwardedToTwoAmbientsGivesNoSequence() {
		Message secondForward = new Message("B", "C", "A", "null", "f2");
		Message secondForwardAnswer = new Message("C", "B", "null", "f2", "r");
		Message repeatedAnswer = new Message("B", "A", "null", "q", "r");

		List<Message> messages = List.of(question, forward, forwardAnswer, answer, secondForward, secondForwardAnswer,
			repeatedAnswer);

		assertTrue(ConversationSequencer.findSequences(messages, AMBIENTS).isEmpty());
	}

	private static void assertSequences(List<List<Message>> expected, List<Message> messages) {
		assertEquals(expected, ConversationSequencer.findSequences(messages, AMBIENTS));
	}

	private static Ambient ambient(String name, String parent) {
		Ambient ambient = new Ambient();
		ambient.setName(name);
		ambient.setParentAmbient(parent);
		ambient.setActiveAmbient(true);
		return ambient;
	}
}
