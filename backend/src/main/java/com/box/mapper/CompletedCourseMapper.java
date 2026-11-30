package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.CompletedCourse;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 已修课程 Mapper。
 *
 * <p>额外提供一个按课程名模糊查询的方法，供 Agent 的
 * {@code query_completed_courses} 工具调用。
 *
 * <p>为什么不用 Wrapper 而写注解 SQL：这个查询是"工具契约"的一部分，
 * 把 LIMIT 和 LIKE 的写法固在 Mapper 里，工具层就不用关心分页细节。
 */
public interface CompletedCourseMapper extends BaseMapper<CompletedCourse> {

    /**
     * 按课程名关键词模糊查询某个学生的已修记录。
     *
     * @param userId  学生档案 ID（必须带，否则会跨学生串数据）
     * @param keyword 课程名关键词，如"数据结构"
     * @param limit   最多返回条数，防止模型一次拉太多撑爆上下文
     * @return 匹配的课程记录，按学期倒序
     */
    @Select("""
            SELECT * FROM completed_course
             WHERE user_id = #{userId}
               AND course_name LIKE CONCAT('%', #{keyword}, '%')
             ORDER BY term DESC
             LIMIT #{limit}
            """)
    List<CompletedCourse> searchByKeyword(@Param("userId") Long userId,
                                          @Param("keyword") String keyword,
                                          @Param("limit") int limit);

    /**
     * 统计该学生是否有不及格记录（{@code is_pass = 0}）。
     *
     * <p>用于给模型补充"是否有挂科"这个派生字段——档案表里刻意不存，
     * 保证单一事实来源。
     */
    @Select("SELECT COUNT(1) FROM completed_course WHERE user_id = #{userId} AND is_pass = 0")
    int countFailed(@Param("userId") Long userId);
}
