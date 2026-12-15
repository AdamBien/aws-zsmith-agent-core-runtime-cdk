package airhacks.agent.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import airhacks.agent.deployment.DeployedAgent;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockagentcore.BedrockAgentCoreClient;
import software.amazon.awssdk.services.bedrockagentcore.model.InvokeAgentRuntimeRequest;

/// Two runtime sessions against the same deployed agent: each is addressed by its own
/// `runtimeSessionId`, served concurrently, and answered independently.
public class TimeAgentSessionsIT {

    static final String PAYLOAD = """
            {"prompt":"what time is it?"}""";

    static Optional<String> agentArn;
    static BedrockAgentCoreClient client;

    record SessionAnswer(String sessionId, String content) {
    }

    @BeforeAll
    static void configuration() {
        agentArn = DeployedAgent.agentArn();
        client = agentArn.map(arn -> BedrockAgentCoreClient.builder()
                .region(DeployedAgent.region(arn))
                .build())
                .orElse(null);
    }

    @Test
    @DisplayName("R1.1 R1.4 — two concurrent sessions each answer with the current UTC instant under their own session id")
    void twoSessionsAnswerIndependently() {
        assumeTrue(agentArn.isPresent(),
                "no cdk deployment outputs (../cdk/target/cdk-outputs.json) and agent.arn not configured — deploy first or pass -Dagent.arn");
        var firstSession = newSessionId();
        var secondSession = newSessionId();

        var first = CompletableFuture.supplyAsync(() -> invoke(firstSession));
        var second = CompletableFuture.supplyAsync(() -> invoke(secondSession));
        var firstAnswer = first.join();
        var secondAnswer = second.join();

        assertThat(firstAnswer.sessionId()).isEqualTo(firstSession);
        assertThat(secondAnswer.sessionId()).isEqualTo(secondSession);
        TimeAgentIT.assertAnswersWithCurrentTime(firstAnswer.content());
        TimeAgentIT.assertAnswersWithCurrentTime(secondAnswer.content());
    }

    /// AgentCore requires at least 33 characters; a UUID has 36.
    static String newSessionId() {
        return UUID.randomUUID().toString();
    }

    static SessionAnswer invoke(String sessionId) {
        var request = InvokeAgentRuntimeRequest.builder()
                .agentRuntimeArn(agentArn.get())
                .runtimeSessionId(sessionId)
                .payload(SdkBytes.fromUtf8String(PAYLOAD))
                .contentType("application/json")
                .build();
        try (var response = client.invokeAgentRuntime(request)) {
            var content = new String(response.readAllBytes(), StandardCharsets.UTF_8);
            return new SessionAnswer(response.response().runtimeSessionId(), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
