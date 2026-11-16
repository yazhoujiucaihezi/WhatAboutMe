package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.entity.UserProfile;
import com.box.mapper.UserProfileMapper;
import com.box.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserProfileMapper userMapper;

    @Override
    public List<UserProfile> all() {
        return userMapper.selectList(
                new LambdaQueryWrapper<UserProfile>().orderByAsc(UserProfile::getId)
        );
    }
}
