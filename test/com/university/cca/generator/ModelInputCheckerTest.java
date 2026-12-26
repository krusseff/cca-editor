package com.university.cca.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.university.cca.entities.Ambient;
import com.university.cca.entities.Message;
import com.university.cca.files.csv.AmbientCSVReader;

/**
 * Tests the warnings for ambients and messages from which V3 cannot generate a correct model.
 */
class ModelInputCheckerTest {

	private static final String EXAMPLE_AMBIENTS = "files/csv/ambients.csv";
	private static final String EXAMPLE_MESSAGES = "files/csv/messages.csv";

	private final List<Ambient> ambients = new ArrayList<>(List.of(
		ambient("City", "", true), ambient("A", "City", true), ambient("B", "City", true), ambient("C", "City", true),
		ambient("Inner", "C", true)
	));

	private final Message request = request("A", "B", "q");
	private final Message response = response("B", "A", "q", "r");
	private final Message forward = new Message("B", "C", "A", "null", "f");
	private final Message forwardResponse = response("C", "B", "f", "r");

	@Test
	void completeConversationsHaveNoWarnings() {
		assertWarnings(List.of());
		assertWarnings(List.of(request, response));
		assertWarnings(List.of(response, forward, forwardResponse, request));
		assertWarnings(List.of(request, response, request("A", "B", "q2"), response("B", "A", "q2", "r"),
			request("C", "Inner", "q"), response("Inner", "C", "q", "r")));
	}

	@Test
	void requestForwardedByTwoAmbientsHasNoWarnings() {
		assertWarnings(List.of(request, forward, new Message("C", "Inner", "B", "null", "g"),
			response("Inner", "C", "g", "r"), forwardResponse, response));
	}

	@Test
	void exampleOfTheRepositoryHasNoWarnings() {
		assertEquals(List.of(), ModelInputChecker.check(
			AmbientCSVReader.getAllAmbients(EXAMPLE_AMBIENTS), AmbientCSVReader.getAllMessages(EXAMPLE_MESSAGES)));
	}

	@Test
	void emptyFieldIsReported() {
		assertWarnings(List.of(new Message("A", "B", null, "null", "q")),
			"A message from 'A' to 'B' has an empty field. Each message needs five fields.");
		assertWarnings(List.of(request("A", "B", "")),
			"A message from 'A' to 'B' has an empty field. Each message needs five fields.");
	}

	@Test
	void ambientsWithoutPlaceInTheModelAreReportedOnce() {
		ambients.add(ambient("Off", "City", false));
		ambients.add(ambient("InOff", "Off", true));

		assertWarnings(List.of(request("City", "A", "q"), request("A", "Off", "q"), response("Off", "A", "q", "r"),
				request("InOff", "A", "q"), request("A", "Unknown", "q")),
			"The ambient 'City' has no parent. Its messages are left out of the model.",
			"The ambient 'Off' is not active. Its messages are left out of the model.",
			"The ambient 'InOff' has the parent 'Off', which is not active. Its messages are left out of the model.",
			"The ambient 'Unknown' does not exist. Its messages are left out of the model.");
	}

	@Test
	void repeatedAmbientNameIsReported() {
		ambients.add(ambient("Inner", "B", true));

		assertWarnings(List.of(request, response),
			"There are 2 ambients with the name 'Inner'. The generator uses only the first one to find the parent.");
	}

	@Test
	void messagesBetweenDistantAmbientsAreReported() {
		assertWarnings(List.of(request("A", "Inner", "q")),
			"The message 'q' from 'A' to 'Inner' is left out of the model, because the two ambients are neither "
			+ "siblings nor parent and child. Send it through an ambient between them.");
	}

	@Test
	void messageToTheSameAmbientIsReported() {
		assertWarnings(List.of(request("A", "A", "q")), "The ambient 'A' sends a message to itself: 'q'.");
	}

	@Test
	void requestWithoutResponseIsReported() {
		assertWarnings(List.of(request), "The request 'q' from 'A' to 'B' has no response of its own.");
	}

	@Test
	void responseWithoutRequestIsReported() {
		assertWarnings(List.of(response),
			"The response 'r' from 'B' to 'A' answers the request 'q', which 'A' does not send to 'B'.");
	}

	@Test
	void secondResponseIsReported() {
		assertWarnings(List.of(request, response, response("B", "A", "q", "r2")),
			"The request 'q' from 'A' to 'B' has more than one response: 'r2' is too many.");
	}

	@Test
	void repeatedRequestTextIsReported() {
		assertWarnings(List.of(request, response, request("A", "B", "q"), response("B", "A", "q", "r2")),
			"The requests from 'A' to 'B' need different texts, but a text is repeated: 'q'. The responses can be mixed up.");
	}

