package test.mysql;

import com.aizuda.bpm.engine.entity.FlwInstance;
import com.aizuda.bpm.engine.entity.FlwTask;
import com.aizuda.bpm.engine.handler.FlowAiHandler;
import com.openai.core.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import test.mysql.config.TestSpringAiHandler;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class TestSpringAiHandle extends MysqlTest {
    private FlowAiHandler previousHandler;
    private boolean handlerInstalled;

    @BeforeEach
    void configureModel() {
        OpenAiChatModel model = OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder()
                        .baseUrl("http://127.0.0.1:8888/v1")
                        .apiKey("sk-unsloth-c49a6ecc3514e3df13d1b6821626cb4c")
                        .model("prithivMLmods/JEV-27B-VL-GGUF")
                        .timeout(Duration.ofSeconds(60))
                        .maxRetries(0)
                        .build())
                .httpClientBuilderCustomizer(builder -> builder.timeout(Timeout.builder()
                        .connect(Duration.ofSeconds(10))
                        .read(Duration.ofSeconds(60))
                        .request(Duration.ofSeconds(60))
                        .build()))
                .build();
        previousHandler = flowLongEngine.getContext().getFlowAiHandler();
        flowLongEngine.getContext().setFlowAiHandler(new TestSpringAiHandler(model));
        handlerInstalled = true;
        processId = deployByResource("test/springAiHandle.json", testCreator);
    }

    @AfterEach
    void restoreHandler() {
        if (handlerInstalled) {
            flowLongEngine.getContext().setFlowAiHandler(previousHandler);
        }
    }

    @Test
    void realModelRoutesAndApprovesLeaveRequest() {
        Map<String, Object> args = new HashMap<>();
        args.put("content", "申请年假7天，年假余额10天，已完成工作交接，请审批。");
        args.put("day", 7);
        args.put("remainingDays", 10);
        args.put("handoverComplete", true);
        FlwInstance instance = flowLongEngine.startInstanceById(processId, testCreator, args).orElseThrow();
        assertEquals("PASS", args.get("_ai_decision"), "必须收到模型真实审批通过结果");
        assertNotNull(args.get("_ai_advice"));
        assertNotNull(args.get("_ai_model"));

        List<FlwTask> active = flowLongEngine.queryService().getTasksByInstanceId(instance.getId());
        assertEquals(1, active.size());
        assertEquals("审核B", active.get(0).getTaskName(), "AI 审核A通过后应流转到人工审核B");
    }
}
