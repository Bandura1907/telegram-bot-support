package com.bot.support;

import redis.clients.jedis.JedisPooled;

public class RedisMappingStore {
    private final JedisPooled jedis;
    private  final String nsUserToThread;
    private final String nsThreadToUser;

    public RedisMappingStore(String host, int port, long supportGroupId) {
        this.jedis = new JedisPooled(host, port);
        this.nsUserToThread = "user_to_thread:" + supportGroupId;
        this.nsThreadToUser = "thread_to_user:" + supportGroupId;
    }

    public Integer getThread(long userId) {
        String v = jedis.hget(nsUserToThread, String.valueOf(userId));
        return v == null ? null : Integer.parseInt(v);
    }

    public Long getUser(int threadId) {
        String v = jedis.hget(nsThreadToUser, String.valueOf(threadId));
        return v == null ? null : Long.parseLong(v);
    }

    public void put(long userId, int threadId) {
        jedis.hset(nsUserToThread, String.valueOf(userId), String.valueOf(threadId));
        jedis.hset(nsThreadToUser, String.valueOf(threadId), String.valueOf(userId));
    }
}
