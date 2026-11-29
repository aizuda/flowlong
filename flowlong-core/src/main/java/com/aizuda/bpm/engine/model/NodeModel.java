/*
 * Copyright 2023-2025 Licensed under the Dual Licensing
 * website: https://aizuda.com
 */
package com.aizuda.bpm.engine.model;

import com.aizuda.bpm.engine.FlowConstants;
import com.aizuda.bpm.engine.FlowDataTransfer;
import com.aizuda.bpm.engine.ModelInstance;
import com.aizuda.bpm.engine.TaskTrigger;
import com.aizuda.bpm.engine.assist.Assert;
import com.aizuda.bpm.engine.assist.ObjectUtils;
import com.aizuda.bpm.engine.core.Execution;
import com.aizuda.bpm.engine.core.FlowLongContext;
import com.aizuda.bpm.engine.core.enums.*;
import com.aizuda.bpm.engine.entity.FlwProcess;
import com.aizuda.bpm.engine.entity.FlwTask;
import com.aizuda.bpm.engine.entity.FlwTaskActor;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * JSON BPM 节点
 *
 * <p>
 * <a href="https://aizuda.com">官网</a>尊重知识产权，不允许非法使用，后果自负
 * </p>
 *
 * @author hubin
 * @since 1.0
 */
@Getter
@Setter
public class NodeModel implements ModelInstance, Serializable {

    /**
     * 节点名称
     */
    private String nodeName;
    /**
     * 节点 key
     */
    private String nodeKey;
    /**
     * 节点状态 {@link NodeState}
     * <p>
     * 0，初始建模节点 1，临时节点（允许加签、减签）
     * </p>
     */
    private Integer nodeState;
    /**
     * 调用外部流程 {@link FlwProcess}
     * <p>
     * 实际业务存储格式 processId:processName 流程ID名称冒号拼接内容
     * </p>
     * <p>
     * 不存在冒号为 processKey 内容用于测试等场景
     * </p>
     */
    private String callProcess;
    /**
     * 是否异步调用【例如：子流程该参数为 true 则为异步子流程】
     */
    private Boolean callAsync;
    /**
     * 调用外部 AI 智能体业务
     * <p>
     * 用于存储外部 AI 智能体相关配置ID等唯一标识
     * </p>
     */
    private String callAi;
    /**
     * 任务关联的表单 url
     */
    private String actionUrl;
    /**
     * 节点类型 {@link TaskType}
     * <p>
     * -1，结束节点 0，发起人 1，审批人 2，抄送人 3，条件审批 4，条件分支 5，办理子流程 6，定时器任务 7，触发器任务 8，并发分支 9，包容分支
     * </p>
     * <p>
     * 23，路由分支 30，自动通过 31，自动拒绝
     * </p>
     */
    private Integer type;
    /**
     * 审核人类型 {@link NodeSetType}
     * <p>
     * 1，指定成员 2，指定主管 3，指定角色 4，发起人自选 5，发起人自己 6，连续多级主管 7，指定部门 8，指定岗位
     * 9，指定用户组 11，表单内联系人 12，表单内部门 13，动态加载 20，AI审批
     * </p>
     */
    private Integer setType;
    /**
     * 审核分配到任务的处理者，过 setType 区分个人角色或部门
     */
    private List<NodeAssignee> nodeAssigneeList;
    /**
     * 节点候选人或角色等
     */
    private NodeCandidate nodeCandidate;
    /**
     * 指定主管层级
     */
    private Integer examineLevel;

