package airhacks.agent.deployment;

import airhacks.agent.zcfg.ZCfg;
import jakarta.json.Json;
import jakarta.json.JsonValue;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.regions.Region;

/// Resolves the coordinates of the deployed agent runtime.
public interface DeployedAgent {

    Path CDK_OUTPUTS = Path.of("../cdk/target/cdk-outputs.json");
    String AGENT_ARN_OUTPUT = "AgentRuntimeArn";
    String AGENT_ARN_KEY = "agent.arn";

    /// zcfg (`-Dagent.arn=…`, `./app.properties`, `~/.aws-zsmith-agent-core-runtime-cdk/app.properties`)
    /// overrides the default source: the `cdk-outputs.json` that every `cdk deploy --outputs-file` writes.
    static Optional<String> agentArn() {
        ZCfg.load("aws-zsmith-agent-core-runtime-cdk");
        return Optional.ofNullable(ZCfg.string(AGENT_ARN_KEY))
                .filter(arn -> !arn.isBlank())
                .or(DeployedAgent::arnFromCdkOutputs);
    }

    static Region region(String agentArn) {
        return Region.of(agentArn.split(":")[3]);
    }

    static Optional<String> arnFromCdkOutputs() {
        if (!Files.exists(CDK_OUTPUTS))
            return Optional.empty();
        try (var reader = Json.createReader(Files.newBufferedReader(CDK_OUTPUTS))) {
            return reader.readObject()
                    .values().stream()
                    .map(JsonValue::asJsonObject)
                    .map(outputs -> outputs.getString(AGENT_ARN_OUTPUT, null))
                    .filter(Objects::nonNull)
                    .findFirst();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
