package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.UserSchedule;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 个人日程 Mapper。
 *
 * <p>这张表存在的意义是让"要不要查日程冲突"成为 Agent 的<b>真实决策</b>：
 * 通知里提到线下活动和时间，模型才会来查；不提就不查。
 *
 * <p>冲突检测有两支，必须分开查，别想着一条 SQL 搞定：
 * <ol>
 *   <li>一次性事件：按 {@code specific_date} 精确匹配；</li>
 *   <li>每周重复：按 {@code weekday} 匹配。</li>
 * </ol>
 * 工具层会把两个结果合并后再判断时间区间是否重叠。
 */
public interface UserScheduleMapper extends BaseMapper<UserSchedule> {

    /** 查某一天的一次性事件（考试、宣讲、面试等） */
    @Select("""
            SELECT * FROM user_schedule
             WHERE user_id = #{userId}
               AND specific_date = #{date}
             ORDER BY start_time
            """)
    List<UserSchedule> selectByDate(@Param("userId") Long userId, @Param("date") LocalDate date);

    /**
     * 查每周重复的固定安排（课表等）。
     *
     * @param weekday 1-7，周一到周日
     */
    @Select("""
            SELECT * FROM user_schedule
             WHERE user_id = #{userId}
               AND specific_date IS NULL
               AND weekday = #{weekday}
             ORDER BY start_time
            """)
    List<UserSchedule> selectByWeekday(@Param("userId") Long userId, @Param("weekday") int weekday);
}