	@Test
	void requestTextsThatBecomeEqualAreReported() {
		assertWarnings(List.of(request("A", "B", "a b"), response("B", "A", "a b", "r"),
				request("A", "B", "a-b"), response("B", "A", "a-b", "r2")),
			"The requests 'a b', 'a-b' from 'A' to 'B' have the same text in the program: 'a_b'. "
			+ "Only Latin letters and digits are kept.");
	}

	@Test
	void relayThatReturnsAnotherTextIsReported() {
		assertWarnings(List.of(request, forward, forwardResponse, response("B", "A", "q", "other")),
			"The request 'f' from 'B' to 'C' is forwarded for 'A', but 'B' does not send the response 'r' back to 'A'. "
			+ "It is handled as a separate request.");
	}

	@Test
	void relayThatReturnsTheSameTextTwiceIsReported() {
		assertWarnings(List.of(request, forward, forwardResponse, response,
				request("A", "B", "q2"), response("B", "A", "q2", "r")),
			"The ambient 'B' sends the response 'r' to 'A' more than once. It is not clear which request was forwarded.");
	}

	@Test
	void requestThatIsForwardedTwiceIsReported() {
		assertWarnings(List.of(request, forward, forwardResponse, response,
				new Message("B", "C", "A", "null", "f2"), response("C", "B", "f2", "r")),
			"The request 'q' from 'A' to 'B' is forwarded more than once.");
	}

	@Test
	void requestThatIsForwardedBackIsReported() {
		assertWarnings(List.of(request, new Message("B", "A", "A", "null", "f"), response("A", "B", "f", "r"), response),
			"The request 'f' from 'B' to 'A' is forwarded to 'A', which already takes part in this conversation.");
	}

	@Test
	void circleOfForwardedRequestsIsReported() {
		List<String> warnings = ModelInputChecker.check(ambients, List.of(
			new Message("A", "B", "C", "null", "q1"), response("B", "A", "q1", "r"),
			new Message("B", "C", "A", "null", "q2"), response("C", "B", "q2", "r"),
			new Message("C", "A", "B", "null", "q3"), response("A", "C", "q3", "r")));

		assertEquals(3, warnings.size());
		assertTrue(warnings.stream().allMatch(warning -> warning.contains("already takes part in this conversation")));
	}

	@Test
	void responseWithPassMessageToIsReported() {
		assertWarnings(List.of(request, new Message("B", "A", "C", "q", "r")),
			"The response 'r' from 'B' to 'A' has a value in the field 'Pass The Message To'. It is ignored. "
			+ "The field belongs to the forwarded request.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "send", "true", "code", "null", "Null" })
	void textWithSpecialMeaningIsReported(String text) {
		List<String> warnings = ModelInputChecker.check(ambients, List.of(request("A", "B", text), response("B", "A", text, "r")));

		assertTrue(warnings.contains("The text '" + text + "' has a special meaning and cannot be used in the model."));
	}

	@ParameterizedTest
	@ValueSource(strings = { "00", "9", "Send", "sender", "_" })
	void similarTextsAreAccepted(String text) {
		assertWarnings(List.of(request("A", "B", text), response("B", "A", text, "r")));
	}

	@Test
	void nullIsAcceptedAsResponse() {
		assertWarnings(List.of(request, response("B", "A", "q", "null")));
	}

	@Test
	void textThatIsAnAmbientNameIsReported() {
		assertWarnings(List.of(request, response("B", "A", "q", "B")),
			"The text 'B' is also the name of the ambient 'B' in the program. The model can stop at this message.");
	}

	@Test
	void ambientNamesThatAreNotUsableAreReported() {
		ambients.addAll(List.of(ambient("new", "City", true), ambient("A 1", "City", true), ambient("A-1", "City", true)));

		assertWarnings(List.of(request("A 1", "A-1", "q"), response("A-1", "A 1", "q", "r"),
				request("A", "new", "q"), response("new", "A", "q", "r")),
			"The ambient name 'new' has a special meaning and cannot be used in the model.",
			"The ambients 'A 1', 'A-1' have the same name in the program: 'A_1'. Only Latin letters and digits are kept.");
	}

	private void assertWarnings(List<Message> messages, String... expectedWarnings) {
		assertEquals(Arrays.asList(expectedWarnings), ModelInputChecker.check(ambients, messages));
	}

	private static Message request(String sender, String recipient, String text) {
		return new Message(sender, recipient, "null", "null", text);
	}

	private static Message response(String sender, String recipient, String request, String text) {
		return new Message(sender, recipient, "null", request, text);
	}

	private static Ambient ambient(String name, String parent, boolean isActive) {
		Ambient ambient = new Ambient();
		ambient.setName(name);
		ambient.setParentAmbient(parent);
		ambient.setActiveAmbient(isActive);
		return ambient;
	}
}
