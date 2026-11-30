package com.box.common.constant;

import java.util.List;
import java.util.Map;

/**
 * 任务状态常量。
 *
 * <p>库里 {@code agent_task.status} 存的是 VARCHAR，所以这里用 String 常量而不是枚举——
 * 枚举要在 MyBatis 里额外配 TypeHandler，收益不值当。
 *
 * <p><b>用法约定：</b>
 * <ul>
 *   <li>Service / Engine 里判断状态，一律用这里的方法，不要写 {@code "DONE".equals(x)}；</li>
 *   <li>前端要显示的中文，由 {@link #labelOf(String)} 统一给出，不要在前端再写一套映射；</li>
 *   <li>{@code AgentTaskMapper} 里的注解 SQL 目前仍是字面量，改动状态枚举时要同步。</li>
 * </ul>
 *
 * <p><b>状态流转（详见 WORKFLOW.md 第二章）：</b>
 * <pre>
 *   PENDING --claim--> RUNNING
 *   RUNNING --ASK_USER--> WAITING_CONFIRM --wakeUp--> RUNNING
 *   RUNNING --finish--> DONE
 *   RUNNING --失败/熔断--> FAILED
 *   WAITING_CONFIRM --超时--> FAILED
 * </pre>
 */
public final class TaskStatus {

    /** 已入库，排队待执行 */
    public static final String PENDING = "PENDING";

    /** 有工作线程正在推进（占用线程，靠心跳保活） */
    public static final String RUNNING = "RUNNING";

    /** 已挂起，等用户补充信息（不占用线程） */
    public static final String WAITING_CONFIRM = "WAITING_CONFIRM";

    /** 已产出结论卡片且引用校验通过 */
    public static final String DONE = "DONE";

    /** 熔断 / 超时 / 引用无效 / 歧义过多 */
    public static final String FAILED = "FAILED";

    /** 全部合法状态，用于入参校验 */
    public static final List<String> ALL = List.of(PENDING, RUNNING, WAITING_CONFIRM, DONE, FAILED);

    /** 中文展示文案，前端直接取，避免维护两套映射 */
    private static final Map<String, String> LABELS = Map.of(
            PENDING, "排队中",
            RUNNING, "推理中",
            WAITING_CONFIRM, "等你确认",
            DONE, "已完成",
            FAILED, "失败"
    );

    /**
     * 是否终态。
     * <p>终态不可再被 worker 推进；重跑必须显式重置状态，不能靠再投递一次。
     */
    public static boolean isTerminal(String status) {
        return DONE.equals(status) || FAILED.equals(status);
    }

    /** 是否占用工作线程（只有 RUNNING 占）；用于监控线程池是否被挂起任务拖住 */
    public static boolean isOccupyingThread(String status) {
        return RUNNING.equals(status);
    }

    /** 是否合法状态；非法值一律当作数据异常处理，不要静默放行 */
    public static boolean isValid(String status) {
        return ALL.contains(status);
    }

    /**
     * 取中文文案。未知状态原样返回（便于排障时一眼看出脏数据），null 返回空串。
     */
    public static String labelOf(String status) {
        if (status == null) {
            return "";
        }
        return LABELS.getOrDefault(status, status);
    }

    private TaskStatus() {
        // 常量类，禁止实例化
    }
}
