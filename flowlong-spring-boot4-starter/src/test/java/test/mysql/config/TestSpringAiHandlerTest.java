package test.mysql.config;

import com.aizuda.bpm.engine.core.Execution;
import com.aizuda.bpm.engine.core.FlowCreator;
import com.aizuda.bpm.engine.core.enums.AiStatus;
import com.aizuda.bpm.engine.model.AiConfig;
import com.aizuda.bpm.engine.model.AiResponse;
import com.aizuda.bpm.engine.model.ConditionNode;
import com.aizuda.bpm.engine.model.NodeModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.Collections;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TestSpringAiHandlerTest {

    @Test
    void mapsStructuredApprovalAndRetainsRawResponse() {
        String raw = "{\"decision\":\"PASS\",\"advice\":\"余额充足\",\"confidence\":0.95}";
        AiResponse response = handler(raw).execute(null, execution(), node());
        assertEquals(AiStatus.SUCCESS, response.getStatus());
        assertTrue(response.isPass());
        assertEquals(0.95, response.getConfidenceOrDefault());
        assertEquals(raw, response.getRawContent());
        assertNotNull(response.getMetrics());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "not json",
            "{\"decision\":\"PASS\",\"advice\":\"ok\",\"confidence\":1.5}",
            "{\"decision\":\"PASS\",\"advice\":\"ok\",\"confidence\":-0.1}",
            "{\"decision\":\"PASS\",\"advice\":\"ok\",\"confidence\":null}",
            "{\"decision\":\"PASS\",\"advice\":\"ok\"}",
            "{\"decision\":\"UNKNOWN\",\"advice\":\"ok\",\"confidence\":0.95}"
    })
    void invalidResponseNeverApproves(String raw) {
        AiResponse response = handler(raw).execute(null, execution(), node());
        assertEquals(AiStatus.FAILURE, response.getStatus());
        assertFalse(response.isPass());
    }

    @Test
    void routeMustBeKnownAndMeetConfidenceThreshold() {
        NodeModel node = node();
        ConditionNode route = new ConditionNode();
        route.setNodeKey("routeA");
        node.setConditionNodes(Collections.singletonList(route));
        Execution execution = execution();
        assertNull(handler("{\"decision\":\"routeA\",\"advice\":\"需复核\",\"confidence\":0.5}")
                .decideRoute(null, execution, node, execution.getArgs()));
        assertNull(handler("{\"decision\":\"unknown\",\"advice\":\"路由\",\"confidence\":0.99}")
                .decideRoute(null, execution, node, execution.getArgs()));
        assertEquals("routeA", handler("{\"decision\":\"routeA\",\"advice\":\"路由\",\"confidence\":0.99}")
                .decideRoute(null, execution, node, execution.getArgs()));
    }

    @Test
    void serviceFailureFallsBackToManual() {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenThrow(new IllegalStateException("service unavailable"));
        TestSpringAiHandler handler = new TestSpringAiHandler(model);
        Execution execution = execution();
        NodeModel node = node();
        AiResponse response = handler.execute(null, execution, node);
        assertEquals(AiStatus.FAILURE, response.getStatus());
        assertTrue(handler.processAiResponse(null, execution, node, response));
        assertFalse(execution.getArgs().containsKey("_ai_decision"));
    }

    private TestSpringAiHandler handler(String raw) {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(
                Collections.singletonList(new Generation(new AssistantMessage(raw)))));
        return new TestSpringAiHandler(model);
    }

    private NodeModel node() {
        NodeModel node = new NodeModel();
        AiConfig config = new AiConfig();
        config.setPromptTemplate("按年假余额审批");
        node.setExtendConfig(Collections.singletonMap("aiConfig", config));
        return node;
    }

    private Execution execution() {
        return new Execution(FlowCreator.ADMIN, new HashMap<>());
    }
}
