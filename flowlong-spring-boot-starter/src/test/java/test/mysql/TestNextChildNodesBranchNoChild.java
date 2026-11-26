/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.FlowLongEngine;
import com.aizuda.bpm.engine.core.Execution;
import com.aizuda.bpm.engine.model.ModelHelper;
import com.aizuda.bpm.engine.model.NodeModel;
import com.aizuda.bpm.engine.model.ProcessModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 测试获取下一个节点，并行分支、包容分支路由自身不存在子节点
 */
public class TestNextChildNodesBranchNoChild extends TestModel {

    @Autowired
    protected FlowLongEngine flowLongEngine;

    /**
     * 并行、包容路由位于条件分支内且自身不存在子节点，分支内最后一个节点的下一个节点应为条件路由的子节点
     */
    @Test
    public void testBranchRouteNoChildNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesBranchNoChild.json");

        // 条件1 并行分支 审批A 下一个节点为 审批D
        Assertions.assertEquals(Collections.singletonList("k009"), nextNodeKeys(processModel, "k004", 5));

        // 默认条件 包容分支 审批C 下一个节点为 审批D
        Assertions.assertEquals(Collections.singletonList("k009"), nextNodeKeys(processModel, "k007", 2));
    }

    /**
     * 并行、包容路由的子节点即当前节点，不能返回当前节点自身
     */
    @Test
    public void testJoinNodeIsCurrentNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesJoinSelf.json");

        // 并行汇合后 审批D 的下一个节点为包容分支内 审批C
        Assertions.assertEquals(Collections.singletonList("k007"), nextNodeKeys(processModel, "k005", 2));

        // 包容汇合后 审批F 为最后一个节点
        Assertions.assertEquals(Collections.emptyList(), nextNodeKeys(processModel, "k009", 2));

        // 并行汇合后 审批D 为最后一个节点
        processModel = getProcessModel("test/nextChildNodesParallelJoinSelf.json");
        Assertions.assertEquals(Collections.emptyList(), nextNodeKeys(processModel, "k005", 2));
    }

    private List<String> nextNodeKeys(ProcessModel processModel, String nodeKey, int day) {
        Map<String, Object> args = new HashMap<>();
        args.put("day", day);
        List<NodeModel> nodeModels = ModelHelper.getNextChildNodes(flowLongEngine.getContext(), new Execution(testCreator, args),
                processModel.getNodeConfig(), nodeKey);
        return nodeModels.stream().map(t -> null == t ? null : t.getNodeKey()).collect(Collectors.toList());
    }
}
