package com.example.backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 配置。
 *
 * <p>为什么需要这个配置类？
 * Spring Boot 自动配置的 RedisTemplate 默认用 JDK 序列化，
 * 存进 Redis 里会变成一堆看不懂的二进制（\xac\xed\x00...），
 * 用 redis-cli 看数据时完全没法读。
 *
 * <p>这里改成：
 * <ul>
 *   <li>key 用 String 序列化 → Redis 里存的就是纯文本 key</li>
 *   <li>value 用 JSON 序列化 → Redis 里存的是可读的 JSON</li>
 * </ul>
 * 这样你用 redis-cli 或 RedisInsight 看数据，一眼就能看懂。
 *
 * <p>另外还提供了一个 StringRedisTemplate（Spring Boot 已自动配置），
 * 专门用来操作字符串值 + 设置过期时间，本例的倒计时就靠它。
 */
@Configuration
public class RedisConfig {

    /**
     * 自定义 RedisTemplate：key 为 String，value 为 JSON。
     * 适合存对象（比如飘窗配置）。
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory,
                                                       ObjectMapper objectMapper) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // key 用普通字符串序列化，在 redis-cli 里能直接看到 key 名
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // value 用 JSON 序列化（Spring Boot 已注入的 ObjectMapper，支持 Java 8 时间类型）
        Jackson2JsonRedisSerializer<Object> jsonSerializer =
                new Jackson2JsonRedisSerializer<>(Object.class);
        jsonSerializer.setObjectMapper(objectMapper);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }
}
