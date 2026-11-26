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
 * 测试获取下一个节点，包容分支命中不存在子节点的分支
 */
public class TestNextChildNodesInclusiveEmpty extends TestModel {

    @Autowired
    protected FlowLongEngine flowLongEngine;

    @Test
    public void testInclusiveEmptyBranch() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesInclusiveEmpty.json");

        // 命中 包容条件1 和空的 包容条件2，下一个节点只有 审批B
        Assertions.assertEquals(Collections.singletonList("k005"), nextNodeKeys(processModel, "k002", 6));

        // 只命中空的 包容条件2，包容路由无子节点，下一个节点为条件路由的子节点 审批D
        Assertions.assertEquals(Collections.singletonList("k008"), nextNodeKeys(processModel, "k002", 5));
    }

    private List<String> nextNodeKeys(ProcessModel processModel, String nodeKey, int day) {
        Map<String, Object> args = new HashMap<>();
        args.put("day", day);
        List<NodeModel> nodeModels = ModelHelper.getNextChildNodes(flowLongEngine.getContext(), new Execution(testCreator, args),
                processModel.getNodeConfig(), nodeKey);
        return nodeModels.stream().map(t -> null == t ? null : t.getNodeKey()).collect(Collectors.toList());
    }
}
