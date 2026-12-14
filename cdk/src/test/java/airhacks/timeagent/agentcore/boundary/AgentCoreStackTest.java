package airhacks.timeagent.agentcore.boundary;

import static airhacks.timeagent.agentcore.Requirement.Rn.R1_1;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_2;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_3;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_4;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import airhacks.timeagent.agentcore.Requirement;
import software.amazon.awscdk.App;
import software.amazon.awscdk.StackProps;

public class AgentCoreStackTest {

    static final ObjectMapper JSON = new ObjectMapper();
    static final String RUNTIME_TYPE = "AWS::BedrockAgentCore::Runtime";

    static JsonNode template;
    static String assetManifest;

    @BeforeAll
    static void synthesize() throws IOException {
        var app = new App();
        var stack = new AgentCoreStack(app, "test", StackProps.builder().build());
        var assembly = app.synth();
        var artifact = assembly.getStackArtifact(stack.getArtifactId());
        template = JSON.valueToTree(artifact.getTemplate());
        assetManifest = Files.readString(Path.of(assembly.getDirectory(), stack.getArtifactId() + ".assets.json"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provisionRuntimeCases")
    void provisionRuntime(Requirement.Rn requirement, BooleanSupplier satisfied) {
        assertThat(satisfied.getAsBoolean())
                .as("%s — %s", requirement, requirement.statement())
                .isTrue();
    }

    static Stream<Arguments> provisionRuntimeCases() {
        return Stream.of(
                Arguments.of(R1_1, (BooleanSupplier) AgentCoreStackTest::declaresRuntimeWithContainerImage),
                Arguments.of(R1_2, (BooleanSupplier) AgentCoreStackTest::targetsArm64),
                Arguments.of(R1_3, (BooleanSupplier) AgentCoreStackTest::runsUnderExecutionRole),
                Arguments.of(R1_4, (BooleanSupplier) AgentCoreStackTest::exposesRuntimeIdentityOutput));
    }

    static JsonNode runtimeResource() {
        var resources = template.get("Resources");
        return resources.valueStream()
                .filter(AgentCoreStackTest::isAgentRuntime)
                .findFirst()
                .orElse(JSON.missingNode());
    }

    static boolean isAgentRuntime(JsonNode resource) {
        return RUNTIME_TYPE.equals(resource.path("Type").asText());
    }

    static boolean declaresRuntimeWithContainerImage() {
        var containerUri = runtimeResource().at("/Properties/AgentRuntimeArtifact/ContainerConfiguration/ContainerUri");
        return !containerUri.isMissingNode();
    }

    static boolean targetsArm64() {
        return assetManifest.contains("linux/arm64");
    }

    static boolean runsUnderExecutionRole() {
        var roleArn = runtimeResource().at("/Properties/RoleArn");
        var assumedByAgentCore = template.get("Resources").toString().contains("bedrock-agentcore.amazonaws.com");
        return roleArn.toString().contains("Fn::GetAtt") && assumedByAgentCore;
    }

    static boolean exposesRuntimeIdentityOutput() {
        return template.path("Outputs").toString().contains("AgentRuntimeArn");
    }
}
