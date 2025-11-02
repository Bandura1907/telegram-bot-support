package com.bot.support;

import io.github.cdimascio.dotenv.Dotenv;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

public class Main {
    public static void main(String[] args) {
        Dotenv dotenv = Dotenv.configure()
                .ignoreIfMissing()
                .ignoreIfMalformed()
                .load();

        String token = firstNonBlank(dotenv.get("BOT_TOKEN"), System.getenv("BOT_TOKEN"));
        long group = Long.parseLong(firstNonBlank(dotenv.get("SUPPORT_GROUP_ID"), System.getenv("SUPPORT_GROUP_ID")));
        String redisHost = firstNonBlank(dotenv.get("REDIS_HOST"), System.getenv("REDIS_HOST"));
        int redisPort = Integer.parseInt(firstNonBlank(dotenv.get("REDIS_PORT"), System.getenv("REDIS_PORT")));

        RedisMappingStore store = new RedisMappingStore(redisHost, redisPort, group);

        TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication();
        try {
            app.registerBot(token, new SupportRelayConsumer(token, group, store));
            System.out.println("Bot started");
        } catch (TelegramApiException e) {
            System.out.println("Failed to register bot");
            System.exit(1);
        }

    }

    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v;
        throw new IllegalStateException("Set BOT_TOKEN & SUPPORT_GROUP_ID");
    }
}