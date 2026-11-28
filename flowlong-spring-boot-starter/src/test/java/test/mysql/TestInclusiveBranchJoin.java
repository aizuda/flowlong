/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.FlowDataTransfer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * 测试包容分支汇合：命中的分支未全部完成前，不执行汇合后的节点
 * <p>
 * 模型：发起人 → 包容路由 k002 {包容条件1 (day > 1)；包容条件2 (day > 2)；默认条件（空）} → 审批D k004 (test005)，以 day = 5 启动两个条件都满足
 * </p>
 */
public class TestInclusiveBranchJoin extends MysqlTest {

    @BeforeEach
    public void before() {
        // 发起流程后 FlowDataTransfer 线程变量未释放（另见单独的 issue），用例之间先清理
        FlowDataTransfer.remove();
    }

    /**
     * 包容条件1：立即触发器；包容条件2：审批A
     */
    @Test
    public void testTriggerBranchFirst() {
        this.assertWaitJoin("test/inclusiveTriggerBranch.json");
    }

    /**
     * 包容条件1：审批A；包容条件2：空分支
     */
    @Test
    public void testEmptyBranchLast() {
        this.assertWaitJoin("test/inclusiveEmptyBranchLast.json");
    }

    /**
     * 包容条件1：空分支；包容条件2：审批A
     */
    @Test
    public void testEmptyBranchFirst() {
        this.assertWaitJoin("test/inclusiveEmptyBranchFirst.json");
    }

    /**
     * 上游已有模型 nextChildNodesInclusiveEmpty.json（包容路由在条件分支内且无子节点），day = 6 命中 包容条件1（审批B）与空的 包容条件2，
     * TestNextChildNodes.testInclusiveEmptyBranch 预测审批A 的下一个节点只有 审批B k005
     */
    @Test
    public void testNestedEmptyBranch() {
        processId = this.deployByResource("test/nextChildNodesInclusiveEmpty.json", testCreator);
        Map<String, Object> args = new HashMap<>();
        args.put("day", 6);
        flowLongEngine.startInstanceById(processId, test6Creator, args).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTaskByKey(instanceId, test2Creator, "k002");
            this.assertEqualsActiveTaskKeys(instanceId, "k005");
        });
    }

    /**
     * 对照：包容条件1：审批A；包容条件2：立即触发器
     */
    @Test
    public void testTriggerBranchLast() {
        this.assertWaitJoin("test/inclusiveTriggerBranchLast.json");
    }

    /**
     * 对照：包容条件1：抄送；包容条件2：审批A
     */
    @Test
    public void testCcBranchFirst() {
        this.assertWaitJoin("test/inclusiveCcBranch.json");
    }

    /**
     * 对照：并行分支1：立即触发器；并行分支2：审批A
     */
    @Test
    public void testParallelTriggerBranchFirst() {
        this.assertWaitJoin("test/parallelTriggerBranch.json");
    }

    /**
     * 对照：并行分支1：空分支；并行分支2：审批A
     */
    @Test
    public void testParallelEmptyBranchFirst() {
        this.assertWaitJoin("test/parallelEmptyBranchFirst.json");
    }

    /**
     * 启动后只有 审批A 待办；审批A 完成后执行 审批D
     */
    private void assertWaitJoin(String resource) {
        processId = this.deployByResource(resource, testCreator);
        Map<String, Object> args = new HashMap<>();
        args.put("day", 5);
        flowLongEngine.startInstanceById(processId, test6Creator, args).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.assertEqualsActiveTaskKeys(instanceId, "k003");

            this.executeTaskByKey(instanceId, test2Creator, "k003");
            this.assertEqualsActiveTaskKeys(instanceId, "k004");
        });
    }
}