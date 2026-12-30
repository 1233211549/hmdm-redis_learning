package com.hmdp;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.dto.UserDTO;
import com.hmdp.service.impl.ShopServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisConstants;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@SpringBootTest
class HmDianPingApplicationTests {

    @Autowired
    private RedisTemplate redisTemplate;
    @Autowired
    private CacheClient cacheClient;
    @Test
    void test1() {
        UserDTO userDTO = new UserDTO();
        userDTO.setIcon("321");
        userDTO.setId(1L);
        userDTO.setNickName("321");
        Map<String, Object> stringObjectMap = BeanUtil.beanToMap(userDTO);
    }

    @Test
    void test2(){
        String a = "";
        String b = "  ";
        System.out.println(StrUtil.isBlank(a));
        System.out.println(StrUtil.isBlank(b));
        System.out.println(a.equals(b));
        System.out.println(a.length());
        System.out.println(b.length());
    }
    @Test
    void test3(){
        cacheClient.setRedisWithLogicExpire(RedisConstants.CACHE_SHOP_KEY+1, 1L, 10L, TimeUnit.SECONDS);
        cacheClient.setRedisWithLogicExpire(RedisConstants.CACHE_SHOP_KEY+5, 1L, 10L, TimeUnit.SECONDS);
        cacheClient.setRedisWithLogicExpire(RedisConstants.CACHE_SHOP_KEY+4, 3L, 10L, TimeUnit.SECONDS);
        cacheClient.setRedisWithLogicExpire(RedisConstants.CACHE_SHOP_KEY+3, 4L, 10L, TimeUnit.SECONDS);
        cacheClient.setRedisWithLogicExpire(RedisConstants.CACHE_SHOP_KEY+2, 5L, 10L, TimeUnit.SECONDS);
    }
}
