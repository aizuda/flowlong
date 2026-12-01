/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package com.aizuda.bpm.engine.core;

import com.aizuda.bpm.engine.FlowDataTransfer;
import com.aizuda.bpm.engine.FlowLongEngine;
import com.aizuda.bpm.engine.RuntimeService;
import com.aizuda.bpm.engine.assist.Assert;
import com.aizuda.bpm.engine.assist.ObjectUtils;
import com.aizuda.bpm.engine.core.enums.*;
import com.aizuda.bpm.engine.entity.*;
import com.aizuda.bpm.engine.model.ModelHelper;
import com.aizuda.bpm.engine.model.NodeAssignee;
import com.aizuda.bpm.engine.model.NodeModel;
import com.aizuda.bpm.engine.model.ProcessModel;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 基本的流程引擎实现类
 *
 * <p>
 * <a href="https://aizuda.com">官网</a>尊重知识产权，不允许非法使用，后果自负
 * </p>
 *
 * @author hubin
 * @since 1.0
 */
@Slf4j
public class FlowLongEngineImpl implements FlowLongEngine {
    /**
     * 配置对象
     */
    protected FlowLongContext flowLongContext;

    @Override
    public FlowLongEngine configure(FlowLongContext flowLongContext) {
        this.flowLongContext = flowLongContext;
        return this;
    }

    @Override
    public FlowLongContext getContext() {
        return this.flowLongContext;
    }

    /**
     * 根据流程定义ID，创建人，参数列表启动流程实例
     */
    @Override
    public Optional<FlwInstance> startInstanceById(Long id, FlowCreator flowCreator, Map<String, Object> args, boolean saveAsDraft, Consumer<NodeModel> checkNodeModel, Supplier<FlwInstance> supplier) {
        FlwProcess process = processService().getProcessById(id);
        return this.startProcessInstance(process.checkState(), flowCreator, args, saveAsDraft, checkNodeModel, supplier);
    }

    @Override
    public Optional<FlwInstance> startInstanceById(Long id, FlowCreator flowCreator, Map<String, Object> args, Integer urgent, boolean saveAsDraft) {
        return FlowLongEngine.super.startInstanceById(id, flowCreator, args, urgent, saveAsDraft);
    }

    /**
     * 根据流程定义key、版本号、创建人、参数列表启动流程实例
     */
    @Override
    public Optional<FlwInstance> startInstanceByProcessKey(String processKey, Integer version, FlowCreator flowCreator, Map<String, Object> args, boolean saveAsDraft, Consumer<NodeModel> checkNodeModel, Supplier<FlwInstance> supplier) {
        FlwProcess process = processService().getProcessByVersion(flowCreator.getTenantId(), processKey, version);
        return this.startProcessInstance(process, flowCreator, args, saveAsDraft, checkNodeModel, supplier);
    }

    @Override
    public Optional<FlwInstance> startInstanceByProcessKey(String processKey, Integer version, FlowCreator flowCreator, Map<String, Object> args, Integer urgent, boolean saveAsDraft) {
        return FlowLongEngine.super.startInstanceByProcessKey(processKey, version, flowCreator, args, urgent, saveAsDraft);
    }

    /**
     * 根据流程对象启动流程实例
     *
     * @param process     流程定义对象
     * @param flowCreator 流程创建者
     * @param args        执行参数
     * @param saveAsDraft 暂存草稿
     * @param checkNodeModel 检查节点模型消费者
     * @param supplier    初始化流程实例提供者
     * @return {@link FlwInstance} 流程实例
     */
    @Override
    public Optional<FlwInstance> startProcessInstance(FlwProcess process, FlowCreator flowCreator, Map<String, Object> args, boolean saveAsDraft,
                                                      Consumer<NodeModel> checkNodeModel, Supplier<FlwInstance> supplier) {
        // 执行启动模型
        return process.executeStartModel(flowLongContext, flowCreator, saveAsDraft, checkNodeModel, nodeModel -> {
            FlwInstance flwInstance = runtimeService().createInstance(process, flowCreator, args, nodeModel, saveAsDraft, supplier);
            if (log.isDebugEnabled()) {
                log.debug("start process instanceId={}", flwInstance.getId());
            }
            return new Execution(this, process.model(true), flowCreator, flwInstance, args);
        });
    }

