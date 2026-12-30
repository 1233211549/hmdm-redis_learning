package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RegexUtils;
import com.hmdp.utils.SystemConstants;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.nio.file.CopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.hmdp.utils.RedisConstants.*;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    private final UserMapper userMapper;

    public UserServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    /**
     * 模拟发送验证码
     * @param phone
     * @param session
     */
    @Override
    public Result sendCode(String phone, HttpSession session) {
        //校验手机号
        boolean codeInvalid = RegexUtils.isPhoneInvalid(phone);
        if (codeInvalid){
            return Result.fail("手机号格式无效");
        }
        //生成验证码
        String code = RandomUtil.randomNumbers(6);
        //发送验证码并保存到session中
        log.debug("发送验证码：" + code + "，手机号：" + phone+"成功");
        //将验证码保存到redis中并设置有效期
        redisTemplate.opsForValue().set(LOGIN_CODE_KEY,code,LOGIN_CODE_TTL, TimeUnit.MINUTES);
        //返回成功
        return Result.ok();
    }

    @Override
    public Result login(LoginFormDTO loginForm, HttpSession session) {
        //校验手机号
        boolean codeInvalid = RegexUtils.isPhoneInvalid(loginForm.getPhone());
        if (codeInvalid){
            return Result.fail("手机号格式无效");
        }
        //TODO 从redis中获取验证码
        String code = redisTemplate.opsForValue().get(LOGIN_CODE_KEY);
        //校验验证码
        if (code==null){
            return Result.fail("验证码已过期");
        }
       if (loginForm.getCode()==null||!loginForm.getCode().equals(code)){
           return Result.fail("验证码错误");
       }
        //判断用户是否注册
        User user = userMapper.selectOne(new QueryWrapper<User>().eq("phone", loginForm.getPhone()));
        //没注册的注册进数据库
        if (user == null) {
            user = new User();
            user.setPhone(loginForm.getPhone());
            user.setNickName(SystemConstants.USER_NICK_NAME_PREFIX+RandomUtil.randomString(10));
            userMapper.insert(user);
        }
        //redis登录信息的存储
        //将user转换为UserDTO,然后转化成hashMap保存进redis
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);
        Map<String, Object> stringObjectMap = BeanUtil
                .beanToMap(userDTO,new HashMap<>(), CopyOptions.create()
                .setIgnoreNullValue(true)
                .setFieldValueEditor((fieldName, fieldValue)
                        ->{
                    System.out.println(fieldName + ":" + fieldValue);
                    return fieldValue.toString();
                        }

                ));

        //生成token令牌
        String token = UUID.randomUUID().toString();
        //将token和user信息保存到redis中
        redisTemplate.opsForHash().putAll(LOGIN_USER_KEY+token, stringObjectMap);
        //设置token有效期
        redisTemplate.expire(LOGIN_USER_KEY+token,LOGIN_USER_TTL, TimeUnit.SECONDS);
        //返回正确
        return Result.ok(token);
    }
}
