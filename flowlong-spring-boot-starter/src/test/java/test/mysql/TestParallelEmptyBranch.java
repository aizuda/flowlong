/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.entity.FlwTask;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 测试并行分支最后一个分支不存在子节点
 */
public class TestParallelEmptyBranch extends MysqlTest {

    /**
     * 并行分支 2 为空，需等待 审批A 完成后再执行汇合后的 审批D
     */
    @Test
    public void testLastBranchEmpty() {
        processId = this.deployByResource("test/parallelLastBranchEmpty.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            Assertions.assertEquals(Collections.singletonList("k003"), activeTaskKeys(instanceId));

            // 审批A 完成，执行 审批D
            this.executeTaskByKey(instanceId, test2Creator, "k003");
            Assertions.assertEquals(Collections.singletonList("k004"), activeTaskKeys(instanceId));
        });
    }

    /**
     * 并行路由位于条件分支内且不存在子节点，并行分支 2 为空
     */
    @Test
    public void testLastBranchEmptyInCondition() {
        processId = this.deployByResource("test/parallelLastBranchEmptyInCondition.json", testCreator);
        Map<String, Object> args = new HashMap<>();
        args.put("day", 5);
        flowLongEngine.startInstanceById(processId, testCreator, args).ifPresent(instance -> {
            Long instanceId = instance.getId();
            Assertions.assertEquals(Collections.singletonList("k004"), activeTaskKeys(instanceId));

            // 审批A 完成，执行条件路由子节点 审批D
            this.executeTaskByKey(instanceId, test2Creator, "k004");
            Assertions.assertEquals(Collections.singletonList("k006"), activeTaskKeys(instanceId));
        });
    }

    private List<String> activeTaskKeys(Long instanceId) {
        return flowLongEngine.queryService().getActiveTasksByInstanceId(instanceId).orElse(Collections.emptyList())
                .stream().map(FlwTask::getTaskKey).sorted().collect(Collectors.toList());
    }
}
