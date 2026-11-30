package com.devsage.conversation;

import com.devsage.common.ApiException;
import com.devsage.config.DevSageProperties;
import com.devsage.conversation.ConversationDtos.*;
import com.devsage.feedback.FeedbackRepository;
import com.devsage.rag.Answer;
import com.devsage.rag.AnswerService;
import com.devsage.security.AuthUser;
import com.devsage.user.UserRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ConversationService {

    static final int SNIPPET_CHARS = 1200;

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final FeedbackRepository feedback;
    private final UserRepository users;
    private final AnswerService answers;
    private final TransactionTemplate tx;
    private final int historyMessages;

    public ConversationService(ConversationRepository conversations, MessageRepository messages,
                               FeedbackRepository feedback, UserRepository users, AnswerService answers,
                               PlatformTransactionManager transactionManager, DevSageProperties props) {
        this.conversations = conversations;
        this.messages = messages;
        this.feedback = feedback;
        this.users = users;
        this.answers = answers;
        this.tx = new TransactionTemplate(transactionManager);
        this.historyMessages = props.retrieval().historyMessages();
    }

    @Transactional
    public ConversationView create(AuthUser me, String title) {
        return ConversationView.of(conversations.save(new Conversation(users.getReferenceById(me.id()), title)));
    }

    @Transactional(readOnly = true)
    public List<ConversationView> list(AuthUser me) {
        return conversations.findByOwnerIdOrderByUpdatedAtDesc(me.id()).stream().map(ConversationView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<MessageView> messages(AuthUser me, Long conversationId) {
        owned(me, conversationId);
        List<Message> list = messages.findByConversationIdOrderByCreatedAtAscIdAsc(conversationId);
        Map<Long, Integer> ratings = feedback.ratingsByUser(me.id(), list.stream().map(Message::getId).toList());
        return list.stream().map(m -> MessageView.of(m, ratings.get(m.getId()))).toList();
    }

    /**
     * Asks a question in a conversation. The LLM call happens outside any database transaction so a slow model
     * never holds a connection.
     */
    public AskResponse ask(AuthUser me, Long conversationId, String question) {
        List<org.springframework.ai.chat.messages.Message> history = tx.execute(s -> {
            owned(me, conversationId);
            List<Message> recent = new ArrayList<>(messages.findByConversationIdOrderByCreatedAtDescIdDesc(
                    conversationId, Limit.of(historyMessages)));
            Collections.reverse(recent);
            return recent.stream().<org.springframework.ai.chat.messages.Message>map(m ->
                    m.getRole() == Message.Role.USER ? new UserMessage(m.getContent())
                            : new AssistantMessage(m.getContent())).toList();
        });

        Answer answer = answers.answer(me.scope(), question, history);

        return tx.execute(s -> {
            Conversation c = owned(me, conversationId);
            if (Conversation.DEFAULT_TITLE.equals(c.getTitle())) c.setTitle(titleFrom(question));
            c.touch();
            Message q = messages.save(Message.user(c, question));
            Message a = Message.assistant(c, answer.text(), answer.grounded(), answer.followUps(), answer.model(),
                    answer.latencyMs());
            for (Answer.SourceRef ref : answer.sources()) {
                var chunk = ref.chunk();
                a.addSource(new MessageSource(ref.citationNo(), chunk.chunkId(), chunk.sourceType(), chunk.sourceId(),
                        chunk.title(), chunk.pageNumber(), truncate(chunk.content(), SNIPPET_CHARS),
                        chunk.similarity(), ref.cited()));
            }
            a = messages.save(a);
            return new AskResponse(ConversationView.of(c), MessageView.of(q, null), MessageView.of(a, null));
        });
    }

    @Transactional
    public ConversationView rename(AuthUser me, Long id, String title) {
        Conversation c = owned(me, id);
        c.setTitle(title.trim());
        return ConversationView.of(c);
    }

    @Transactional
    public void delete(AuthUser me, Long id) {
        conversations.delete(owned(me, id));
    }

    Conversation owned(AuthUser me, Long id) {
        return conversations.findByIdAndOwnerId(id, me.id()).orElseThrow(() -> ApiException.notFound("Conversation"));
    }

    static String titleFrom(String question) {
        String flat = question.replaceAll("\\s+", " ").strip();
        return flat.length() <= 80 ? flat : flat.substring(0, 77) + "...";
    }

    static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
