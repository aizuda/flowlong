package test.mysql.config;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AiOutput {

    /**
     * 置信度评分 (0.0 - 1.0)
     * <p>
     * 引擎根据此分值决定是直接流转，还是转为"人工复核"
     * </p>
     */
    private Double confidence;

    /**
     * AI 决策结果
     * <p>
     * 对于审批节点：PASS（通过）、REJECT（拒绝）
     * 对于路由节点：返回目标 NodeKey
     * </p>
     */
    private String decision;

    /**
     * AI 审批意见 / 推理过程（Chain of Thought）
     * <p>
     * 用于展示给人工复核或记录到审批历史
     * </p>
     */
    private String advice;

}