    /**
     * 根据流程实例ID重新部署当前实例流程模型
     */
    @Override
    public boolean redeployProcessModel(Long instanceId, Function<ProcessModel, ProcessModel> processModelFunction) {
        if (null !=  instanceId && null != processModelFunction) {
            RuntimeService runtimeService = this.runtimeService();
            ProcessModel processModel = runtimeService.getProcessModelByInstanceId(instanceId);
            if (null != processModel) {
                // 更新流程模型
                return runtimeService.updateInstanceModelById(instanceId, processModelFunction.apply(processModel));
            }
        }
        return false;
    }

    /**
     * 重启流程实例（从当前所在节点currentNode位置开始）
     */
    @Override
    public void restartProcessInstance(Long instanceId, String currentNodeKey, Execution execution) {
        FlwExtInstance extInstance = queryService().getExtInstance(instanceId);
        NodeModel nodeModel = extInstance.model().getNode(currentNodeKey);
        if (null != nodeModel) {
            boolean exec = false;
            FlwInstance fi = execution.getFlwInstance();
            if (null != fi && null != fi.getParentInstanceId()) {
                // 子流程判断处理逻辑
                if (InstancePriority.async.eq(fi.getPriority())) {
                    // 异步子流程，如果父流程不存在审批任务继续执行
                    FlwInstance pfi = execution.getParentFlwInstance();
                    if (null != pfi) {
                        exec = !queryService().existActiveTask(pfi.getId());
                    }
                } else {
                    // 普通子流程，继续执行子节点
                    exec = true;
                }
                // 设置执行实例为父实例
                execution.setFlwInstance(execution.getParentFlwInstance());
                execution.setParentFlwInstance(null);
            } else {
                // 普通流程
                exec = true;
            }
            if (exec) {
                // 执行子节点
                nodeModel.nextNode().ifPresent(t -> t.execute(flowLongContext, execution));
            }
        }
    }

    /**
     * 根据任务ID，创建人信息，参数列表执行任务
     */
    @Override
    public boolean executeTask(Long taskId, FlowCreator flowCreator, Integer urgent, Map<String, Object> args) {
        try {
            // 完成任务，并且构造执行对象
            FlwTask flwTask = taskService().complete(taskId, flowCreator, ObjectUtils.getArgs(args));
            if (log.isDebugEnabled()) {
                log.debug("Execute complete taskId={}", taskId);
            }
            return afterDoneTask(flowCreator, flwTask, urgent, args, execution ->
                    // 执行节点模型
                    execution.executeNodeModel(flowLongContext, execution.getFlwTask().getTaskKey()));
        } finally {
            // 数据传输对象线程变量释放
            FlowDataTransfer.remove();
        }
    }

    /**
     * 根据 触发器任务ID，创建人信息，参数列表执行完成触发器任务
     */
    @Override
    public boolean executeFinishTrigger(Long taskId, FlowCreator flowCreator, Map<String, Object> args) {
        FlwTask flwTask = queryService().getTask(taskId);
        if (null == flwTask || TaskType.trigger.ne(flwTask.getTaskType())) {
            return false;
        }

        // 更新流程实例
        FlwInstance flwInstance = this.getFlwInstance(flwTask.getInstanceId(), flowCreator.getCreateBy());
        ProcessModel processModel = runtimeService().getProcessModelByInstanceId(flwInstance.getId());

        // 构建节点模型
        Execution execution = new Execution(this, processModel, flowCreator, flwInstance, flwInstance.variableToMap());

        // 传递父节点信息
        execution.setFlwTask(flwTask.putAllVariable(args));
        return taskService().executeFinishTrigger(processModel.getNode(flwTask.getTaskKey()), execution, flowCreator);
    }

    /**
     * 自动跳转任务
     */
    @Override
    public boolean autoJumpTask(Long taskId, Map<String, Object> args, FlowCreator flowCreator) {
        return executeTask(taskId, flowCreator, args, TaskState.autoJump, TaskEventType.autoJump);
    }

    protected boolean executeTask(Long taskId, FlowCreator flowCreator, Map<String, Object> args, TaskState taskState, TaskEventType eventType) {
        FlwTask flwTask = taskService().executeTask(taskId, flowCreator, ObjectUtils.getArgs(args), taskState, eventType);
        if (log.isDebugEnabled()) {
            log.debug("Auto execute taskId={}", taskId);
        }

        // 完成任务后续逻辑
        return afterDoneTask(flowCreator, flwTask, null, args, execution -> {
            // 执行节点模型
            return execution.executeNodeModel(flowLongContext, execution.getFlwTask().getTaskKey());
        });
    }

