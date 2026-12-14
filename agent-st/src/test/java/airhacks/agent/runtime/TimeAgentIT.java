package airhacks.agent.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import airhacks.agent.deployment.DeployedAgent;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockagentcore.BedrockAgentCoreClient;
import software.amazon.awssdk.services.bedrockagentcore.model.InvokeAgentRuntimeRequest;

public class TimeAgentIT {

    static final long CLOCK_TOLERANCE_MINUTES = 5;
    static final String TIME_FIELD = "time";

    static Optional<String> agentArn;
    static BedrockAgentCoreClient client;

    @BeforeAll
    static void configuration() {
        agentArn = DeployedAgent.agentArn();
        client = agentArn.map(arn -> BedrockAgentCoreClient.builder()
                .region(DeployedAgent.region(arn))
                .build())
                .orElse(null);
    }

    static boolean deploymentConfigured() {
        return agentArn.isPresent();
    }

    static void requireDeployment() {
        assumeTrue(deploymentConfigured(),
                "no cdk deployment outputs (../cdk/target/cdk-outputs.json) and agent.arn not configured — deploy first or pass -Dagent.arn");
    }

    @Test
    @DisplayName("R1.1 R1.2 R1.4 — invocation answers with the current UTC instant as JSON")
    void invocationAnswersWithCurrentTime() {
        var content = invoke("""
                {"prompt":"what time is it?"}""");
        var timeResponse = jsonObject(content);
        assertThat(timeResponse.keySet()).containsExactly(TIME_FIELD);
        var time = Instant.parse(timeResponse.getString(TIME_FIELD));
        assertThat(time).isCloseTo(Instant.now(), within(CLOCK_TOLERANCE_MINUTES, ChronoUnit.MINUTES));
    }

    @Test
    @DisplayName("R1.3 — a malformed payload still answers with the time")
    void malformedPayloadStillAnswersWithTime() {
        var content = invoke("""
                {{{ not json at all""");
        assertThat(jsonObject(content).keySet()).containsExactly(TIME_FIELD);
    }

    static JsonObject jsonObject(String content) {
        try (var reader = Json.createReader(new StringReader(content))) {
            return reader.readObject();
        }
    }

    static String invoke(String payload) {
        requireDeployment();
        return invoke(agentArn.get(), payload);
    }

    static String invoke(String arn, String payload) {
        var request = InvokeAgentRuntimeRequest.builder()
                .agentRuntimeArn(arn)
                .payload(SdkBytes.fromUtf8String(payload))
                .contentType("application/json")
                .build();
        try (var response = client.invokeAgentRuntime(request)) {
            return new String(response.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
