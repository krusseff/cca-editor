package com.university.cca.generator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.university.cca.constants.CCAConstants;
import com.university.cca.entities.Ambient;
import com.university.cca.entities.Message;
import com.university.cca.enums.CommunicationType;
import com.university.cca.files.csv.AmbientCSVReader;
import com.university.cca.interpreter.parser.Cca_parserConstants;
import com.university.cca.repositories.AmbientRepository;

/**
 * Checks the ambients and messages before a V3 model is generated from them.
 *
 * V3 generates a model that exchanges exactly the entered messages if the input is well formed:
 * <ul>
 * <li>the messages form complete conversations: each request has one response, and each forwarded
 *     request belongs to a request that the same ambient has received;</li>
 * <li>the ambients of the messages are active, have an active parent and can reach each other;</li>
 * <li>the texts are different where V3 needs them to find the conversations;</li>
 * <li>the names and texts are valid and still different in the generated ccaPL program.</li>
 * </ul>
 * For other input the generation can fail, or the model can lose or mix up messages. The checker
 * does not change the input and does not stop the generation. It only returns warnings.
 *
 * @version 1.0
 */
public final class ModelInputChecker {

	private static final Pattern KEYWORD_IMAGE = Pattern.compile("\"(\\w+)\"");
	private static final Set<String> CCAPL_KEYWORDS = findKeywords();

	private final List<Ambient> allAmbients;
	private final List<Message> messages;
	private final Set<String> warnings = new LinkedHashSet<>();

	/** The response of each request. Requests are compared by identity, because texts can be repeated. */
	private final Map<Message, Message> responses = new IdentityHashMap<>();

	private ModelInputChecker(List<Ambient> allAmbients, List<Message> allMessages) {
		this.allAmbients = allAmbients;
		this.messages = new ArrayList<>(allMessages);
	}

	/**
	 * Checks the ambients and messages that are saved in the CSV files.
	 */
	public static List<String> checkSavedInput() {
		return check(AmbientCSVReader.getAllAmbients(), AmbientCSVReader.getAllMessages());
	}

	/**
	 * Returns one warning for each problem, or an empty list if the input is well formed.
	 */
	public static List<String> check(List<Ambient> allAmbients, List<Message> allMessages) {
		return new ModelInputChecker(allAmbients, allMessages).check();
	}

	private List<String> check() {
		// Messages with a problem here are left out of the later checks
		messages.removeIf(this::isIncomplete);
		checkDuplicateAmbients();
		messages.removeIf(this::isLeftOut);
		messages.removeIf(this::isNotBetweenNeighbors);

		checkNames();
		checkTexts();
		checkRepeatedRequests();
		matchResponses();
		checkForwardedRequests();

		return List.copyOf(warnings);
	}

	// =========================================================================
	// Ambients
	// =========================================================================

	private boolean isIncomplete(Message message) {
		boolean isIncomplete = Stream.of(message.getSenderAmbient(), message.getRecipientAmbient(),
			message.getPassMessageTo(), message.getRespondToMessage(), message.getMessage())
			.anyMatch(field -> field == null || field.isEmpty());

		if (isIncomplete) {
			warnings.add("A message from " + quote(message.getSenderAmbient()) + " to "
				+ quote(message.getRecipientAmbient()) + " has an empty field. Each message needs five fields.");
		}
		return isIncomplete;
	}

	private void checkDuplicateAmbients() {
		findRepeated(allAmbients, Ambient::getName).forEach((name, ambients) ->
			warnings.add("There are " + ambients.size() + " ambients with the name " + quote(name)
				+ ". The generator uses only the first one to find the parent."));
	}

	/** The generator leaves out messages of these ambients. */
	private boolean isLeftOut(Message message) {
		boolean isSenderLeftOut = isLeftOut(message.getSenderAmbient());
		boolean isRecipientLeftOut = isLeftOut(message.getRecipientAmbient());

		return isSenderLeftOut || isRecipientLeftOut;
	}

	private boolean isLeftOut(String name) {
		List<String> activeNames = AmbientRepository.extractActiveNames(allAmbients);
		String parent = AmbientRepository.findParentName(allAmbients, name);
		String reason;

		if (allAmbients.stream().noneMatch(ambient -> name.equals(ambient.getName()))) {
			reason = "does not exist";
		} else if (!activeNames.contains(name)) {
			reason = "is not active";
		} else if (allAmbients.stream().noneMatch(ambient -> ambient.getName().equals(parent))) {
			reason = "has no parent";
		} else if (!activeNames.contains(parent)) {
			reason = "has the parent " + quote(parent) + ", which is not active";
		} else {
			return false;
		}

		warnings.add("The ambient " + quote(name) + " " + reason + ". Its messages are left out of the model.");
		return true;
	}

