package com.hmdp.service.impl;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisData;
import lombok.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.hmdp.utils.RedisConstants.*;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {

    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    @Autowired
    private CacheClient cacheClient;
    private ExecutorService pool= Executors.newFixedThreadPool(10);
    /**
     * 根据id查询redis中店铺
     * @param id
     * @return
     */
    @Override
    public Result queryById(Long id) {
        //正常查询
//        return getShopById(id);
//        return getShopByIdWithCache(id);
//        Shop shop = cacheClient.getRedisById(CACHE_SHOP_KEY, id, Shop.class, this::getById, CACHE_SHOP_TTL, TimeUnit.MINUTES);
        Shop shop = cacheClient.getShopByIdWithLogicCache(CACHE_SHOP_KEY, id, Shop.class, this::getById, CACHE_SHOP_TTL, TimeUnit.MINUTES);
        return Result.ok(shop);
    }



    /**
     * 根据id更新店铺
     * @param shop
     */
    @Transactional
    public void updateShopById(Shop shop) {
        //判断shop是否存在
        if (shop.getId() == null) {
            return;
        }
        //先修改数据库
        updateById(shop);
        //在删除redis中的数据
        redisTemplate.delete(CACHE_SHOP_KEY + shop.getId());
    }

    /**
     * 获取互斥锁并写入redis中
     * @param key
     * @return
     */
    private boolean getLock(String key){
        Boolean aBoolean = redisTemplate.opsForValue()
                .setIfAbsent(LOCK_SHOP_KEY + key, "1", 10, TimeUnit.SECONDS);
        return BooleanUtil.isTrue(aBoolean);
    }

    /**
     * 释放互斥锁
     * @param key
     * @return
     */
    private boolean releaseLock(String key){
        Boolean delete = redisTemplate.delete(LOCK_SHOP_KEY + key);
        return BooleanUtil.isTrue(delete);
    }
}
    /**
     * 根据id查询店铺
     * @param id
     * @return
     */
//    private @NonNull Result getShopById(Long id) {
//        //先查询redis的店铺
//        Shop shop1 = getCacheShop(id);
//        if (shop1 != null) return Result.ok(shop1);
//        //如果不存在则查询数据库
//        Shop shop = getById(id);
//        //如果数据库不存在则缓存null
//        if (shop == null) {
//            redisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
//            return Result.fail("店铺不存在");
//        }
//        //如果数据库存在则存入redis中并返回
//        redisTemplate.opsForValue()
//                .set(CACHE_SHOP_KEY + id, JSONUtil.toJsonStr(shop)
//                        , CACHE_SHOP_TTL, TimeUnit.MINUTES);
//        return Result.ok(shop);
//    }

    /**
     * 根据id查询店铺，解决缓冲击穿问题 answer 1
     * @param id
     * @return
//     */
//    private @NonNull Result getShopByIdWithCache(Long id) {
//        Shop shop2 = getCacheShop(id);
//        if (shop2 != null) return Result.ok(shop2);
//        //如果不存在则尝试获取互斥锁
//        boolean isLocked = getLock(LOCK_SHOP_KEY + id);
//        Shop shop = null;
//        try {
//            //如果获取不到锁则休眠一段时间然后重新查询
//            if (!isLocked){
//                Thread.sleep(100);
//                getShopByIdWithCache(id);
//            }
//            //如果获取到锁则再次检测redis中是否存在
//            Shop shop1 = getCacheShop(id);
//            if (shop1 != null)return Result.ok(shop1);
//            //从数据库中查询商铺
//            shop = getById(id);
//            //如果数据库不存在则缓存null
//            if (shop == null) {
//                redisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
//                return Result.fail("店铺不存在");
//            }
//            //如果数据库存在则存入redis中
//            redisTemplate.opsForValue()
//                    .set(CACHE_SHOP_KEY + id, JSONUtil.toJsonStr(shop)
//                            , CACHE_SHOP_TTL, TimeUnit.MINUTES);
//
//        } catch (InterruptedException e) {
//            throw new RuntimeException(e);
//        } finally {
//            //最后释放锁
//            releaseLock(LOCK_SHOP_KEY + id);
//        }
//        return Result.ok(shop);
//    }
    /**
     * 根据id查询店铺，解决缓冲击穿问题 answer 2
     * @param id
     * @return
     */
//    private @NonNull Result getShopByIdWithLogicCache(Long id) {
//        //先查询redis的店铺
//        String redisdata = redisTemplate.opsForValue().get(CACHE_SHOP_KEY + id);
//        //如果店铺不存在则返回
//        if (StrUtil.isBlank(redisdata)) return null;
//        RedisData redisData = JSONUtil.toBean(redisdata, RedisData.class);
//        //存在则判断店铺是否过期
//        if (LocalDateTime.now().isBefore(redisData.getExpireTime())){
//            return Result.ok(redisData.getData());
//        }
//        //过期则尝试获取互斥锁
//        boolean islock = getLock(LOCK_SHOP_KEY + id);
//        //获取锁失败则返回缓存数据
//        if (!islock){
//            return Result.ok(redisData.getData());
//        }
//        //获取锁成功则开启新线程设置缓存
//        pool.submit(()->{
//            setCacheShopwithLogicExpireTime(id, 2L);
//            //释放锁
//            releaseLock(LOCK_SHOP_KEY + id);
//        });
//        //返回缓存数据
//        String redisdata3 = redisTemplate.opsForValue().get(CACHE_SHOP_KEY + id);
//        RedisData bean = JSONUtil.toBean(redisdata3, RedisData.class);
//        return Result.ok(bean.getData());
//    }

    /**
     * 根据id查询缓存中的店铺
     * @param id
     * @return
     */
//    @Nullable
//    private Shop getCacheShop(Long id) {
//        //先查询redis的店铺
//        String value = redisTemplate.opsForValue().get(CACHE_SHOP_KEY + id);
//        //如果存在则返回
//        if (StrUtil.isNotBlank(value)) {
//            Shop shop = JSONUtil.toBean(value, Shop.class);
//            return shop;
//        }
//        if (value != null) {
//            return null;
//        }
//        return null;
//    }
//    public void setCacheShopwithLogicExpireTime(Long id,Long time){
//        RedisData redisData = new RedisData();
//        Shop shop = getById(id);
//        redisData.setExpireTime(LocalDateTime.now().plusSeconds(time));
//        redisData.setData(shop);
//        String jsonStr = JSONUtil.toJsonStr(redisData);
//        redisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, jsonStr);
//
//    }
//}
