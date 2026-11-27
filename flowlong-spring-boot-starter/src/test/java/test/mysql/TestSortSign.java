/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

/**
 * 测试按顺序依次审批流程
 *
 * @author 青苗
 */
@Slf4j
public class TestSortSign extends MysqlTest {

    @BeforeEach
    public void before() {
        processId = this.deployByResource("test/sortSign.json", testCreator);
    }

    @Test
    public void test() {
        // 启动指定流程定义ID启动流程实例
        flowLongEngine.startInstanceById(processId, testCreator).ifPresent(instance -> {

            // 会签审批人001【审批】，执行转办、任务交给 test2 处理
            this.executeTask(instance.getId(), testCreator, flwTask -> flowLongEngine.taskService()
                    .transferTask(flwTask.getId(), testCreator, test2Creator));

            // 被转办人 test2 审批
            this.executeTask(instance.getId(), test2Creator);

            // test3 领导审批同意
            this.executeActiveTasks(instance.getId(), test3Creator);

            // 抄送人力资源，流程自动结束

        });
    }

    /**
     * 转办 test001 -> test002 后 test002 离职转办给 test004，test004 审批后应轮到 test003
     */
    @Test
    public void testTransferThenResign() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator, t -> flowLongEngine.taskService().transferTask(t.getId(), testCreator, test2Creator));
            flowLongEngine.taskService().transferTask(test2Creator, test4Creator);
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * 委派 test001 -> test002 后 test002 离职转办给 test004，test004 审批后应轮到 test003
     */
    @Test
    public void testDelegateThenResign() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator, t -> flowLongEngine.taskService().delegateTask(t.getId(), testCreator, test2Creator));
            flowLongEngine.taskService().transferTask(test2Creator, test4Creator);
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * 离职转办两次 test001 -> test002 -> test004，test004 审批后应轮到 test003
     */
    @Test
    public void testResignTwice() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            flowLongEngine.taskService().transferTask(testCreator, test2Creator);
            flowLongEngine.taskService().transferTask(test2Creator, test4Creator);
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * 转办两次 test001 -> test002 -> test004，test004 审批后应轮到 test003
     */
    @Test
    public void testTransferTwice() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator, t -> flowLongEngine.taskService().transferTask(t.getId(), testCreator, test2Creator));
            this.executeTask(instanceId, test2Creator, t -> flowLongEngine.taskService().transferTask(t.getId(), test2Creator, test4Creator));
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * 离职转办一次 test001 -> test004，test004 审批后应轮到 test003
     */
    @Test
    public void testResignOnce() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            flowLongEngine.taskService().transferTask(testCreator, test4Creator);
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * test001 指定代理人 test002 后离职转办给 test004，test004 审批后应轮到 test003
     */
    @Test
    public void testAgentThenResign() {
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator, t -> flowLongEngine.taskService().agentTask(t.getId(), testCreator, Collections.singletonList(test2Creator)));
            flowLongEngine.taskService().transferTask(testCreator, test4Creator);
            this.assertResignTransferNext(instanceId);
        });
    }

    /**
     * test004 审批后仍在 领导审批 节点，由 test003 继续审批
     */
    private void assertResignTransferNext(Long instanceId) {
        this.executeTask(instanceId, test4Creator);
        this.assertEqualsActiveTaskKeys(instanceId, "k003");
        this.executeTask(instanceId, test3Creator);
        this.assertEqualsActiveTaskKeys(instanceId);
    }
}