    /**
     * 自动完成任务
     */
    @Override
    public boolean autoCompleteTask(Long taskId, Map<String, Object> args, FlowCreator flowCreator) {
        return executeTask(taskId, flowCreator, args, TaskState.autoComplete, TaskEventType.autoComplete);
    }

    /**
     * AI完成任务
     */
    @Override
    public boolean aiCompleteTask(Long taskId, Map<String, Object> args, FlowCreator flowCreator) {
        return executeTask(taskId, flowCreator, args, TaskState.aiComplete, TaskEventType.aiComplete);
    }

    /**
     * 自动拒绝任务
     */
    @Override
    public boolean autoRejectTask(FlwTask flwTask, Map<String, Object> args, FlowCreator flowCreator) {
        Optional<List<FlwTask>> flwTasksOptional = taskService().rejectTask(flwTask, flowCreator, args, TaskState.autoReject, TaskEventType.autoReject);
        if (log.isDebugEnabled()) {
            log.debug("Auto reject taskId={}", flwTask.getId());
        }
        return flwTasksOptional.isPresent();
    }

    /**
     * AI拒绝任务
     */
    @Override
    public boolean aiRejectTask(FlwTask flwTask, Map<String, Object> args, FlowCreator flowCreator) {
        Optional<List<FlwTask>> flwTasksOptional = taskService().rejectTask(flwTask, flowCreator, args, TaskState.aiReject, TaskEventType.aiReject);
        if (log.isDebugEnabled()) {
            log.debug("AI reject taskId={}", flwTask.getId());
        }
        return flwTasksOptional.isPresent();
    }

    @Override
    public Optional<List<FlwTask>> executeJumpTask(Long taskId, String nodeKey, FlowCreator flowCreator, Map<String, Object> args, TaskType taskType) {
        // 执行任务跳转归档
        return taskService().executeJumpTask(taskId, nodeKey, flowCreator, args, flwTask -> {
            FlwInstance flwInstance = this.getFlwInstance(flwTask.getInstanceId(), flowCreator.getCreateBy());
            ProcessModel processModel = runtimeService().getProcessModelByInstanceId(flwInstance.getId());

            // 重新加载流程模型内容
            ModelHelper.reloadProcessModel(flowLongContext, flwInstance.getId(), processModel);

            // 构建节点模型
            Execution execution = new Execution(this, processModel, flowCreator, flwInstance, flwInstance.variableToMap());

            // 传递父节点信息
            execution.setFlwTask(flwTask);
            return execution;
        }, taskType);
    }

    @Override
    public Optional<List<FlwTask>> executeRejectTask(FlwTask currentFlwTask, String nodeKey, FlowCreator flowCreator, Map<String, Object> args, boolean termination) {
        // 执行任务驳回
        return this.executeRejectTask(currentFlwTask, nodeKey, flowCreator, args, termination, () -> {

            // 驳回并终止流程
            if (null != args) {
                currentFlwTask.putAllVariable(args);
            }
            flowLongContext.getRuntimeService().reject(currentFlwTask.getInstanceId(), currentFlwTask, flowCreator);
            return Optional.of(Collections.singletonList(currentFlwTask));
        });
    }

