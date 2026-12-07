package com.ecommerce.notificationservice.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Kafka delivers at least once, so the same event can arrive twice. A Redis SET NX with a TTL
 * records which events were handled; only the first delivery sends an email.
 */
@Component
public class DeduplicationService {

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public DeduplicationService(StringRedisTemplate redis, @Value("${notifications.dedup-ttl:7d}") Duration ttl) {
        this.redis = redis;
        this.ttl = ttl;
    }

    public boolean firstTime(String key) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("notification:" + key, "1", ttl));
    }

    /** Lets a later redelivery try again when sending failed. */
    public void forget(String key) {
        redis.delete("notification:" + key);
    }
}
