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
 * 测试获取下一个节点，分支内最后一个审批节点的父节点为抄送节点
 */
public class TestNextChildNodesAfterCc extends TestModel {

    @Autowired
    protected FlowLongEngine flowLongEngine;

    @Test
    public void testParentIsCcNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesAfterCc.json");

        Map<String, Object> args = new HashMap<>();
        args.put("day", 5);
        List<NodeModel> nodeModels = ModelHelper.getNextChildNodes(flowLongEngine.getContext(), new Execution(testCreator, args),
                processModel.getNodeConfig(), "k004");

        // 条件1 抄送 -> 审批B，审批B 的下一个节点为条件路由的子节点 审批D
        Assertions.assertEquals(Collections.singletonList("k006"), nodeModels.stream().map(NodeModel::getNodeKey).collect(Collectors.toList()));
    }
}