    protected Optional<List<FlwTask>> executeRejectTask(FlwTask currentFlwTask, String nodeKey, FlowCreator flowCreator, Map<String, Object> args,
                                                        boolean termination, Supplier<Optional<List<FlwTask>>> terminateProcess) {

        if (termination) {
            // 强制终止流程
            return terminateProcess.get();
        }

        if (null != nodeKey) {
            // 3，驳回到指定节点
            return this.executeJumpTask(currentFlwTask.getId(), nodeKey, flowCreator, args, TaskType.rejectJump);
        }

        FlwExtInstance extInstance = queryService().getExtInstance(currentFlwTask.getInstanceId());
        ProcessModel processModel = extInstance.model();
        NodeModel nodeModel = processModel.getNode(currentFlwTask.getTaskKey());

        if (RejectStrategy.TO_INITIATOR.eq(nodeModel.getRejectStrategy())) {
            // 驳回策略 1，驳回到发起人
            return this.executeJumpTask(currentFlwTask.getId(), processModel.getNodeConfig().getNodeKey(), flowCreator, args, TaskType.rejectJump);
        }

        if (RejectStrategy.TERMINATE_APPROVAL.eq(nodeModel.getRejectStrategy())) {
            // 驳回策略 4，终止审批流程
            return terminateProcess.get();
        }

        // 处理父节点业务逻辑
        final NodeModel parentNode = nodeModel.getParentNode();
        if (null != parentNode) {

            if (parentNode.callProcessNode()) {
                // 父节点为子流程，驳回到父审批节点
                return this.executeJumpTask(currentFlwTask.getId(), parentNode.parentApprovalNode().getNodeKey(), flowCreator, args, TaskType.rejectJump);
            }

            if (RejectStrategy.TO_PARENT_NODE.eq(nodeModel.getRejectStrategy())) {
                // 驳回策略 5，驳回到模型父节点
                return this.executeJumpTask(currentFlwTask.getId(), parentNode.getNodeKey(), flowCreator, args, TaskType.rejectJump);
            }

            if (parentNode.conditionNode()) {
                // 父节点为并行分支或包容分支，存在其它待审任务
                NodeModel conditionParentNode = parentNode.getParentNode();
                if (conditionParentNode.parallelNode() || conditionParentNode.inclusiveNode()) {
                    List<FlwTask> ftList = queryService().getTasksByInstanceId(currentFlwTask.getInstanceId());
                    for (FlwTask ft : ftList) {
                        if (Objects.equals(currentFlwTask.getId(), ft.getId())) {
                            continue;
                        }
                        // 强制驳回终止其它任务
                        taskService().forceCompleteTask(ft, flowCreator, TaskState.rejectEnd, TaskEventType.reject);
                    }
                }
            }
        }

        // 2，驳回到上一节点
        return taskService().rejectTask(currentFlwTask, flowCreator, args);
    }

    @Override
    public boolean executeResumeTask(Long instanceId, FlowCreator flowCreator, Map<String, Object> args) {
        return taskService().resume(instanceId, flowCreator, (flwInstance, nodeKey) -> {
            ProcessModel processModel = runtimeService().getProcessModelByInstanceId(instanceId);
            NodeModel nodeModel = processModel.getNode(nodeKey);

            // 构建节点模型
            Execution execution = new Execution(this, processModel, flowCreator, flwInstance, args);
            execution.setTaskEventType(TaskEventType.resume);
            return nodeModel.execute(flowLongContext, execution);
        });
    }

    @Override
    public List<FlwTask> createNewTask(Long taskId, TaskType taskType, PerformType performType, List<FlwTaskActor> taskActors,
                                       FlowCreator flowCreator, Map<String, Object> args) {
        return taskService().createNewTask(taskId, taskType, performType, taskActors, flowCreator, flwTask -> {

            /*
             * 流程模型
             */
            final ProcessModel processModel = runtimeService().getProcessModelByInstanceId(flwTask.getInstanceId());

            // 当前流程实例
            final FlwInstance flwInstance = this.getFlwInstance(flwTask.getInstanceId(), flowCreator.getCreateBy());

            // 构建执行对象
            return this.createExecution(processModel, flwInstance, flwTask, flowCreator, args);
        });
    }

    /**
     * 创建抄送任务
     * <p>默认不校验是否重复抄送</p>
     *
     * @param taskModel   任务模型
     * @param flwTask     当前任务
     * @param taskActors  抄送任务分配到任务参与者列表
     * @param flowCreator 任务创建者
     */
    @Override
    public boolean createCcTask(NodeModel taskModel, FlwTask flwTask, List<FlwTaskActor> taskActors, FlowCreator flowCreator) {
        return taskService().createCcTask(taskModel, flwTask, taskActors, flowCreator);
    }

    @Override
    public boolean executeAppendNodeModel(Long taskId, NodeModel nodeModel, FlowCreator flowCreator, Map<String, Object> args, boolean beforeAfter) {
        // 追加指定节点模型
        runtimeService().appendNodeModel(taskId, nodeModel.state(NodeState.temp), beforeAfter);

        // 前置加签、执行任务并跳转到指定节点
        if (beforeAfter) {
            return executeJumpTask(taskId, nodeModel.getNodeKey(), flowCreator, args);
        }

        // 后置加签无需处理任务流转，当前正常任务审批后进入后置加签节点模型
        return true;
    }

    @Override
    public boolean executeRemoveNodeModel(Long instanceId, String nodeKey, FlowCreator flowCreator) {
        return runtimeService().removeNodeModel(instanceId, nodeKey, flowCreator, e -> NodeState.temp.eq(e.getNodeState()));
    }

