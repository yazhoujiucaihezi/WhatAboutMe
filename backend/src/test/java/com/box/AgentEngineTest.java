package com.box;

import com.box.agent.AgentEngine;
import com.box.entity.AgentTask;
import com.box.mapper.AgentTaskMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
public class AgentEngineTest {

    @Autowired
    private AgentEngine agentEngine;

    @Autowired
    private AgentTaskMapper taskMapper;

    @Autowired
    private com.box.service.DataInitializerService dataInitializerService;

    @Test
    void testReset30() {
        int count = dataInitializerService.resetAllAndGenerate30();
        System.out.println("====== 成功初始化 30 题，count = " + count + " ======");
    }

    @Test
    void testRunLoop() throws Exception {
        // 查找或选取一个可执行的任务 ID（优先找第一条任务）
        List<AgentTask> tasks = taskMapper.selectList(null);
        if (tasks.isEmpty()) {
            System.out.println("====== 数据库中暂无任务，请先通过前端或接口投递一条任务 ======");
            return;
        }

        Long taskId = tasks.get(0).getId();
        System.out.println("====== 开始对任务 #" + taskId + " 执行推理引擎 runLoop ======");

        agentEngine.runLoop(taskId);

        AgentTask afterTask = taskMapper.selectById(taskId);
        System.out.println("====== 引擎执行结束，当前任务状态：" + afterTask.getStatus() + " ======");
        System.out.println("====== 最终结论卡片：" + afterTask.getCardJson() + " ======");

        assertNotNull(afterTask.getStatus());
    }
}
