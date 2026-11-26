/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.entity.FlwTask;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 测试并行分支跳转时归档任务范围
 */
public class TestParallelJumpScope extends MysqlTest {

    /**
     * 嵌套并行，外层分支 2 审批B 驳回到并行之前的 审批X，外层分支 1 内层并行汇合后的 审批A3 也需归档
     */
    @Test
    public void testNestedParallelReject() {
        processId = this.deployByResource("test/nestedParallelJump.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTaskByKey(instanceId, test2Creator, "k002");
            this.executeTaskByKey(instanceId, test3Creator, "k005");
            this.executeTaskByKey(instanceId, test4Creator, "k006");
            Assertions.assertEquals(Arrays.asList("k007", "k008"), activeTaskKeys(instanceId));

            // 审批B 驳回到 审批X
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k008"), "k002", test6Creator);
            Assertions.assertEquals(Collections.singletonList("k002"), activeTaskKeys(instanceId));
        });
    }

    /**
     * 并行分支 1 内 审批A2（rejectStart = 2）驳回到 审批A，审批A 重新审批后跳回 审批A2，不影响并行分支 2 的 审批B
     */
    @Test
    public void testReApproveJumpInParallel() {
        processId = this.deployByResource("test/parallelReApproveJump.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTaskByKey(instanceId, test2Creator, "k003");
            Assertions.assertEquals(Arrays.asList("k004", "k005"), activeTaskKeys(instanceId));

            // 审批A2 驳回到 审批A，审批B 保留
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k004"), "k003", test3Creator);
            Assertions.assertEquals(Arrays.asList("k003", "k005"), activeTaskKeys(instanceId));

            // 审批A 重新审批，跳回 审批A2，审批B 保留
            this.executeTaskByKey(instanceId, test2Creator, "k003");
            Assertions.assertEquals(Arrays.asList("k004", "k005"), activeTaskKeys(instanceId));
        });
    }

    private FlwTask activeTask(Long instanceId, String taskKey) {
        return flowLongEngine.queryService().getActiveTasksByInstanceId(instanceId).orElse(Collections.emptyList())
                .stream().filter(t -> taskKey.equals(t.getTaskKey())).findFirst().orElseThrow(IllegalStateException::new);
    }

    private List<String> activeTaskKeys(Long instanceId) {
        return flowLongEngine.queryService().getActiveTasksByInstanceId(instanceId).orElse(Collections.emptyList())
                .stream().map(FlwTask::getTaskKey).sorted().collect(Collectors.toList());
    }
}
