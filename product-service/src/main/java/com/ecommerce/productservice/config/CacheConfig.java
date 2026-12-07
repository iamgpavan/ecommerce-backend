package com.ecommerce.productservice.config;

import com.ecommerce.productservice.dtos.ProductResponseDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String PRODUCTS = "products";

    /**
     * Products are stored as JSON (readable with redis-cli, unlike JDK serialisation) and expire
     * after a TTL as a safety net in case an eviction is ever missed.
     */
    @Bean
    public RedisCacheManagerBuilderCustomizer productCacheCustomizer(
            ObjectMapper objectMapper, @Value("${product.cache-ttl:10m}") Duration ttl) {
        return builder -> builder.withCacheConfiguration(PRODUCTS, RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .prefixCacheNameWith("product-service:")
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(objectMapper, ProductResponseDto.class))));
    }
}
