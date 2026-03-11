# telegram-bot-support

A Telegram support bot that forwards user messages to a support group with **Topics enabled**.  
For each user, the bot creates a separate topic in the support group and relays messages in both directions.

## How it works

- A user writes to the bot in a private chat.
- If this is the first message from the user, the bot creates a dedicated topic for them in the support group.
- The user's messages are copied into that topic.
- Replies from the manager inside the topic are sent back to the user in private messages.
- The `user ↔ topic` mapping is stored in Redis.

## Requirements

Before запуск, make sure you have:

- Docker
- Docker Compose
- A Telegram bot token
- A Telegram support group ID
- **Topics enabled** in the support group

## Environment variables

Create a `.env` file in the project root and fill in the following values:

```env
BOT_TOKEN=your_telegram_bot_token
SUPPORT_GROUP_ID=your_support_group_id
```

## Run with Docker Compose

After filling in the `.env` file, start the project with:

```bash
docker compose up --build
```

## Run in background

```bash
docker compose up -d --build
```

## Stop containers

```bash
docker compose down
```

## View logs

```bash
docker compose logs -f
```

# Important setup steps

### 1. Create a Telegram bot

Create your bot via `@BotFather` and copy the token.

### 2. Add the bot to your support group

Add the bot to the Telegram group where your support managers will reply to users.

### 3. Enable Topics in the group

The support group must have **Topics enabled**, because the bot creates a separate topic for each user.

### 4. Set `SUPPORT_GROUP_ID`

Add your support group ID to the `.env` file.

# Quick start

### 1. Create and fill in `.env`:

```env
BOT_TOKEN=your_telegram_bot_token
SUPPORT_GROUP_ID=your_support_group_id
```

### 2. Enable **Topics** in the support group.

### 3. Add the bot to the group.

### 4. Run:

```bash
docker compose up --build
```

# Project structure

```
.
├── src/main/java/com/bot/support
│   ├── Main.java
│   ├── RedisMappingStore.java
│   └── SupportRelayConsumer.java
├── Dockerfile
├── docker-compose.yml
├── pom.xml
└── .env
```

# Tech stack

- Java 21
- Maven
- TelegramBots API
- Redis / Jedis
- Docker / Docker Compose

# Bot behavior

- On `/start`, the bot sends a welcome message to the user.
- For each new user, a topic like `UID <userId>` is created.
- If a topic was closed, the bot tries to reopen it.
- If the user-topic mapping already exists, the bot reuses it from Redis.

# Troubleshooting

**Bot does not start**

Check that:
- `.env` exists
- `BOT_TOKEN` is correct
- `SUPPORT_GROUP_ID` is correct
