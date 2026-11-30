package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.AgentTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务状态机 Mapper —— <b>整个项目并发安全的关键就在这几个方法里</b>。
 *
 * <p>所有状态迁移都写成「带旧状态条件的 UPDATE」，靠影响行数判断是否抢到：
 * 返回 1 表示这次迁移归你，返回 0 表示状态已被别人改掉，<b>不要重试</b>。
 * 单机环境没有分布式锁，这就是全部的并发防护。
 *
 * <p>方法里的状态字符串是字面量，必须与 {@code TaskStatus} 常量保持一致；
 * 如果哪天加了新状态，记得回来改这里。
 *
 * <p>为什么用注解 SQL 而不是 Wrapper：条件更新是状态机契约的一部分，
 * 写死在这里，Service 层就不可能"忘了加旧状态条件"。
 */
public interface AgentTaskMapper extends BaseMapper<AgentTask> {

    /**
     * 抢占执行权：PENDING → RUNNING。
     * <p>同时写 started_at 与心跳，后续僵尸扫描靠心跳判断线程是否还活着。
     *
     * @return 1 抢到；0 已被别的线程抢走或已进终态
     */
    @Update("""
            UPDATE agent_task
               SET status = 'RUNNING', started_at = #{now}, heartbeat_at = #{now}
             WHERE id = #{id} AND status = 'PENDING'
            """)
    int claimPending(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 挂起等人工：RUNNING → WAITING_CONFIRM。
     * <p>累加 ask_count 用于卡住"无限追问"，expire_at 用于超时回收。
     *
     * @return 1 挂起成功；0 状态已变（可能已被超时任务判失败）
     */
    @Update("""
            UPDATE agent_task
               SET status = 'WAITING_CONFIRM',
                   confirm_question = #{question},
                   ask_count = ask_count + 1,
                   expire_at = #{expireAt},
                   heartbeat_at = #{now}
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int suspendForConfirm(@Param("id") Long id,
                          @Param("question") String question,
                          @Param("expireAt") LocalDateTime expireAt,
                          @Param("now") LocalDateTime now);

    /**
     * 用户补充后唤醒：WAITING_CONFIRM → RUNNING。
     * <p>用户连点两次提交时，第二次会返回 0，Service 应转成 409。
     *
     * @return 1 唤醒成功；0 重复提交或已超时
     */
    @Update("""
            UPDATE agent_task
               SET status = 'RUNNING', user_answer = #{answer}, heartbeat_at = #{now}
             WHERE id = #{id} AND status = 'WAITING_CONFIRM'
            """)
    int wakeUp(@Param("id") Long id, @Param("answer") String answer, @Param("now") LocalDateTime now);

    /**
     * 结案：RUNNING → DONE。
     *
     * @param cardJson 结论卡片 JSON，调用前必须先通过引用校验
     */
    @Update("""
            UPDATE agent_task
               SET status = 'DONE', card_json = #{cardJson},
                   finished_at = #{now}, heartbeat_at = #{now}
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int finish(@Param("id") Long id, @Param("cardJson") String cardJson, @Param("now") LocalDateTime now);

    /**
     * 执行中失败：RUNNING → FAILED。
     *
     * @param errorMsg 见错误码表：step_limit / bad_format / quote_invalid / ambiguous / llm_error …
     */
    @Update("""
            UPDATE agent_task
               SET status = 'FAILED', error_msg = #{errorMsg}, finished_at = #{now}
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int failFromRunning(@Param("id") Long id, @Param("errorMsg") String errorMsg, @Param("now") LocalDateTime now);

    /**
     * 追问超时：WAITING_CONFIRM → FAILED。
     * <p>单独一个方法，因为旧状态不同——用错方法的后果是永远影响 0 行，
     * 任务静默地卡在那里直到有人发现。
     */
    @Update("""
            UPDATE agent_task
               SET status = 'FAILED', error_msg = #{errorMsg}, finished_at = #{now}
             WHERE id = #{id} AND status = 'WAITING_CONFIRM'
            """)
    int failFromConfirm(@Param("id") Long id, @Param("errorMsg") String errorMsg, @Param("now") LocalDateTime now);

    /**
     * 僵尸任务扫描：状态是 RUNNING 但心跳已经过期。
     * <p>说明执行它的线程没了（进程重启 / 线程池被 kill），需要重置回 PENDING 重跑。
     *
     * @param before 心跳早于这个时间即视为僵尸
     */
    @Select("""
            SELECT * FROM agent_task
             WHERE status = 'RUNNING' AND heartbeat_at < #{before}
             ORDER BY heartbeat_at
             LIMIT #{limit}
            """)
    List<AgentTask> selectZombies(@Param("before") LocalDateTime before, @Param("limit") int limit);

    /** 追问超时的任务，交给定时任务批量置 FAILED(timeout) */
    @Select("""
            SELECT * FROM agent_task
             WHERE status = 'WAITING_CONFIRM' AND expire_at < #{now}
             ORDER BY expire_at
             LIMIT #{limit}
            """)
    List<AgentTask> selectConfirmTimeout(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 原子累加步数与心跳保活。
     * 阶段 ③ 短事务中每次执行完单步后调用。
     */
    @Update("""
            UPDATE agent_task
               SET step_cnt = #{stepCnt},
                   heartbeat_at = #{now}
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int updateProgress(@Param("id") Long id,
                       @Param("stepCnt") int stepCnt,
                       @Param("now") LocalDateTime now);

    /**
     * 原子累加引用校验打回次数（独立于 step_cnt，不覆盖主表其他字段）。
     */
    @Update("""
            UPDATE agent_task
               SET quote_reject_cnt = quote_reject_cnt + 1
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int incrementQuoteReject(@Param("id") Long id);

    /**
     * 僵尸任务重置：RUNNING → PENDING。
     * <p>注意仍要带 status 条件，避免扫描与重置之间任务恰好跑完了被误伤。
     *
     * @return 1 重置成功；0 任务已自行进入终态，跳过
     */
    @Update("""
            UPDATE agent_task
               SET status = 'PENDING', started_at = NULL, heartbeat_at = NULL
             WHERE id = #{id} AND status = 'RUNNING'
            """)
    int resetToPending(@Param("id") Long id);

    @Update("""
            UPDATE agent_task
               SET status = 'PENDING',
                   step_cnt = 0,
                   ask_count = 0,
                   quote_reject_cnt = 0,
                   card_json = NULL,
                   error_msg = NULL,
                   confirm_question = NULL,
                   user_answer = NULL,
                   started_at = NULL,
                   finished_at = NULL,
                   heartbeat_at = NULL,
                   expire_at = NULL
             WHERE id = #{id} AND status IN ('DONE','FAILED')
            """)
    int resetForRetry(Long taskId);
}
