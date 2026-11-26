package test.mysql;

import com.aizuda.bpm.engine.FlowLongEngine;
import com.aizuda.bpm.engine.model.ProcessModel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;

public class TestNextChildNodes extends TestModel {

    @Autowired
    protected FlowLongEngine flowLongEngine;

    @Test
    public void testNextChildNodes() {
        ProcessModel processModel = getProcessModel("test/testNextChildNodes.json");
        processModel.buildParentNode(processModel.getNodeConfig());

        assertEquals(processModel, "flk1733380944015", "flk1733396309547");
        assertEquals(processModel, "flk1733396309547", "flk1733380972879");
        assertEquals(processModel, "flk1733380972879", "flk1733446929109");

        assertEqualsNextNodeKeys(processModel, "flk1733380972879", new HashMap<String, Object>(){{
            put("www", "11");
        }}, "flk1733446923640");

        // 下一步执行到并行分支
        assertEquals(processModel, "flk1733446929109", "flk1733446908604", "flk1733446912655");
        assertEquals(processModel, "flk1733446912655", "flk1733446917296");

        // 路由分支
        assertEqualsNextNodeKeys(processModel, "flk1733446917296", new HashMap<String, Object>(){{
            put("rrr", "11");
        }}, "flk1733446923640");
        // 路由分支跳过，包容分支默认线跳过
        assertEqualsNextNodeKeys(processModel, "flk1733446917296", new HashMap<String, Object>(){{
            put("rrr", "333");
        }}, "flk1733658019276");

        // 跳过路由分支，包容分支执行默认条件
        assertEquals(processModel, "flk1733446917296", "flk1733658019276");

        // 包容分支
        assertEqualsNextNodeKeys(processModel, "flk1733446917296", new HashMap<String, Object>(){{
            put("bbb", "11");
        }}, "flk1733658095760");

        assertEquals(processModel, "flk1733658095760", "flk1733658019276");

        // 结束
        assertEquals(processModel, "flk1733658095760", "flk1733658019276");
        assertEquals(processModel, "flk1733658019276");
    }

    private void assertEquals(ProcessModel processModel, String nodeKey, String ...nextNodeKey) {
        assertEqualsNextNodeKeys(processModel, nodeKey, null, nextNodeKey);
    }

    @Test
    public void testNextChildNodes02() {
        ProcessModel processModel = getProcessModel("test/testNextChildNodes02.json");
        processModel.buildParentNode(processModel.getNodeConfig());

        assertEqualsNextNodeKeys(processModel, "flk1768636083320", new HashMap<String, Object>(){{
            put("num", 5);
        }}, "flk1766969663616");

        assertEqualsNextNodeKeys(processModel, "flk1768636135092", new HashMap<String, Object>(){{
            put("num", 6);
        }}, "flk1766969663616");
    }

    @Test
    public void testNextChildNodes03() {
        ProcessModel processModel = getProcessModel("test/testNextChildNodes03.json");
        processModel.buildParentNode(processModel.getNodeConfig());

        assertEqualsNextNodeKeys(processModel, "flk1766969661236", new HashMap<String, Object>(){{
            put("num", 5);
        }}, "flk1768636083320");

        assertEqualsNextNodeKeys(processModel, "flk1766969661236", new HashMap<String, Object>(){{
            put("num", 6);
        }}, "flk1766969663616");
    }

    @Test
    public void testParentIsCcNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesAfterCc.json");

        // 条件1 抄送 -> 审批B，审批B 的下一个节点为条件路由的子节点 审批D
        assertEqualsNextNodeKeys(processModel, "k004", 5, "k006");
    }

    /**
     * 并行、包容路由位于条件分支内且自身不存在子节点，分支内最后一个节点的下一个节点应为条件路由的子节点
     */
    @Test
    public void testBranchRouteNoChildNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesBranchNoChild.json");

        // 条件1 并行分支 审批A 下一个节点为 审批D
        assertEqualsNextNodeKeys(processModel, "k004", 3, "k009");

        // 默认条件 包容分支 审批C 下一个节点为 审批D
        assertEqualsNextNodeKeys(processModel, "k007", 2, "k009");
    }

    /**
     * 并行、包容路由的子节点即当前节点，不能返回当前节点自身
     */
    @Test
    public void testJoinNodeIsCurrentNode() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesJoinSelf.json");

        // 并行汇合后 审批D 的下一个节点为包容分支内 审批C
        assertEqualsNextNodeKeys(processModel, "k005", 3, "k007");

        // 包容汇合后 审批F 为最后一个节点
        assertEqualsNextNodeKeys(processModel, "k009", 2);

        // 并行汇合后 审批D 为最后一个节点
        processModel = getProcessModel("test/nextChildNodesParallelJoinSelf.json");
        assertEqualsNextNodeKeys(processModel, "k005", 2);
    }

    @Test
    public void testInclusiveEmptyBranch() {
        ProcessModel processModel = getProcessModel("test/nextChildNodesInclusiveEmpty.json");

        // 命中 包容条件1 和空的 包容条件2，下一个节点只有 审批B
        assertEqualsNextNodeKeys(processModel, "k002", 6, "k005");

        // 只命中空的 包容条件2，包容路由无子节点，下一个节点为条件路由的子节点 审批D
        assertEqualsNextNodeKeys(processModel, "k002", 5, "k008");
    }

    private void assertEqualsNextNodeKeys(ProcessModel processModel, String nodeKey, int day, String ... nextNodeKeys) {
        assertEqualsNextNodeKeys(processModel, nodeKey, new HashMap<String, Object>(){{
            put("day", day);
        }}, nextNodeKeys);
    }
}
