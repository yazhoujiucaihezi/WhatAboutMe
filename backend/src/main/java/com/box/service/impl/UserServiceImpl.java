package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.common.exception.BizException;
import com.box.dto.UserCreateDTO;
import com.box.entity.UserProfile;
import com.box.mapper.UserProfileMapper;
import com.box.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    @Override
    public Long create(UserCreateDTO dto) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<UserProfile>().eq(UserProfile::getUserCode, dto.getUserCode()));
        if (count != null && count > 0) {
            throw new BizException(409, "学号 " + dto.getUserCode() + " 已存在");
        }
        UserProfile user = new UserProfile();
        user.setUserCode(dto.getUserCode());
        user.setName(dto.getName());
        user.setEnrollYear(dto.getEnrollYear());
        user.setCollege(dto.getCollege());
        user.setMajor(dto.getMajor());
        user.setGpa(dto.getGpa() != null ? dto.getGpa() : new BigDecimal("3.00"));
        user.setGpaRankPct(dto.getGpaRankPct() != null ? dto.getGpaRankPct() : 50);
        user.setIsNeedy(dto.getIsNeedy() != null && dto.getIsNeedy());
        user.setCet4Score(dto.getCet4Score());
        user.setCet6Score(dto.getCet6Score());

        userMapper.insert(user);
        return user.getId();
    }
}