    /**
     * 获取流程实例
     *
     * @param instanceId        流程实例ID
     * @param instanceConsumer  流程实例处理函数
     * @param updateBy          更新人
     * @param urgent            流程实例紧急程度
     * @return {@link FlwInstance}
     */
    protected FlwInstance getFlwInstance(Long instanceId, String updateBy, Integer urgent, Consumer<FlwInstance> instanceConsumer) {
        FlwInstance fi = queryService().getInstance(instanceId);
        Assert.isNull(fi, "process instance [ id=" + instanceId + " ] completed or not present");
        fi.setLastUpdateBy(updateBy);
        fi.setLastUpdateTime(FlowLongContext.getFlowCreateTimeHandler().getCurrentTime(ExecuteType.instance, instanceId, null));
        fi.setUrgent(urgent);
        if (null != instanceConsumer) {
            instanceConsumer.accept(fi);
        }
        runtimeService().updateInstance(fi);

        // sync his
        FlwHisInstance fhi = new FlwHisInstance();
        fhi.setId(instanceId);
        fhi.setUrgent(urgent);
        fhi.setLastUpdateBy(updateBy);
        fhi.setLastUpdateTime(fi.getLastUpdateTime());
        runtimeService().updateHisInstance(fhi);
        return fi;
    }

    protected FlwInstance getFlwInstance(Long instanceId, String updateBy) {
        return this.getFlwInstance(instanceId, updateBy, null, null);
    }

    /**
     * 任务完成以后后续任务节点生成，逻辑判断
     */
    private boolean afterDoneTask(FlowCreator flowCreator, FlwTask flwTask, Integer urgent, Map<String, Object> args,
                                  Function<Execution, Boolean> executeNextStep) {
        if (TaskType.agent.eq(flwTask.getTaskType())) {
            // 代理人完成任务，结束后续执行
            return true;
        }

        final Long instanceId = flwTask.getInstanceId();
        PerformType performType = PerformType.get(flwTask.getPerformType());
        if (performType == PerformType.countersign) {
            /*
             * 会签未全部完成，不继续执行节点模型
             */
            List<FlwTask> flwTaskList = queryService().getTasksByInstanceIdAndTaskKey(instanceId, flwTask.getTaskKey());
            if (ObjectUtils.isNotEmpty(flwTaskList)) {
                return true;
            }
        }

        /*
         * 流程模型
         */
        final ProcessModel processModel = runtimeService().getProcessModelByInstanceId(instanceId);

        // 当前任务事件
        TaskEventType taskEventType = null;

        /*
         * 驳回重新审批策略 2 需要等落点节点按自身审批方式完成后再跳回。
         * 顺序签的后续任务通过 parentTaskId 串联，因此也能找到最初的 rejectJump 任务。
         */
        boolean isRejectJump = TaskType.rejectJump.eq(flwTask.getTaskType());
        String reApproveNodeKey = null;
        if (isRejectJump || performType == PerformType.sort) {
            reApproveNodeKey = this.findReApproveNodeKey(flwTask, processModel);
        }
        if (isRejectJump || null != reApproveNodeKey) {
            taskEventType = TaskEventType.reApproveCreate;
        }

        // 当前节点模型
        NodeModel nodeModel = processModel.getNode(flwTask.getTaskKey());

        /*
         * 票签（ 总权重大于 50% 表示通过 ）
         */
        if (performType == PerformType.voteSign) {
            Optional<List<FlwTaskActor>> flwTaskActorsOptional = queryService().getActiveTaskActorsByInstanceId(instanceId);
            if (flwTaskActorsOptional.isPresent()) {
                int passWeight = nodeModel.getPassWeight() == null ? 50 : nodeModel.getPassWeight();
                int votedWeight = 100 - flwTaskActorsOptional.get().stream().mapToInt(t -> t.getWeight() == null ? 0 : t.getWeight()).sum();
                if (votedWeight < passWeight) {
                    // 投票权重小于节点权重继续投票
                    return true;
                } else {
                    // 投票完成关闭投票状态，进入下一个节点
                    Assert.isFalse(taskService().completeOtherVoteSignActiveTasks(instanceId, flwTask.getTaskKey(), flowCreator),
                            "Failed to close voting status");
                }
            }
        }

        // 构建执行对象
        FlwInstance flwInstance = this.getFlwInstance(flwTask.getInstanceId(), flowCreator.getCreateBy(), urgent, null);
        final Execution execution = this.createExecution(processModel, flwInstance, flwTask, flowCreator, ObjectUtils.getArgs(args));

        // 设置当前任务事件
        execution.setTaskEventType(taskEventType);

        /*
         * 按顺序依次审批，一个任务按顺序多个参与者依次添加
         */
        if (performType == PerformType.sort) {
            // 当前任务实际办理人
            String assigneeId = flowCreator.getCreateId();
            boolean isSupervisor = NodeSetType.supervisor.eq(nodeModel.getSetType());
            if (isSupervisor || NodeSetType.role.eq(nodeModel.getSetType()) || NodeSetType.department.eq(nodeModel.getSetType())) {
                // 主管、角色、部门 任务参与者
                List<FlwHisTaskActor> htaList = flowLongContext.getQueryService().getHisTaskActorsByTaskIdAndActorId(flwTask.getId(), flowCreator.getCreateId());
                if (ObjectUtils.isNotEmpty(htaList)) {
                    if (isSupervisor || nodeModel.allJoinGroupStrategy()) {
                        // 主管直接获取当具体前参与者，分组策略全部人员参与审批
                        assigneeId = htaList.get(0).getActorId();
                    } else {
                        // 角色、部门 获取当前认领人员
                        assigneeId = htaList.get(0).getAgentId();
                    }
                }
            } else if (TaskType.transfer.getValue() == flwTask.getTaskType()) {
                assigneeId = flwTask.getAssignorId();
            }

            // 如果下一个顺序执行人存在，创建顺序审批任务
            NodeAssignee nextNodeAssignee = nodeModel.nextNodeAssignee(execution, assigneeId);
            if (null != nextNodeAssignee) {
                // 参与者类型
                int actorType = execution.getProviderTaskActorType(nodeModel);
                execution.setNextFlwTaskActor(FlwTaskActor.of(nextNodeAssignee, actorType, nodeModel.saveWeight()));
                return flowLongContext.createTask(execution, nodeModel);
            }
        }

        // 当前节点已满足会签、票签或顺序签的完成条件，执行驳回重新审批跳转。
        if (null != reApproveNodeKey) {
            return this.executeJumpTask(flwTask.getId(), reApproveNodeKey, flowCreator, args, TaskType.reApproveJump).isPresent();
        }

        /*
         * 执行触发器任务
         */
        if (performType == PerformType.trigger) {
            return taskService().executeTaskTrigger(execution, flwTask);
        }

        // 执行回调逻辑
        return executeNextStep.apply(execution);
    }