	private boolean isNotBetweenNeighbors(Message message) {
		CommunicationType type = GeneratorUtil.detectCommunicationType(
			message.getSenderAmbient(), message.getRecipientAmbient(), allAmbients
		);

		if (type == CommunicationType.LOCAL) {
			warnings.add("The ambient " + quote(message.getSenderAmbient())
				+ " sends a message to itself: " + quote(message.getMessage()) + ".");
		} else if (type == CommunicationType.UNSUPPORTED) {
			warnings.add("The message " + describe(message) + " is left out of the model, because the two ambients "
				+ "are neither siblings nor parent and child. Send it through an ambient between them.");
		}
		return type == CommunicationType.LOCAL || type == CommunicationType.UNSUPPORTED;
	}

	// =========================================================================
	// Names and texts in the ccaPL program
	// =========================================================================

	private void checkNames() {
		Set<String> names = findAmbientsInModel();

		for (String name : names) {
			if (isInvalidInProgram(name) || isNullWord(name)) {
				warnings.add("The ambient name " + quote(name) + " has a special meaning and cannot be used in the model.");
			}
		}
		findRepeated(names, GeneratorUtil::replaceUnsupportedChars).forEach((programName, equalNames) ->
			warnings.add("The ambients " + quoteAll(equalNames) + " have the same name in the program: "
				+ quote(programName) + ". Only Latin letters and digits are kept."));
	}

	private void checkTexts() {
		Map<String, String> namesInProgram = new LinkedHashMap<>();
		findAmbientsInModel().forEach(name -> namesInProgram.put(GeneratorUtil.replaceUnsupportedChars(name), name));

		for (Message message : messages) {
			String text = message.getMessage();
			String ambient = namesInProgram.get(GeneratorUtil.replaceUnsupportedChars(text));

			if (isInvalidInProgram(text) || (isRequest(message) && isNullWord(text))) {
				warnings.add("The text " + quote(text) + " has a special meaning and cannot be used in the model.");
			}
			if (ambient != null) {
				warnings.add("The text " + quote(text) + " is also the name of the ambient " + quote(ambient)
					+ " in the program. The model can stop at this message.");
			}
		}
	}

