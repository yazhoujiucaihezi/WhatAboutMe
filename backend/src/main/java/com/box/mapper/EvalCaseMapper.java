package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.EvalCase;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 评测样本 Mapper。
 *
 * <p>真值放在独立表里，不挂在 {@code notice} 上——因为同一条通知
 * 对不同学生结论不同，真值必须带 {@code user_id}。
 */
public interface EvalCaseMapper extends BaseMapper<EvalCase> {

    /**
     * 查某个用户对应的全部评测样本。
     * <p>评测按用户分组投递，避免一个用户 40 条、另一个用户 0 条这种偏斜。
     */
    @Select("SELECT * FROM eval_case WHERE user_id = #{userId} ORDER BY notice_id")
    List<EvalCase> selectByUserId(@Param("userId") Long userId);

    /** 参与评测的用户 ID 列表（去重），评测跑批时按它分组 */
    @Select("SELECT DISTINCT user_id FROM eval_case ORDER BY user_id")
    List<Long> selectDistinctUserIds();

    /** 样本总数，用于报告里的 total 字段与进度百分比 */
    @Select("SELECT COUNT(1) FROM eval_case")
    int countAll();
}
