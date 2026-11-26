/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import org.junit.jupiter.api.Test;

/**
 * 测试并行分支创建任务时被自动完成（{@link test.mysql.config.TestTaskListener} 自动跳过 approveSelf = 1）
 */
public class TestParallelAutoSkipBranch extends MysqlTest {

    @Test
    public void test() {
        processId = this.deployByResource("test/parallelAutoSkipBranch.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            Long instanceId = instance.getId();

            // 审批A 由发起人 test001 处理自动跳过，并行分支 2 审批B 未完成，不能执行 审批D
            assertEqualsActiveTaskKeys(instanceId, "k004");

            // 审批B 完成，执行 审批D 且只创建一次
            this.executeTaskByKey(instanceId, test2Creator, "k004");
            assertEqualsActiveTaskKeys(instanceId, "k005");
        });
    }

    /**
     * 并行分支 1 审批A 自动跳过后继续创建分支内 审批A2，并行分支 2 审批B 自动跳过，等待 审批A2 完成
     */
    @Test
    public void testBranchNextNode() {
        processId = this.deployByResource("test/parallelAutoSkipBranch02.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            assertEqualsActiveTaskKeys(instanceId, "k006");

            // 审批A2 完成，执行 审批D
            this.executeTaskByKey(instanceId, test4Creator, "k006");
            assertEqualsActiveTaskKeys(instanceId, "k005");
        });
    }

    /**
     * 全部并行分支均自动跳过，审批D 只创建一次
     */
    @Test
    public void testAllBranch() {
        processId = this.deployByResource("test/parallelAutoSkipAllBranch.json", testCreator);
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(t ->
                        assertEqualsActiveTaskKeys(t.getId(), "k005"));
    }

}