    /**
     * 查找当前驳回落点节点对应的重新审批目标。
     * 顺序签续办任务自身是普通审批任务，需要沿父任务链回溯到驳回跳转任务。
     */
    private String findReApproveNodeKey(FlwTask flwTask, ProcessModel processModel) {
        FlwTask currentTask = flwTask;
        while (null != currentTask) {
            // 重新审批跳转后的任务已离开驳回落点，不能再次触发同一跳转。
            if (TaskType.reApproveJump.eq(currentTask.getTaskType())) {
                return null;
            }
            if (TaskType.rejectJump.eq(currentTask.getTaskType())) {
                // 只沿当前顺序签节点的续办链回溯，避免命中流程中更早的驳回任务。
                if (!Objects.equals(flwTask.getTaskKey(), currentTask.getTaskKey())) {
                    return null;
                }
                Long parentTaskId = currentTask.getParentTaskId();
                if (null == parentTaskId || parentTaskId <= 0) {
                    return null;
                }
                FlwHisTask parentTask = queryService().getHistTask(parentTaskId);
                if (null == parentTask) {
                    return null;
                }
                NodeModel parentNodeModel = processModel.getNode(parentTask.getTaskKey());
                return null != parentNodeModel && Objects.equals(2, parentNodeModel.getRejectStart()) ? parentTask.getTaskKey() : null;
            }

            Long parentTaskId = currentTask.getParentTaskId();
            if (null == parentTaskId || parentTaskId <= 0) {
                return null;
            }
            currentTask = queryService().getHistTask(parentTaskId);
        }
        return null;
    }

    protected Execution createExecution(ProcessModel processModel, FlwInstance flwInstance, FlwTask flwTask,
                                        FlowCreator flowCreator, Map<String, Object> args) {
        /*
         * 追加实例参数
         */
        Map<String, Object> instanceMaps = flwInstance.variableToMap();
        if (instanceMaps != null) {
            for (Map.Entry<String, Object> entry : instanceMaps.entrySet()) {
                if (args.containsKey(entry.getKey())) {
                    continue;
                }
                args.put(entry.getKey(), entry.getValue());
            }
        }
        Execution execution = new Execution(this, processModel, flowCreator, flwInstance, args);
        execution.setFlwTask(flwTask);
        return execution;
    }

}
