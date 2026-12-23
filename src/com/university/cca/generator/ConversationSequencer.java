package com.university.cca.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.university.cca.constants.CCAConstants;
import com.university.cca.entities.Ambient;
import com.university.cca.entities.Message;
import com.university.cca.enums.CommunicationType;
import com.university.cca.generator.CCAGeneratorV3.ForwardingChain;

/**
 * Finds the conversations that must run one after another in the V3 model.
 *
 * A conversation is a question with its answer, including all messages exchanged when the
 * question is forwarded. Normally the conversations run in parallel. That is not safe if an
 * ambient forwards a question to another ambient and also has a second question for it: the
 * parameter of recv is a variable in ccaPL, so recv(q1) accepts q2 as well, and nobody knows
 * which question is sent first. The answers could then be swapped.
 *
 * Such conversations are put in one sequence, together with all conversations in which the same
 * ambient asks the same other ambient. Every ambient performs its part of the sequence in the
 * same order, so each recv can only get the message it is meant for, and no ambient waits for a
 * message that comes later in the sequence.
 *
 * @version 1.0
 */
final class ConversationSequencer {

	/** The ambient that asks and the ambient that is asked. */
	private record Pair(String asking, String asked) {

		static Pair of(Message question) {
			return new Pair(question.getSenderAmbient(), question.getRecipientAmbient());
		}
	}

	private final List<Message> allMessages;
	private final List<Ambient> allAmbients;
	private final Map<Message, ForwardingChain> chainsByRequest = new IdentityHashMap<>();
	private final Set<Message> forwards = newIdentitySet();
	private final Set<Message> usedAnswers = newIdentitySet();

	private ConversationSequencer(List<Message> allMessages, List<Ambient> allAmbients) {
		this.allMessages = allMessages;
		this.allAmbients = allAmbients;
	}

	/**
	 * Returns the sequences of messages, each in the order in which the messages are exchanged.
	 * The list is empty if all conversations can safely run in parallel.
	 */
	static List<List<Message>> findSequences(List<Message> allMessages, List<Ambient> allAmbients) {
		return new ConversationSequencer(allMessages, allAmbients).findSequences();
	}

	private List<List<Message>> findSequences() {
		Set<Pair> unsafePairs = findUnsafePairs();
		if (unsafePairs.isEmpty()) {
			return Collections.emptyList();
		}

		collectForwardingChains();

		List<List<Message>> conversations = new ArrayList<>();
		Set<Message> completeMessages = newIdentitySet();
		for (Message message : allMessages) {
			if (isQuestion(message) && !forwards.contains(message)) {
				List<Message> conversation = new ArrayList<>();
				if (addConversation(message, conversation)) {
					conversations.add(conversation);
					completeMessages.addAll(conversation);
				}
			}
		}

		// The order is not clear for these questions, so nothing they share a pair with is changed
		Set<Pair> unclearPairs = findPairs(allMessages.stream().filter(m -> !completeMessages.contains(m)).toList());

		return groupByPairs(conversations).stream()
			.filter(sequence -> !Collections.disjoint(findPairs(sequence), unsafePairs))
			.filter(sequence -> Collections.disjoint(findPairs(sequence), unclearPairs))
			.toList();
	}

	/**
	 * Finds the pairs with several questions of which at least one is a forwarded question.
	 */
	private Set<Pair> findUnsafePairs() {
		Map<Pair, List<Message>> questionsByPair = new LinkedHashMap<>();
		for (Message message : allMessages) {
			if (isQuestion(message)) {
				questionsByPair.computeIfAbsent(Pair.of(message), k -> new ArrayList<>()).add(message);
			}
		}

		Set<Pair> unsafePairs = new LinkedHashSet<>();
		questionsByPair.forEach((pair, questions) -> {
			if (questions.size() > 1
					&& questions.stream().anyMatch(q -> GeneratorUtil.isForwarder(pair.asking(), q))) {
				unsafePairs.add(pair);
			}
		});

		return unsafePairs;
	}

	/**
	 * Collects the forwarding chains of all ambients. If a question is forwarded twice, only the
	 * first chain belongs to it, and the second forwarded question is not part of a conversation.
	 */
	private void collectForwardingChains() {
		Set<String> senders = new LinkedHashSet<>();
		allMessages.forEach(message -> senders.add(message.getSenderAmbient()));

		for (String sender : senders) {
			for (ForwardingChain chain : CCAGeneratorV3.findForwardingChains(sender, allMessages)) {
				chainsByRequest.putIfAbsent(chain.originalRequest, chain);
				forwards.add(chain.forwardToTarget);
				usedAnswers.add(chain.forwardBackToOrigin);
			}
		}
	}

	/**
	 * Adds the question, the messages exchanged to answer it, and the answer.
	 *
	 * @return false if the question has no answer or the two ambients cannot communicate
	 */
	private boolean addConversation(Message question, List<Message> conversation) {
		CommunicationType type = GeneratorUtil.detectCommunicationType(
			question.getSenderAmbient(), question.getRecipientAmbient(), allAmbients
		);
		if (type == CommunicationType.UNSUPPORTED || type == CommunicationType.LOCAL) {
			return false;
		}

		conversation.add(question);

		ForwardingChain chain = chainsByRequest.get(question);
		Message answer;
		if (chain != null) {
			if (!addConversation(chain.forwardToTarget, conversation)) {
				return false;
			}
			answer = chain.forwardBackToOrigin;
		} else {
			answer = findUnusedAnswer(question);
		}

		if (answer == null) {
			return false;
		}
		usedAnswers.add(answer);
		conversation.add(answer);

		return true;
	}

	private Message findUnusedAnswer(Message question) {
		return allMessages.stream()
			.filter(m -> !usedAnswers.contains(m))
			.filter(m -> m.getSenderAmbient().equals(question.getRecipientAmbient()))
			.filter(m -> m.getRecipientAmbient().equals(question.getSenderAmbient()))
			.filter(m -> m.getRespondToMessage().equals(question.getMessage()))
			.findFirst()
			.orElse(null);
	}

	/**
	 * Joins the conversations in which the same ambient asks the same other ambient, directly
	 * or through other conversations. The order of the conversations is kept.
	 */
	private static List<List<Message>> groupByPairs(List<List<Message>> conversations) {
		List<Set<Integer>> groups = new ArrayList<>();
		List<Set<Pair>> pairsOfGroups = new ArrayList<>();

		for (int i = 0; i < conversations.size(); i++) {
			Set<Integer> group = new TreeSet<>(Set.of(i));
			Set<Pair> pairs = findPairs(conversations.get(i));

			for (int j = groups.size() - 1; j >= 0; j--) {
				if (!Collections.disjoint(pairsOfGroups.get(j), pairs)) {
					group.addAll(groups.remove(j));
					pairs.addAll(pairsOfGroups.remove(j));
				}
			}
			groups.add(group);
			pairsOfGroups.add(pairs);
		}

		return groups.stream()
			.map(group -> group.stream().flatMap(i -> conversations.get(i).stream()).toList())
			.toList();
	}

	private static Set<Pair> findPairs(List<Message> messages) {
		Set<Pair> pairs = new LinkedHashSet<>();
		messages.stream().filter(ConversationSequencer::isQuestion).map(Pair::of).forEach(pairs::add);
		return pairs;
	}

	private static boolean isQuestion(Message message) {
		return message.getRespondToMessage().equalsIgnoreCase(CCAConstants.MSG_RESPOND_TO_NULL);
	}

	private static Set<Message> newIdentitySet() {
		return Collections.newSetFromMap(new IdentityHashMap<>());
	}
}