	private Set<String> findAmbientsInModel() {
		return messages.stream()
			.flatMap(message -> Stream.of(message.getSenderAmbient(), message.getRecipientAmbient()))
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	private static boolean isInvalidInProgram(String nameOrText) {
		return CCAPL_KEYWORDS.contains(GeneratorUtil.replaceUnsupportedChars(nameOrText));
	}

	private static boolean isNullWord(String nameOrText) {
		return nameOrText.equalsIgnoreCase(CCAConstants.MSG_RESPOND_TO_NULL);
	}

	/** The words of the ccaPL grammar, including 0, which are not accepted as names. */
	private static Set<String> findKeywords() {
		return Stream.of(Cca_parserConstants.tokenImage)
			.map(KEYWORD_IMAGE::matcher)
			.filter(Matcher::matches)
			.map(matcher -> matcher.group(1))
			.collect(Collectors.toUnmodifiableSet());
	}

	// =========================================================================
	// Conversations
	// =========================================================================

	/**
	 * Two requests of an ambient to the same ambient need different texts, also in the program.
	 */
	private void checkRepeatedRequests() {
		List<Message> requests = messages.stream().filter(ModelInputChecker::isRequest).toList();

		findRepeated(requests, request -> List.of(request.getSenderAmbient(), request.getRecipientAmbient(),
			GeneratorUtil.replaceUnsupportedChars(request.getMessage()))).values().forEach(this::warnAboutEqualRequests);
	}

	private void warnAboutEqualRequests(List<Message> requests) {
		Message first = requests.get(0);
		Set<String> texts = requests.stream().map(Message::getMessage).collect(Collectors.toCollection(LinkedHashSet::new));
		String ambients = quote(first.getSenderAmbient()) + " to " + quote(first.getRecipientAmbient());

		if (texts.size() < requests.size()) {
			warnings.add("The requests from " + ambients + " need different texts, but a text is repeated: "
				+ quoteAll(texts) + ". The responses can be mixed up.");
		} else {
			warnings.add("The requests " + quoteAll(texts) + " from " + ambients + " have the same text in the program: "
				+ quote(GeneratorUtil.replaceUnsupportedChars(first.getMessage())) + ". Only Latin letters and digits are kept.");
		}
	}

	/**
	 * Finds the response of each request.
	 */
	private void matchResponses() {
		for (Message response : messages) {
			if (isRequest(response)) {
				continue;
			}
			if (!hasNoForwarding(response)) {
				warnings.add("The response " + describe(response) + " has a value in the field 'Pass The Message To'. "
					+ "It is ignored. The field belongs to the forwarded request.");
			}

			List<Message> requests = messages.stream().filter(request -> isResponseTo(response, request)).toList();
			Message openRequest = requests.stream().filter(request -> !responses.containsKey(request)).findFirst().orElse(null);

			if (openRequest != null) {
				responses.put(openRequest, response);
			} else if (requests.isEmpty()) {
				warnings.add("The response " + describe(response) + " answers the request "
					+ quote(response.getRespondToMessage()) + ", which " + quote(response.getRecipientAmbient())
					+ " does not send to " + quote(response.getSenderAmbient()) + ".");
			} else {
				warnings.add("The request " + describe(requests.get(0)) + " has more than one response: "
					+ quote(response.getMessage()) + " is too many.");
			}
		}

		messages.stream().filter(ModelInputChecker::isRequest).filter(request -> !responses.containsKey(request))
			.forEach(request -> warnings.add("The request " + describe(request) + " has no response of its own."));
	}

	/**
	 * A forwarded request belongs to a request that the relay has received. The relay sends the
	 * response that it gets back to the ambient of that request, with the same text.
	 */
	private void checkForwardedRequests() {
		Map<Message, Message> requestsByResponse = new IdentityHashMap<>();
		responses.forEach((request, response) -> requestsByResponse.put(response, request));

		Map<Message, Message> originalRequests = new IdentityHashMap<>();
		Set<Message> forwardedRequests = Collections.newSetFromMap(new IdentityHashMap<>());

		for (Message forward : messages) {
			Message response = responses.get(forward);
			if (hasNoForwarding(forward) || response == null) {
				continue;
			}

			List<Message> returned = findReturnedResponses(forward, response);
			if (returned.isEmpty()) {
				warnings.add("The request " + describe(forward) + " is forwarded for " + quote(forward.getPassMessageTo())
					+ ", but " + quote(forward.getSenderAmbient()) + " does not send the response "
					+ quote(response.getMessage()) + " back to " + quote(forward.getPassMessageTo())
					+ ". It is handled as a separate request.");
				continue;
			}
			if (returned.size() > 1) {
				warnings.add("The ambient " + quote(forward.getSenderAmbient()) + " sends the response "
					+ quote(response.getMessage()) + " to " + quote(forward.getPassMessageTo())
					+ " more than once. It is not clear which request was forwarded.");
				continue;
			}

			Message original = requestsByResponse.get(returned.get(0));
			if (original != null && !forwardedRequests.add(original)) {
				warnings.add("The request " + describe(original) + " is forwarded more than once.");
			} else if (original != null) {
				originalRequests.put(forward, original);
			}
		}

		originalRequests.keySet().stream().filter(forward -> isReturningToSameAmbient(forward, originalRequests))
			.forEach(forward -> warnings.add("The request " + describe(forward) + " is forwarded to "
				+ quote(forward.getRecipientAmbient()) + ", which already takes part in this conversation."));
	}

	/** The responses of the relay that can belong to the forwarded request. Texts are compared as in the program. */
	private List<Message> findReturnedResponses(Message forward, Message response) {
		String text = GeneratorUtil.replaceUnsupportedChars(response.getMessage());
		List<Message> returned = messages.stream()
			.filter(message -> !isRequest(message))
			.filter(message -> message.getSenderAmbient().equals(forward.getSenderAmbient()))
			.filter(message -> message.getRecipientAmbient().equals(forward.getPassMessageTo()))
			.filter(message -> GeneratorUtil.replaceUnsupportedChars(message.getMessage()).equals(text))
			.toList();

		boolean isSameText = returned.stream().anyMatch(message -> message.getMessage().equals(response.getMessage()));
		return isSameText ? returned : Collections.emptyList();
	}

	private static boolean isReturningToSameAmbient(Message forward, Map<Message, Message> originalRequests) {
		Set<Message> visited = Collections.newSetFromMap(new IdentityHashMap<>());
		Message request = originalRequests.get(forward);

		while (request != null && visited.add(request)) {
			if (request.getSenderAmbient().equals(forward.getRecipientAmbient())) {
				return true;
			}
			request = originalRequests.get(request);
		}
		return false;
	}

	private static boolean isRequest(Message message) {
		return isNullWord(message.getRespondToMessage());
	}

	private static boolean hasNoForwarding(Message message) {
		return message.getPassMessageTo().equalsIgnoreCase(CCAConstants.PASS_MESSAGE_TO_NULL);
	}

	private static boolean isResponseTo(Message response, Message request) {
		return isRequest(request)
			&& request.getSenderAmbient().equals(response.getRecipientAmbient())
			&& request.getRecipientAmbient().equals(response.getSenderAmbient())
			&& request.getMessage().equals(response.getRespondToMessage());
	}

	// =========================================================================
	// Helpers
	// =========================================================================

	/** Groups the items by the key and returns only the groups with more than one item. */
	private static <T, K> Map<K, List<T>> findRepeated(Collection<T> items, Function<T, K> key) {
		Map<K, List<T>> groups = items.stream()
			.collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.toList()));
		groups.values().removeIf(group -> group.size() == 1);
		return groups;
	}

	private static String describe(Message message) {
		return quote(message.getMessage()) + " from " + quote(message.getSenderAmbient())
			+ " to " + quote(message.getRecipientAmbient());
	}

	private static String quoteAll(Collection<String> values) {
		return values.stream().map(ModelInputChecker::quote).collect(Collectors.joining(", "));
	}

	private static String quote(String value) {
		return "'" + value + "'";
	}
}
