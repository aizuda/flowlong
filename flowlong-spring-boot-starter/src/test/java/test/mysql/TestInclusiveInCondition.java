/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * 测试条件分支内的包容分支，包容分支未全部完成时需要等待汇合
 */
public class TestInclusiveInCondition extends MysqlTest {

    @Test
    public void test() {
        processId = this.deployByResource("test/inclusiveInCondition.json", testCreator);
        Map<String, Object> args = new HashMap<>();
        args.put("day", 5);
        flowLongEngine.startInstanceById(processId, testCreator, args).ifPresent(instance -> {
            Long instanceId = instance.getId();

            // 命中 包容条件1、包容条件2
            assertEqualsActiveTaskKeys(instanceId, "k004", "k005");

            // 审批B 完成，等待 审批C 完成后汇合
            this.executeTaskByKey(instanceId, test2Creator, "k004");
            assertEqualsActiveTaskKeys(instanceId, "k005");

            // 审批C 完成，执行包容路由子节点 审批D
            this.executeTaskByKey(instanceId, test3Creator, "k005");
            assertEqualsActiveTaskKeys(instanceId, "k006");

            // 审批D 完成，执行条件路由子节点 审批E
            this.executeTaskByKey(instanceId, test4Creator, "k006");
            assertEqualsActiveTaskKeys(instanceId, "k008");
        });
    }
}
