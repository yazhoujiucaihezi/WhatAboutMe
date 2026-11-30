package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.UserProfile;

/**
 * 学生档案 Mapper。
 *
 * <p>单表 CRUD 全部由 {@link BaseMapper} 提供，不需要写 XML：
 * {@code insert / selectById / selectOne(wrapper) / update(wrapper) / deleteById} 都有。
 *
 * <p>不需要加 {@code @Mapper}：启动类上的 {@code @MapperScan("com.box.mapper")} 已经覆盖本包。
 *
 * <p><b>使用约束：</b>这里只允许出现单表操作。一旦要写 JOIN，
 * 说明数据模型该拆表了，而不是该写联表查询。
 */
public interface UserProfileMapper extends BaseMapper<UserProfile> {
}