    /**
     * 多人审批时审批方式 {@link PerformType}
     * <p>
     * 0，发起 1，按顺序依次审批 2，会签 (可同时审批，每个人必须审批通过) 3，或签 (有一人审批通过即可) 4，票签 (总权重大于 50% 表示通过) <br/>
     * 5， 6，定时器 7，触发器 8， 9，抄送
     * </p>
     */
    private Integer examineMode;
    /**
     * 分组（角色、部门）审批策略，默认 0，认领审批 1，全部人员参与审批
     */
    private Integer groupStrategy;
    /**
     * 自定义连续主管审批层级
     */
    private Integer directorLevel;
    /**
     * 连续主管审批方式
     * <p>
     * 0，直到最上级主管 1，自定义审批终点
     * </p>
     */
    private Integer directorMode;
    /**
     * 发起人自选类型
     * <p>
     * 1，自选一个人 2，自选多个人 3，自选角色
     * </p>
     */
    private Integer selectMode;
    /**
     * 超时自动审批
     */
    private Boolean termAuto;
    /**
     * 审批期限（小时）
     */
    private Integer term;
    /**
     * 审批期限超时后执行类型
     * <p>
     * 0，自动通过 1，自动拒绝
     * </p>
     */
    private Integer termMode;
    /**
     * 审批类型 1，人工审批 2，自动通过 3，自动拒绝
     */
    private Integer typeOfApprove;
    /**
     * 通过权重（ 所有分配任务权重之和大于该值即通过，默认 50 ）
     */
    private Integer passWeight;
    /**
     * 驳回策略 1，驳回到发起人，2，驳回到上一节点，3，驳回到指定节点 4，终止审批流程 5，驳回到模型父节点
     */
    private Integer rejectStrategy;
    /**
     * 驳回重新审批策略 1，继续往下执行 2，回到上一个节点
     */
    private Integer rejectStart;
    /**
     * 条件节点列表
     */
    private List<ConditionNode> conditionNodes;
    /**
     * 并行节点
     * <p>相当于并行网关</p>
     */
    private List<ConditionNode> parallelNodes;
    /**
     * 包容节点
     * <p>相当于包容网关</p>
     */
    private List<ConditionNode> inclusiveNodes;
    /**
     * 路由节点
     * <p>setType设置为 10 生效，根据对应条件自动跳转到指定路由节点位置</p>
     */
    private List<ConditionNode> routeNodes;
    /**
     * 审批提醒
     * <p>
     * 具体提醒时间加载 extendConfig 配置 remindTime 属性
     * </p>
     */
    private Boolean remind;
    /**
     * 设置为办理人（推进流程实例继续执行、不做具体决策）
     * <p>
     * 办理人 = 干事的人，对“把事做完”负责；
     * </p>
     * <p>
     * 审批人 = 定夺的人，对“让不让做”负责。
     * </p>
     */
    private Boolean asHandler;
    /**
     * 允许发起人自选抄送人
     */
    private Boolean allowSelection;
    /**
     * 允许转交
     */
    private Boolean allowTransfer;
    /**
     * 允许加签/减签
     */
    private Boolean allowAppendNode;
    /**
     * 允许回退
     */
    private Boolean allowRollback;
    /**
     * 允许审批节点手动创建抄送任务
     */
    private Boolean allowCc;
    /**
     * 审批人与提交人为同一人时 {@link NodeApproveSelf}
     * <p>
     * 0，由发起人对自己审批 1，自动跳过 2，转交给直接上级审批 3，转交给部门负责人审批
     * </p>
     */
    private Integer approveSelf;
    /**
     * 扩展配置，用于存储表单权限、操作权限 等控制参数配置
     * <p>
     * 定时器任务：自定义参数 time 触发时间
     * </p>
     * <p>
     * 例如：一小时后触发 {"time": "1:h"} 单位【 d 天 h 时 m 分 】
     * </p>
     * <p>
     * 发起后一小时三十分后触发 {"time": "01:30:00"}
     * </p>
     * <p>
     * 远程加载任务参与者 {"loadTaskActor": "{\"url\": .., \"headers\":{ .. }, \"body\":{ .. }}"}
     * </p>
     */
    private Map<String, Object> extendConfig;
    /**
     * 子节点
     */
    private NodeModel childNode;
    /**
     * 父节点，模型 json 不存在该属性、属于逻辑节点
     */
    private NodeModel parentNode;
    /**
     * 触发器类型 1，立即执行 2，延迟执行
     */
    private Integer triggerType;
    /**
     * 延时处理类型 1，固定时长 2，自动计算 具体时间 extendConfig 配置 time 属性
     * <p>
     * 固定时长 "time": "1:m"
     * </p>
     * <p>
     * 自动计算 "time": "17:02:53"
     * </p>
     */
    private Integer delayType;

