package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.AgentStep;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 执行轨迹 Mapper。
 *
 * <p>这张表是"可恢复执行"的地基：挂起唤醒、进程重启后，
 * 都要靠它把历史重建回 messages。所以查询必须<b>严格按 seq 升序</b>，
 * 顺序错了模型看到的世界就乱了。
 */
public interface AgentStepMapper extends BaseMapper<AgentStep> {

    /**
     * 取当前最大步号。
     * <p>用于续跑时计算下一轮 step 编号；新任务返回 0。
     */
    @Select("SELECT COALESCE(MAX(seq), 0) FROM agent_step WHERE task_id = #{taskId}")
    int selectMaxSeq(@Param("taskId") Long taskId);

    /**
     * 按步号升序取全部轨迹，用于重建对话历史与前端展示推理过程。
     */
    @Select("""
            SELECT * FROM agent_step
             WHERE task_id = #{taskId}
             ORDER BY seq ASC
            """)
    List<AgentStep> selectByTaskIdAsc(@Param("taskId") Long taskId);
}
