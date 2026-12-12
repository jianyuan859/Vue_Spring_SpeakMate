package com.speakmate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Redis 服务：两件典型的事
 *   1) 限流：固定窗口，每用户每分钟最多 N 次调用（保护大模型额度）
 *   2) 缓存：最近 20 条消息，读历史时先读 Redis，未命中再查数据库
 *
 * 关键设计：Redis 挂了不能让主流程挂。
 * 每个方法都 try/catch，失败时打日志并返回"安全"值（放行 / 空列表），
 * 这叫"优雅降级"，面试里是加分项。
 */
@Service
public class RedisService {

    private static final Logger log = LoggerFactory.getLogger(RedisService.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper = new ObjectMapper();

    /** 可用性标记：某次调用失败后置 false，后续请求直接跳过 Redis，省掉超时等待 */
    private volatile boolean available = true;

    public RedisService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 固定窗口限流。
     * key 里带"分钟数"，天然每分钟换一个新计数器的窗口：
     *   rate:alice:29387456 -> 计数
     * 先用 INCR 自增，再给 key 设过期时间，避免计数永久残留。
     */
    public boolean tryAcquire(String userName, int limitPerMinute) {
        if (!available) return true;
        long minute = System.currentTimeMillis() / 60000L;
        String key = "rate:" + userName + ":" + minute;
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, Duration.ofSeconds(120));
            }
            return count == null || count <= limitPerMinute;
        } catch (Exception e) {
            available = false;
            log.warn("Redis 限流失败，降级放行：{}", e.toString());
            return true;
        }
    }

    /** 把一条消息追加到会话的缓存列表，并裁剪到最近 20 条 */
    public void cacheMessage(Long sessionId, String role, String content) {
        if (!available) return;
        String key = "session:" + sessionId + ":msgs";
        try {
            Map<String, String> m = Map.of("role", role, "content", content);
            redis.opsForList().rightPush(key, mapper.writeValueAsString(m));
            redis.opsForList().trim(key, -20, -1);
            redis.expire(key, Duration.ofHours(1));
        } catch (Exception e) {
            available = false;
            log.warn("Redis 缓存写入失败：{}", e.toString());
        }
    }

    /** 读取缓存，返回 [{role, content}]；空列表表示未命中 */
    public List<Map<String, String>> recentMessages(Long sessionId) {
        List<Map<String, String>> out = new ArrayList<>();
        if (!available) return out;
        String key = "session:" + sessionId + ":msgs";
        try {
            List<String> raw = redis.opsForList().range(key, 0, -1);
            if (raw == null) return out;
            for (String s : raw) {
                out.add(mapper.readValue(s, Map.class));
            }
        } catch (Exception e) {
            available = false;
            log.warn("Redis 读取失败：{}", e.toString());
        }
        return out;
    }

    /** 健康检查用：返回 true 表示 Redis 真的能 ping 通 */
    public boolean ping() {
        try {
            String pong = redis.getConnectionFactory().getConnection().ping();
            available = "PONG".equalsIgnoreCase(pong);
            return available;
        } catch (Exception e) {
            available = false;
            return false;
        }
    }

    public boolean isAvailable() { return available; }
}