    /**
     * 按 key 获取扩展配置值。
     *
     * @param key 配置 key
     * @return 配置值，未配置或扩展配置为空时返回 null
     */
    public Object getExtendConfig(String key) {
        return null == extendConfig ? null : extendConfig.get(key);
    }

    /**
     * 按 key 获取指定类型的扩展配置值。
     * <p>
     * 仅当配置值是指定类型的实例时返回该值；类型不匹配时返回 null。
     * </p>
     *
     * @param key  配置 key
     * @param type 期望类型
     * @param <T>  配置值类型
     * @return 指定类型的配置值，未配置或类型不匹配时返回 null
     */
    public <T> T getExtendConfig(String key, Class<T> type) {
        Objects.requireNonNull(type, "type");
        Object value = getExtendConfig(key);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    /**
     * 获取扩展配置值，不存在或类型不匹配时返回默认值。
     *
     * @param key          配置 key
     * @param defaultValue 默认值
     * @param <T>          配置值类型
     * @return 配置值或默认值
     */
    @SuppressWarnings("unchecked")
    public <T> T getExtendConfigOrDefault(String key, T defaultValue) {
        Object value = getExtendConfig(key);
        if (null == value) {
            return defaultValue;
        }
        if (null == defaultValue) {
            @SuppressWarnings("unchecked")
            T typedValue = (T) value;
            return typedValue;
        }
        return defaultValue.getClass().isInstance(value) ? (T) value : defaultValue;
    }

    /**
     * 按指定类型获取扩展配置值，不存在或类型不匹配时返回默认值。
     *
     * @param key          配置 key
     * @param type         期望类型
     * @param defaultValue 默认值
     * @param <T>          配置值类型
     * @return 配置值或默认值
     */
    public <T> T getExtendConfigOrDefault(String key, Class<T> type, T defaultValue) {
        T value = getExtendConfig(key, type);
        return null == value ? defaultValue : value;
    }

    /**
     * 判断是否配置了指定 key。
     *
     * @param key 配置 key
     * @return true 已配置（即使配置值为 null），false 未配置
     */
    public boolean hasExtendConfig(String key) {
        return null != extendConfig && extendConfig.containsKey(key);
    }

    // ==================== AI 配置相关方法 ====================

    /**
     * 获取 AI 配置对象
     *
     * @return {@link AiConfig} AI 配置，不存在返回 null
     */
    @SuppressWarnings("unchecked")
    public AiConfig getAiConfig() {
        if (null == extendConfig) {
            return null;
        }
        Object aiConfigObj = extendConfig.get("aiConfig");
        if (aiConfigObj instanceof AiConfig) {
            return (AiConfig) aiConfigObj;
        }
        if (aiConfigObj instanceof Map) {
            // 将 Map 转换为 AiConfig 对象
            Map<String, Object> configMap = (Map<String, Object>) aiConfigObj;
            AiConfig aiConfig = new AiConfig();
            aiConfig.setPromptTemplate((String) configMap.get("promptTemplate"));
            aiConfig.setConfidenceThreshold((Double) configMap.get("confidenceThreshold"));
            aiConfig.setTimeoutSeconds((Integer) configMap.get("timeoutSeconds"));
            aiConfig.setFallbackStrategy((String) configMap.get("fallbackStrategy"));
            aiConfig.setAsyncMode((Boolean) configMap.get("asyncMode"));
            aiConfig.setMaxRetries((Integer) configMap.get("maxRetries"));
            aiConfig.setOutputMapping((Map<String, String>) configMap.get("outputMapping"));
            aiConfig.setModelParams((Map<String, Object>) configMap.get("modelParams"));
            return aiConfig;
        }
        return null;
    }

    /**
     * 是否保存权重
     * <p>兼容模型设计错误导致权重误存</p>
     */
    public boolean saveWeight() {
        // 票签，保留权重
        return Objects.equals(4, this.examineMode);
    }

    /**
     * 执行节点
     *
     * @param flowLongContext 流程引擎上下文
     * @param execution       执行对象
     * @return 执行结果 true 成功 false 失败
     */
    @Override
    public boolean execute(FlowLongContext flowLongContext, Execution execution) {

        if (TaskType.conditionBranch.eq(this.type)) {
            /*
             * 执行条件分支
             */
            flowLongContext.getFlowConditionHandler()
                    .getConditionNode(flowLongContext, execution, this)
                    .ifPresent(t -> this.executeConditionNode(flowLongContext, execution, t));
            return true;
        }

        if (TaskType.parallelBranch.eq(this.type)) {
            /*
             * 执行并行分支
             */
            execution.setParallelNode(true);
            int pns = parallelNodes.size();
            int last = pns - 1;
            for (int i = 0; i < pns; i++) {
                execution.setLastParallelBranch(i == last);
                NodeModel childNode = parallelNodes.get(i).getChildNode();
                if (null != childNode) {
                    childNode.execute(flowLongContext, execution);
                } else if (execution.isLastBranch()) {
                    // 最后一个分支无子节点，其它分支不存在待执行任务时执行并行分支的下一个节点
                    List<String> allNodeKeys = ModelHelper.getAllParallelChildNodeKeys(parallelNodes);
                    boolean allBranchDone = flowLongContext.getQueryService().getActiveTasksByInstanceId(execution.getFlwInstance().getId())
                            .map(flwTasks -> flwTasks.stream().noneMatch(ft -> allNodeKeys.contains(ft.getTaskKey()))).orElse(true);
                    if (allBranchDone) {
                        Optional<NodeModel> nextNodeOptional = this.nextNode();
                        if (nextNodeOptional.isPresent()) {
                            nextNodeOptional.get().execute(flowLongContext, execution);
                        } else {
                            // 不存在下一个节点结束流程
                            execution.endInstance(this);
                        }
                    }
                }
            }
            return true;
        }

        if (TaskType.inclusiveBranch.eq(this.type)) {
            /*
             * 执行包容分支
             */
            Optional<List<ConditionNode>> cnOpt = flowLongContext.getFlowConditionHandler()
                    .getInclusiveNodes(flowLongContext, execution, this);
            if (cnOpt.isPresent()) {
                List<ConditionNode> cnList = cnOpt.get();
                int j = cnList.size();
                boolean lastConditionNode = false;
                Object previousRemaining = FlowDataTransfer.get(FlowConstants.processInclusiveBranchRemaining);
                FlowDataTransfer.put(FlowConstants.processInclusiveBranchRemaining, j);
                try {
                    for (int i = 0; i < j; i++) {
                        // 立即完成的分支不能在后续命中分支尚未创建时推进汇合节点
                        FlowDataTransfer.put(FlowConstants.processInclusiveBranchRemaining, j - i - 1);
                        if (i + 1 == j) {
                            // 标记最后一个满足条件节点
                            FlowDataTransfer.put(FlowConstants.processLastConditionNode, 1);
                            lastConditionNode = true;
                        }
                        // 执行满足条件分支
                        this.executeConditionNode(flowLongContext, execution, cnList.get(i));
                    }
                } finally {
                    if (lastConditionNode) {
                        // 清除最后一个满足条件节点标记，避免残留影响后续执行
                        FlowDataTransfer.removeByKey(FlowConstants.processLastConditionNode);
                    }
                    if (null == previousRemaining) {
                        FlowDataTransfer.removeByKey(FlowConstants.processInclusiveBranchRemaining);
                    } else {
                        FlowDataTransfer.put(FlowConstants.processInclusiveBranchRemaining, previousRemaining);
                    }
                }
            }
            return true;
        }

        if (TaskType.routeBranch.eq(this.type)) {
            /*
             * 执行路由分支
             */
            Optional<ConditionNode> routeNodeOptional = flowLongContext.getFlowConditionHandler()
                    .getRouteNode(flowLongContext, execution, this);
            if (routeNodeOptional.isPresent()) {
                // 自动跳转到指定节点
                execution.getEngine().executeJumpTask(execution.getFlwTask().getId(), routeNodeOptional.get().getNodeKey(),
                        execution.getFlowCreator(), execution.getArgs(), TaskType.routeJump);
            } else {
                // 执行子节点逻辑
                NodeModel _childNode = this.getChildNode();
                if (null != _childNode) {
                    _childNode.execute(flowLongContext, execution);
                }
            }
            return true;
        }

        /*
         * 执行 0、主办 1、审批任务 2、创建抄送 5、办理子流程 6、定时器任务 7、触发器任务
         */
        if (TaskType.major.eq(this.type) || TaskType.approval.eq(this.type)
                || TaskType.cc.eq(this.type) || TaskType.callProcess.eq(this.type)
                || TaskType.timer.eq(this.type) || TaskType.trigger.eq(this.type)) {

            // 创建任务
            flowLongContext.createTask(execution, this);
        }

        /*
         * 执行【自动通过】结束流程
         */
        else if (TaskType.autoPass.eq(this.type)) {
            return execution.endInstance(this, InstanceState.autoPass);
        }

        /*
         * 执行【自动拒绝】结束流程
         */
        else if (TaskType.autoReject.eq(this.type)) {
            return execution.endInstance(this, InstanceState.autoReject);
        }

        /*
         * 执行结束流程
         */
        else if (TaskType.end.eq(this.type)) {
            return execution.endInstance(this);
        }

        /*
         * 不存在子节点，不存在其它分支节点，当前执行节点为最后节点 并且当前节点不是审批节点
         * 执行结束流程处理器
         */
        if (null == this.getChildNode() && null == this.getConditionNodes()) {
            if (!this.nextNode().isPresent() && !TaskType.approval.eq(this.type)) {
                execution.endInstance(this);
            }
        }
        return true;
    }

    /**
     * 执行条件节点分支
     *
     * @param flowLongContext {@link FlowLongContext}
     * @param execution       {@link Execution}
     * @param conditionNode   {@link ConditionNode}
     */
    public void executeConditionNode(FlowLongContext flowLongContext, Execution execution, ConditionNode conditionNode) {
        boolean isInclusiveNode = this.inclusiveNode();
        boolean lastInclusiveConditionNode = Objects.equals(1, FlowDataTransfer.get(FlowConstants.processLastConditionNode));
        // 是否允许继续执行后继节点
        if (!this.allowEmptyInclusiveBranchNext(flowLongContext, execution, conditionNode,
                isInclusiveNode, lastInclusiveConditionNode)) {
            return;
        }

        NodeModel childNode = ModelHelper.getConditionChildNode(this, conditionNode);
        if (null != childNode) {
            AtomicBoolean execute = new AtomicBoolean(true);
            if (execution.isParallelNode() && !execution.isLastBranch()) {
                // 当前正在执行并行分支且非最后一个分支，不允许执行后续节点
                execute.set(false);
            } else {
                // 其它并行分支情况
                NodeModel parentNode = childNode.getParentNode();
                if (parentNode.parallelNode()) {
                    // 获取所有待执行任务
                    flowLongContext.getQueryService().getActiveTasksByInstanceId(execution.getFlwInstance().getId())
                            .ifPresent(flwTasks -> {
                                boolean flag = true;
                                if (!flwTasks.isEmpty()) {
                                    // 获取所有并行分支子节点key列表
                                    List<String> allNodeKeys = ModelHelper.getAllParallelChildNodeKeys(parentNode.getParallelNodes());
                                    if (flwTasks.stream().anyMatch(ft -> allNodeKeys.contains(ft.getTaskKey()))) {
                                        // 存在分支任务不允许执行下一个节点
                                        flag = false;
                                    }
                                }
                                // 执行下一个节点
                                execute.set(flag);
                            });
                }
            }
            // 执行下一个节点
            if (execute.get()) {
                childNode.execute(flowLongContext, execution);
            }
        } else {
            // 查看是否存在其他的节点 fix https://gitee.com/aizuda/flowlong/issues/I9O8GV
            if (!isInclusiveNode || lastInclusiveConditionNode) {
                this.nextNode().ifPresent(nodeModel -> nodeModel.execute(flowLongContext, execution));
            }
        }
    }

    /**
     * 判断空包容分支是否可以继续执行后继节点。
     *
     * @param flowLongContext 流程引擎上下文
     * @param execution       当前执行对象
     * @param conditionNode   当前满足条件的分支
     * @param isInclusiveNode 当前节点是否为包容分支节点
     * @param lastInclusiveConditionNode 当前分支是否为最后一个满足条件的包容分支
     * @return 是否允许继续执行后继节点
     */
    private boolean allowEmptyInclusiveBranchNext(FlowLongContext flowLongContext, Execution execution,
                                                 ConditionNode conditionNode, boolean isInclusiveNode,
                                                 boolean lastInclusiveConditionNode) {
        if (!isInclusiveNode || null != conditionNode.getChildNode()) {
            return true;
        }
        if (!lastInclusiveConditionNode) {
            return false;
        }

        List<String> inclusiveBranchNodeKeys = new ArrayList<>();
        for (ConditionNode inclusiveNode : this.getInclusiveNodes()) {
            inclusiveBranchNodeKeys.addAll(ModelHelper.getAllNextConditionNodeKeys(inclusiveNode.getChildNode()));
        }
        if (inclusiveBranchNodeKeys.isEmpty()) {
            return true;
        }

        return flowLongContext.getQueryService().getActiveTasksByInstanceId(execution.getFlwInstance().getId())
                .map(flwTasks -> flwTasks.stream()
                        .noneMatch(flwTask -> inclusiveBranchNodeKeys.contains(flwTask.getTaskKey())))
                .orElse(true);
    }

    /**
     * 节点状态设置
     *
     * @param nodeState ｛@link NodeState｝
     * @return 模型节点
     */
    public NodeModel state(NodeState nodeState) {
        this.nodeState = nodeState.getValue();
        return this;
    }

    /**
     * 获取process定义的指定节点key的节点模型
     *
     * @param nodeKey 节点key
     * @return 模型节点
     */
    public NodeModel getNode(String nodeKey) {
        if (Objects.equals(this.nodeKey, nodeKey)) {
            return this;
        }

        // 条件分支
        NodeModel fromConditionNode = this.getFromConditionNodes(nodeKey, conditionNodes);
        if (fromConditionNode != null) {
            return fromConditionNode;
        }

        // 并行分支
        NodeModel fromParallelNode = this.getFromConditionNodes(nodeKey, parallelNodes);
        if (fromParallelNode != null) {
            return fromParallelNode;
        }

        // 包容分支
        NodeModel fromInclusiveNode = this.getFromConditionNodes(nodeKey, inclusiveNodes);
        if (fromInclusiveNode != null) {
            return fromInclusiveNode;
        }

        // 条件节点中没有找到 那么去它的同级子节点中继续查找
        if (null != childNode) {
            return childNode.getNode(nodeKey);
        }
        return null;
    }

    /**
     * 从条件节点中获取节点
     *
     * @param nodeKey        节点 key
     * @param conditionNodes 条件节点模型列表
     * @return 模型节点
     */
    private NodeModel getFromConditionNodes(String nodeKey, List<ConditionNode> conditionNodes) {
        if (null != conditionNodes) {
            for (ConditionNode conditionNode : conditionNodes) {
                NodeModel conditionChildNode = conditionNode.getChildNode();
                if (null != conditionChildNode) {
                    NodeModel nodeModel = conditionChildNode.getNode(nodeKey);
                    if (null != nodeModel) {
                        return nodeModel;
                    }
                }
            }
        }
        return null;
    }

    /**
     * 下一个执行节点
     *
     * @return 模型节点
     */
    public Optional<NodeModel> nextNode() {
        return nextNode(null);
    }

    /**
     * 下一个执行节点
     *
     * @param currentTaskKeys 当前任务所在节点 KEY 列表
     * @return 模型节点
     */
    public Optional<NodeModel> nextNode(List<String> currentTaskKeys) {
        NodeModel nextNode = this.getChildNode();
        if (null == nextNode) {
            // 如果当前节点完成，并且该节点为条件节点，找到主干执行节点继续执行
            nextNode = ModelHelper.findNextNode(this, currentTaskKeys);
        }
        return Optional.ofNullable(nextNode);
    }

    /**
     * 是否异步调用
     */
    public boolean callAsync() {
        return null != callAsync && callAsync;
    }

    /**
     * 获取父审批节点
     *
     * @return 模型节点
     */
    public NodeModel parentApprovalNode() {
        NodeModel parentNode = this.getParentNode();
        if (parentNode.approvalOrMajor()) {
            // 父节点为审批节点或主办发起节点
            return parentNode;
        }

        // 继续找父审批节点
        return parentNode.parentApprovalNode();
    }

    /**
     * 判断是否为审批或主办节点
     *
     * @return true 是 false 否
     */
    public boolean approvalOrMajor() {
        return TaskType.approval.eq(type) || TaskType.major.eq(type);
    }

    /**
     * 判断是否为条件节点
     *
     * @return true 是 false 否
     */
    public boolean conditionNode() {
        return TaskType.conditionNode.eq(type) || TaskType.conditionBranch.eq(type);
    }

    /**
     * 判断是否为抄送节点
     *
     * @return true 是 false 否
     */
    public boolean ccNode() {
        return TaskType.cc.eq(type);
    }

    /**
     * 判断是否为并行节点
     *
     * @return true 是 false 否
     */
    public boolean parallelNode() {
        return TaskType.parallelBranch.eq(type);
    }

    /**
     * 判断是否为包容节点
     *
     * @return true 是 false 否
     */
    public boolean inclusiveNode() {
        return TaskType.inclusiveBranch.eq(type);
    }

    /**
     * 判断是否为路由节点
     *
     * @return true 是 false 否
     */
    public boolean routeNode() {
        return TaskType.routeBranch.eq(type);
    }

    /**
     * 判断是否为触发器节点
     *
     * @return true 是 false 否
     */
    public boolean triggerNode() {
        return TaskType.trigger.eq(type);
    }

    /**
     * 判断是否为全部人员参与审批分组策略
     *
     * @return true 是 false 否
     */
    public boolean allJoinGroupStrategy() {
        return Objects.equals(1, groupStrategy);
    }

    /**
     * 判断是否为调用子流程节点
     *
     * @return true 是 false 否
     */
    public boolean callProcessNode() {
        return TaskType.callProcess.eq(type);
    }

    /**
     * 判断是否为审批提醒节点
     *
     * @return true 是 false 否
     */
    public boolean remindNode() {
        return Boolean.TRUE.equals(remind);
    }

    /**
     * 判断是否为结束节点
     *
     * @return true 是 false 否
     */
    public boolean endNode() {
        return TaskType.end.eq(type);
    }

    public NodeAssignee nextNodeAssignee(Execution execution, String assigneeId) {
        boolean findTaskActor = false;
        NodeAssignee nextNodeAssignee = null;
        List<NodeAssignee> nodeAssigneeList = this.getNodeAssigneeList();
        if (ObjectUtils.isEmpty(nodeAssigneeList) || allJoinGroupStrategy()) {
            /*
             * 模型未设置处理人、分组策略全部人员参与审批，那么需要获取自定义参与者
             */
            List<FlwTaskActor> taskActors = execution.getProviderTaskActors(this);
            if (ObjectUtils.isNotEmpty(taskActors)) {
                for (FlwTaskActor taskActor : taskActors) {
                    if (findTaskActor) {
                        // 找到下一个执行人
                        nextNodeAssignee = NodeAssignee.of(taskActor);
                        break;
                    }

                    // 判断找到当前任务实际办理人
                    if (Objects.equals(taskActor.getActorId(), assigneeId)) {
                        findTaskActor = true;
                    }
                }
            }
        } else {
            /*
             * 模型中去找下一个执行者
             */
            for (NodeAssignee nodeAssignee : nodeAssigneeList) {
                if (findTaskActor) {
                    // 找到下一个执行人
                    nextNodeAssignee = nodeAssignee;
                    break;
                }
                if (Objects.equals(nodeAssignee.getId(), assigneeId)) {
                    findTaskActor = true;
                }
            }
        }
        return nextNodeAssignee;
    }

    /**
     * 获取所有父节点条件节点子节点key列表
     */
    public List<String> parentConditionNodeKeys() {
        return ModelHelper.getParentConditionNodeKeys(this);
    }

    /**
     * 执行触发器
     *
     * @param execution {@link Execution}
     * @param supplier  执行默认触发器执行函数
     */
    public boolean executeTrigger(Execution execution, Supplier<Boolean> supplier, Function<Execution, Boolean> callAsync) {
        boolean callSupplier = true;
        boolean flag = false;
        String trigger = this.getExtendConfig("trigger", String.class);
        if (null != trigger) {
            try {
                callSupplier = false;
                Class<?> triggerClass = Class.forName(trigger);
                if (TaskTrigger.class.isAssignableFrom(triggerClass)) {
                    TaskTrigger taskTrigger = (TaskTrigger) ObjectUtils.newInstance(triggerClass);
                    flag = taskTrigger.execute(this, execution, callAsync);
                }
            } catch (Exception e) {
                Assert.illegal("trigger execute error:" + e.getMessage());
            }
        }
        // 使用默认触发器
        if (null != supplier && callSupplier) {
            flag = supplier.get();
        }
        Assert.isFalse(flag, "trigger execute error");
        return flag;
    }

    /**
     * 判断抄送任务是否允许执行下一个节点
     */
    public boolean ccExecNextNode(NodeModel ccNextNode) {
        boolean _exec = true;
        // 非直属子节点情况判断分支问题
        if (!Objects.equals(this.nodeKey, ccNextNode.getParentNode().getNodeKey())) {
            // 直接父节点为并行分支或包容分支情况处理
            NodeModel parentNode = this.getParentNode();
            if (TaskType.parallelBranch.eq(parentNode.getType())) {
                // 并行分支
                List<ConditionNode> parallelNodes = parentNode.getParallelNodes();
                if (null != parallelNodes) {
                    // 最后一个并行节点执行下一步
                    NodeModel parallelChildNode = parallelNodes.get(parallelNodes.size() - 1).getChildNode();
                    if (null != parallelChildNode) {
                        _exec = Objects.equals(this.nodeKey, parallelChildNode.getNodeKey());
                    }
                }
            } else if (TaskType.inclusiveBranch.eq(parentNode.getType())) {
                // 包容分支，为最后一个满足条件节点执行下一步
                _exec = Objects.equals(1, FlowDataTransfer.get(FlowConstants.processLastConditionNode));
                if (_exec) {
                    FlowDataTransfer.removeByKey(FlowConstants.processLastConditionNode);
                }
            }
        }
        return _exec;
    }

    /**
     * 克隆基本信息
     * <p>不包含节点信息内容，避免循环递归序列化异常</p>
     *
     * @return 节点模型
     */
    public NodeModel cloneBaseInfo() {
        NodeModel nodeModel = new NodeModel();
        nodeModel.setNodeName(this.nodeName);
        nodeModel.setNodeKey(this.nodeKey);
        nodeModel.setCallProcess(this.callProcess);
        nodeModel.setCallAsync(this.callAsync);
        nodeModel.setCallAi(this.callAi);
        nodeModel.setActionUrl(this.actionUrl);
        nodeModel.setType(this.type);
        nodeModel.setSetType(this.setType);
        nodeModel.setNodeAssigneeList(this.nodeAssigneeList);
        nodeModel.setNodeCandidate(this.nodeCandidate);
        nodeModel.setExamineLevel(this.examineLevel);
        nodeModel.setExamineMode(this.examineMode);
        nodeModel.setGroupStrategy(this.groupStrategy);
        nodeModel.setDirectorLevel(this.directorLevel);
        nodeModel.setDirectorMode(this.directorMode);
        nodeModel.setSelectMode(this.selectMode);
        nodeModel.setTermAuto(this.termAuto);
        nodeModel.setTerm(this.term);
        nodeModel.setTermMode(this.termMode);
        nodeModel.setTypeOfApprove(this.typeOfApprove);
        nodeModel.setPassWeight(this.passWeight);
        nodeModel.setRejectStrategy(this.rejectStrategy);
        nodeModel.setRejectStart(this.rejectStart);
        nodeModel.setRemind(this.remind);
        nodeModel.setAsHandler(this.asHandler);
        nodeModel.setAllowSelection(this.allowSelection);
        nodeModel.setAllowTransfer(this.allowTransfer);
        nodeModel.setAllowAppendNode(this.allowAppendNode);
        nodeModel.setAllowRollback(this.allowRollback);
        nodeModel.setAllowCc(this.allowCc);
        nodeModel.setApproveSelf(this.approveSelf);
        nodeModel.setExtendConfig(this.extendConfig);
        nodeModel.setTriggerType(this.triggerType);
        nodeModel.setDelayType(this.delayType);
        return nodeModel;
    }
}
