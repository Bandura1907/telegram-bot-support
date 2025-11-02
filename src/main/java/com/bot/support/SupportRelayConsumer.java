package com.bot.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.CopyMessage;
import org.telegram.telegrambots.meta.api.methods.forum.CreateForumTopic;
import org.telegram.telegrambots.meta.api.methods.forum.ReopenForumTopic;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.forum.ForumTopic;
import org.telegram.telegrambots.meta.api.objects.forum.ForumTopicCreated;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

public class SupportRelayConsumer implements LongPollingSingleThreadUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(SupportRelayConsumer.class);

    private final long supportGroupId;
    private final TelegramClient client;
    private final RedisMappingStore store;

    public SupportRelayConsumer(String botToken, long supportGroupId, RedisMappingStore store) {
        this.supportGroupId = supportGroupId;
        this.store = store;
        this.client = new OkHttpTelegramClient(botToken);
        log.info("SupportRelayConsumer init: supportGroupId={}", supportGroupId);
    }

    @Override
    public void consume(Update update) {
        try {
            Message msg = pickMessage(update);
            if (msg == null) return;

            Chat chat = msg.getChat();
            if (chat == null) return;

            if (Boolean.TRUE.equals(chat.isUserChat())) {
                if (msg.getFrom() == null) return;
                long userId = msg.getFrom().getId();

                String text = msg.hasText() ? msg.getText() : "";
                String cmd = text == null ? "" : text.trim().split("\\s+")[0].toLowerCase();
                if (cmd.equals("/start") || cmd.startsWith("/start@")) {
                    client.execute(new SendMessage(String.valueOf(userId), "> Здравствуйте! \uD83D\uDC4B\n" +
                            "Вас приветствует служба поддержки. Опишите, пожалуйста, ваш вопрос или проблему — мы постараемся помочь как можно скорее."));
                    return;
                }

                Integer threadId = store.getThread(userId);
                if (threadId == null || threadId <= 0) {
                    threadId = createForumThreadForUser(userId);
                    if (threadId == null || threadId <= 0) return;
                    store.put(userId, threadId);
                }

                copyToGroupEnsureThread(userId, msg, threadId);
                return;
            }

            if (chat.getId() == supportGroupId && msg.getMessageThreadId() != null) {
                int threadId = msg.getMessageThreadId();

                if (msg.getForumTopicCreated() != null
                        || msg.getForumTopicEdited() != null
                        || msg.getForumTopicClosed() != null
                        || msg.getForumTopicReopened() != null) {
                    ForumTopicCreated created = msg.getForumTopicCreated();
                    if (created != null) {
                        restoreMappingFromCreated(threadId, created);
                    }
                    return;
                }

                Long userId = store.getUser(threadId);
                if (userId == null) return;
                if (msg.getFrom()!=null && Boolean.TRUE.equals(msg.getFrom().getIsBot())) return;

                CopyMessage copyToUser = new CopyMessage(
                        String.valueOf(userId),
                        String.valueOf(supportGroupId),
                        msg.getMessageId()
                );
                client.execute(copyToUser);
            }

        } catch (TelegramApiException e) {
            log.error("Telegram API error: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("Consume error", e);
        }
    }

    // ——— helpers ———

    private Message pickMessage(Update u) {
        if (u.getMessage() != null) return u.getMessage();
        if (u.getChannelPost() != null) return u.getChannelPost();
        if (u.getEditedMessage() != null) return u.getEditedMessage();
        if (u.getEditedChannelPost() != null) return u.getEditedChannelPost();
        return null;
    }

    private Integer createForumThreadForUser(long userId) {
        String name = "UID " + userId;
        try {
            var create = new CreateForumTopic(String.valueOf(supportGroupId), name);
            ForumTopic topic = client.execute(create);
            if (topic == null || topic.getMessageThreadId() == null) return null;
            int threadId = topic.getMessageThreadId();

            var hello = new SendMessage(String.valueOf(supportGroupId),
                    "🧵 Тема создана для UID " + userId + ". Пишите здесь — бот ответит пользователю.");
            hello.setMessageThreadId(threadId);
            client.execute(hello);

            return threadId;
        } catch (TelegramApiException e) {
            log.error("CreateForumTopic failed: {}", e.getMessage(), e);
            return null;
        }
    }

    private boolean restoreMappingFromCreated(int threadId, ForumTopicCreated created) {
        String name = created.getName();
        if (name != null && name.startsWith("UID ")) {
            try {
                long parsed = Long.parseLong(name.substring(4).trim());
                store.put(parsed, threadId);
                log.info("Restored mapping: user {} <-> thread {}", parsed, threadId);
                return true;
            } catch (NumberFormatException ignore) {
            }
        }
        return false;
    }

    private void copyToGroupEnsureThread(long userId, Message userMsg, int threadId) throws TelegramApiException {
        try {
            CopyMessage copy = new CopyMessage(
                    String.valueOf(supportGroupId),
                    String.valueOf(userMsg.getChatId()),
                    userMsg.getMessageId()
            );
            copy.setMessageThreadId(threadId);
            client.execute(copy);
        } catch (TelegramApiException e) {
            String desc = e.getMessage();
            if (desc != null) {
                if (desc.contains("MESSAGE_THREAD_NOT_FOUND") || desc.toLowerCase().contains("thread not found")) {
                    Integer newThread = createForumThreadForUser(userId);
                    if (newThread != null && newThread > 0) {
                        store.put(userId, newThread);
                        CopyMessage retry = new CopyMessage(
                                String.valueOf(supportGroupId),
                                String.valueOf(userMsg.getChatId()),
                                userMsg.getMessageId()
                        );
                        retry.setMessageThreadId(newThread);
                        client.execute(retry);
                        return;
                    }
                }
                if (desc.contains("TOPIC_CLOSED") || desc.toLowerCase().contains("topic") && desc.toLowerCase().contains("closed")) {
                    try {
                        client.execute(new ReopenForumTopic(String.valueOf(supportGroupId), threadId));
                        CopyMessage retry = new CopyMessage(
                                String.valueOf(supportGroupId),
                                String.valueOf(userMsg.getChatId()),
                                userMsg.getMessageId()
                        );
                        retry.setMessageThreadId(threadId);
                        client.execute(retry);
                        return;
                    } catch (TelegramApiException reopenEx) {
                        log.warn("Failed to reopen topic {}: {}", threadId,
                                reopenEx.getMessage());
                    }
                }
            }
            throw e;
        }
    }
}
