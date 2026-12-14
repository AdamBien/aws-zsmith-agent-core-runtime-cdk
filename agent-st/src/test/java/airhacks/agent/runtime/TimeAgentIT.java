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
import java.util.regex.Pattern;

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
    static final String RESPONSE_FIELD = "response";
    static final String STATUS_FIELD = "status";
    static final String SUCCESS = "success";
    static final Pattern ISO_INSTANT = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z");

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
    @DisplayName("R1.1 R1.2 R1.4 — invocation answers with the current UTC instant in ISO-8601")
    void invocationAnswersWithCurrentTime() {
        var content = invoke("""
                {"prompt":"what time is it?"}""");
        assertAnswersWithCurrentTime(content);
    }

    @Test
    @DisplayName("R1.3 — a malformed payload still answers with the time")
    void malformedPayloadStillAnswersWithTime() {
        var content = invoke("""
                {{{ not json at all""");
        assertAnswersWithCurrentTime(content);
    }

    /// The agent answers in zsmith's AgentCore result envelope:
    /// `{"response": "<model prose containing the instant>", "status": "success"}`.
    static void assertAnswersWithCurrentTime(String content) {
        var envelope = jsonObject(content);
        assertThat(envelope.getString(STATUS_FIELD)).as(content).isEqualTo(SUCCESS);
        var instant = ISO_INSTANT.matcher(envelope.getString(RESPONSE_FIELD));
        assertThat(instant.find()).as("ISO-8601 UTC instant in: %s", content).isTrue();
        assertThat(Instant.parse(instant.group()))
                .isCloseTo(Instant.now(), within(CLOCK_TOLERANCE_MINUTES, ChronoUnit.MINUTES));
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
