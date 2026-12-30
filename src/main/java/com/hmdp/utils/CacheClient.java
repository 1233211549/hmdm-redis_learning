package com.hmdp.utils;


import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import lombok.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import static com.hmdp.utils.RedisConstants.*;

@Component
public class CacheClient {
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    private static final ExecutorService pool = Executors.newFixedThreadPool(10);



    /**
     * 将数据存入Redis并设置有效时间
     *
     * @param key
     * @param value
     * @param time
     * @param unit
     */
    public void setRedis(String key, Object value, Long time, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value), time, unit);
    }

    /**
     * 将数据存入Redis并设置逻辑过期时间
     *
     * @param key
     * @param value
     */
    public void setRedisWithLogicExpire(String key, Object value, Long time, TimeUnit unit) {
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(unit.toSeconds(time)));
        redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    /**
     * 根据id查询数据库并解决缓存穿透问题
     *
     * @param id
     * @return
     */
    public <R, ID> R getRedisById(String prefix, ID id, Class<R> type, Function<ID, R> dbfunction, Long time, TimeUnit timeUnit) {
        //先查询redis的店铺
        String t1 = redisTemplate.opsForValue().get(prefix + id);
        //存在直接返回
        if (StrUtil.isNotBlank(t1)) return JSONUtil.toBean(t1, type);
        if (t1 != null) return null;
        //如果不存在则查询数据库
        R t = dbfunction.apply(id);
        //如果数据库不存在则缓存null
        if (t == null) {
            setRedis(prefix + id, "", time, timeUnit);
            return null;
        }
        //如果数据库存在则存入redis中并返回
        setRedis(prefix + id, t, time, timeUnit);
        return t;
    }

    /**
     * 根据id查询数据库并解决缓存击穿问题(热点key)
     * @param prefix
     * @param id
     * @param type
     * @param dbfunction
     * @param time
     * @param timeUnit
     * @return
     * @param <R>
     * @param <ID>
     */
    public <R, ID> R getShopByIdWithLogicCache(String prefix, ID id, Class<R> type, Function<ID, R> dbfunction, Long time, TimeUnit timeUnit) {
        //先查询redis的店铺
        String t1 = redisTemplate.opsForValue().get(prefix + id);
        //如果店铺不存在则返回
        if (StrUtil.isBlank(t1)) return null;
        //存在则判断店铺是否过期
        RedisData redisData = JSONUtil.toBean(t1, RedisData.class);
        R r1 = JSONUtil.toBean(JSONUtil.toJsonStr(redisData.getData()), type);
        if (LocalDateTime.now().isBefore(redisData.getExpireTime())) {
            //未过期直接返回
            return r1;
        }
        //过期则尝试获取互斥锁
        boolean islock = getLock(LOCK_SHOP_KEY + id);
        //获取锁失败或成功都返回数据
        //获取锁成功则开启新线程设置缓存
        pool.submit(() -> {
            try {
                //查询数据库
                R r = dbfunction.apply(id);
                //设置缓存
                setRedisWithLogicExpire(prefix + id, r, time, timeUnit);

            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                //释放锁
                releaseLock(LOCK_SHOP_KEY + id);
            }
        });
        return r1;
    }

    /**
     * 获取互斥锁并写入redis中
     *
     * @param key
     * @return
     */
    private boolean getLock(String key) {
        Boolean aBoolean = redisTemplate.opsForValue()
                .setIfAbsent(key, "1", 10, TimeUnit.SECONDS);
        return BooleanUtil.isTrue(aBoolean);
    }

    /**
     * 释放互斥锁
     *
     * @param key
     * @return
     */
    private boolean releaseLock(String key) {
        Boolean delete = redisTemplate.delete(key);
        return BooleanUtil.isTrue(delete);
    }


}
