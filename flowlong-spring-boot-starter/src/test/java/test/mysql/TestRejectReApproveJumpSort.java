/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package test.mysql;

import com.aizuda.bpm.engine.core.enums.TaskType;
import com.aizuda.bpm.engine.entity.FlwTask;
import com.aizuda.bpm.engine.entity.FlwTaskActor;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 测试驳回到多人审批节点后的重新审批
 * <p>
 * 模型：发起人 → 多人审批 k002 [test001, test003] → 审批B k003 (test002) → 审批C k004 (test005)，k002 分别为票签、顺序签、会签
 * </p>
 */
public class TestRejectReApproveJumpSort extends MysqlTest {

    /**
     * 审批B（rejectStart = 2）驳回到票签 k002 [test001 权重 30, test003 权重 70]，票签重新通过后才跳回 审批B
     */
    @Test
    public void testVoteSignLanding() {
        processId = this.deployByResource("test/voteSignRejectReApprove.json", testCreator);
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            // 首次审批：test001（30）同意未达到通过权重，继续等 test003
            this.executeTask(instanceId, testCreator);
            Assertions.assertEquals(Collections.singletonList("k002:test003"), activeTaskActors(instanceId));
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));

            // 审批B 驳回到票签
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k003"), "k002", test2Creator);
            Assertions.assertEquals(Arrays.asList("k002:test001", "k002:test003"), activeTaskActors(instanceId));

            // 重新审批：test001（30）同意仍未达到通过权重，应继续等 test003
            this.executeTask(instanceId, testCreator);
            Assertions.assertEquals(Collections.singletonList("k002:test003"), activeTaskActors(instanceId));
        });
    }

    /**
     * 票签落点：test001、test003 先后重新审批后，审批B 只应重新创建一次（不应先被跳回创建、再被残留票签任务跳回时归档重建）
     */
    @Test
    public void testVoteSignLandingRemainingTask() {
        processId = this.deployByResource("test/voteSignRejectReApprove.json", testCreator);
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator);
            this.executeTask(instanceId, test3Creator);
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k003"), "k002", test2Creator);

            this.executeTask(instanceId, testCreator);
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));

            // 被跳回创建后又被归档的 审批B 任务数
            long archived = flowLongEngine.queryService().getHisTasksByInstanceId(instanceId).orElse(Collections.emptyList()).stream()
                    .filter(t -> "k003".equals(t.getTaskKey()) && TaskType.reApproveJump.eq(t.getTaskType())).count();
            Assertions.assertEquals(0, archived);

            this.executeTask(instanceId, test2Creator);
            Assertions.assertEquals(Collections.singletonList("k004:test005"), activeTaskActors(instanceId));
        });
    }

    /**
     * 审批B（rejectStart = 2 回到驳回节点）驳回到顺序签 k002，顺序签全部人员重新审批后才跳回 审批B
     */
    @Test
    public void testSortSignLanding() {
        processId = this.deployByResource("test/sortSignRejectReApprove.json", testCreator);
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator);
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));

            // 审批B 驳回到顺序签
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k003"), "k002", test2Creator);
            Assertions.assertEquals(Collections.singletonList("k002:test001"), activeTaskActors(instanceId));

            // 顺序签第一人重新审批，应轮到第二人
            this.executeTask(instanceId, testCreator);
            Assertions.assertEquals(Collections.singletonList("k002:test003"), activeTaskActors(instanceId));

            // 第二人完成后才跳回审批B；重新审批跳转完成后应继续到审批C
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));
            this.executeTask(instanceId, test2Creator);
            Assertions.assertEquals(Collections.singletonList("k004:test005"), activeTaskActors(instanceId));
        });
    }

    /**
     * 对照：落点为会签，全部会签人重新审批后才跳回 审批B
     */
    @Test
    public void testCountersignLanding() {
        processId = this.deployByResource("test/countersignRejectReApprove.json", testCreator);
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator);
            this.executeTask(instanceId, test3Creator);
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k003"), "k002", test2Creator);
            Assertions.assertEquals(Arrays.asList("k002:test001", "k002:test003"), activeTaskActors(instanceId));

            this.executeTask(instanceId, testCreator);
            Assertions.assertEquals(Collections.singletonList("k002:test003"), activeTaskActors(instanceId));
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));
        });
    }

    /**
     * 对照：落点为顺序签，审批B 为 rejectStart = 1 继续往下执行，顺序签依次重新审批
     */
    @Test
    public void testSortSignLandingContinue() {
        processId = this.deployByResource("test/sortSignRejectContinue.json", testCreator);
        flowLongEngine.startInstanceById(processId, test6Creator).ifPresent(instance -> {
            Long instanceId = instance.getId();
            this.executeTask(instanceId, testCreator);
            this.executeTask(instanceId, test3Creator);
            flowLongEngine.executeRejectTask(activeTask(instanceId, "k003"), "k002", test2Creator);
            Assertions.assertEquals(Collections.singletonList("k002:test001"), activeTaskActors(instanceId));

            this.executeTask(instanceId, testCreator);
            Assertions.assertEquals(Collections.singletonList("k002:test003"), activeTaskActors(instanceId));
            this.executeTask(instanceId, test3Creator);
            Assertions.assertEquals(Collections.singletonList("k003:test002"), activeTaskActors(instanceId));
        });
    }

    private FlwTask activeTask(Long instanceId, String taskKey) {
        return flowLongEngine.queryService().getActiveTasksByInstanceId(instanceId).orElse(Collections.emptyList())
                .stream().filter(t -> taskKey.equals(t.getTaskKey())).findFirst().orElseThrow(IllegalStateException::new);
    }

    /**
     * 当前待办任务及参与者，格式 taskKey:actorId
     */
    private List<String> activeTaskActors(Long instanceId) {
        List<String> list = new ArrayList<>();
        for (FlwTask flwTask : flowLongEngine.queryService().getActiveTasksByInstanceId(instanceId).orElse(Collections.emptyList())) {
            for (FlwTaskActor fta : flowLongEngine.queryService().getTaskActorsByTaskId(flwTask.getId())) {
                list.add(flwTask.getTaskKey() + ":" + fta.getActorId());
            }
        }
        Collections.sort(list);
        return list;
    }
}
