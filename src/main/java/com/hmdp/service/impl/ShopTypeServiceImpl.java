package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private RedisTemplate<String,String> redisTemplate;
    /**
     * 查询店铺类型列表并放入redis缓存中
     * @return
     */
    public List<ShopType> queryShopList() {
        // 先从redis中查询商铺列表
        String shopTypeJson = redisTemplate.opsForValue().get(RedisConstants.CACHE_SHOP_TYPE_KEY);
        //如果存在则返回
        if (StrUtil.isNotBlank(shopTypeJson)){
            return JSONUtil.toList(shopTypeJson, ShopType.class);
        }
        //如果不存在则查询数据库
        List<ShopType> list = list(new QueryWrapper<ShopType>().orderByDesc("sort"));
        //将查询结果写入redis中并返回
        redisTemplate.opsForValue().set(RedisConstants.CACHE_SHOP_TYPE_KEY,
                JSONUtil.toJsonStr(list),30, TimeUnit.DAYS);
        return list;
    }
}
