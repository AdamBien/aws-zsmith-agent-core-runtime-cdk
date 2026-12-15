package airhacks.timeagent.agentcore.boundary;

import static airhacks.timeagent.agentcore.Requirement.Rn.R1_1;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_2;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_3;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_4;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_5;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_6;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_7;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_8;
import static airhacks.timeagent.agentcore.Requirement.Rn.R1_9;
import airhacks.ConventionalDefaults;
import airhacks.timeagent.agentcore.Requirement;
import java.util.List;
import java.util.Map;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.bedrockagentcore.AgentRuntimeArtifact;
import software.amazon.awscdk.services.bedrockagentcore.LogType;
import software.amazon.awscdk.services.bedrockagentcore.LoggingConfig;
import software.amazon.awscdk.services.bedrockagentcore.LoggingDestination;
import software.amazon.awscdk.services.bedrockagentcore.Memory;
import software.amazon.awscdk.services.bedrockagentcore.MemoryProps;
import software.amazon.awscdk.services.bedrockagentcore.ProtocolType;
import software.amazon.awscdk.services.bedrockagentcore.Runtime;
import software.amazon.awscdk.services.bedrockagentcore.RuntimeNetworkConfiguration;
import software.amazon.awscdk.services.bedrockagentcore.RuntimeProps;
import software.amazon.awscdk.services.ecr.assets.DockerImageAssetOptions;
import software.amazon.awscdk.services.ecr.assets.Platform;
import software.amazon.awscdk.services.logs.ILogGroup;
import software.amazon.awscdk.services.logs.LogGroup;
import software.amazon.awscdk.services.logs.RetentionDays;
import software.amazon.awscdk.services.ssm.IStringParameter;
import software.amazon.awscdk.services.ssm.SecureStringParameterAttributes;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;

public class AgentCoreStack extends Stack {

    static final String AGENT_CONTEXT_DIRECTORY = "../agent";
    static final String API_KEY_PARAMETER_VARIABLE = "BEDROCK_API_KEY_PARAMETER";
    static final String MEMORY_ARN_VARIABLE = "AGENTCORE_MEMORY_ARN";
    static final int EVENT_RETENTION_DAYS = 30;

    @Requirement({R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9})
    public AgentCoreStack(Construct scope, String appName, StackProps stackProps) {
        super(scope, ConventionalDefaults.stackName(appName, "agentcore"), stackProps);
        var apiKey = apiKeyParameter(appName);
        var memory = memory(appName);
        var runtime = new Runtime(this, "TimeAgentRuntime", RuntimeProps.builder()
                .runtimeName(appName)
                .agentRuntimeArtifact(agentImage())
                .networkConfiguration(RuntimeNetworkConfiguration.usingPublicNetwork())
                .protocolConfiguration(ProtocolType.HTTP)
                .environmentVariables(Map.of(
                        API_KEY_PARAMETER_VARIABLE, apiKey.getParameterArn(),
                        MEMORY_ARN_VARIABLE, memory.getMemoryArn()))
                .tracingEnabled(true)
                .loggingConfigs(vendedLogs(appName))
                .build());
        apiKey.grantRead(runtime);
        memory.grantWrite(runtime);
        memory.grantReadShortTermMemory(runtime);
        CfnOutput.Builder.create(this, "AgentRuntimeArn")
                .value(runtime.getAgentRuntimeArn())
                .build();
        CfnOutput.Builder.create(this, "AgentInvocationUri")
                .value(invocationUri(runtime))
                .build();
    }

    /// Without a memory strategy the memory holds short-term events only: the facts the agent is asked to remember.
    Memory memory(String appName) {
        return new Memory(this, "TimeAgentMemory", MemoryProps.builder()
                .memoryName(appName)
                .description("facts the %s is asked to remember".formatted(appName))
                .expirationDuration(Duration.days(EVENT_RETENTION_DAYS))
                .build());
    }

    /// Application logs (one record per invocation) and usage logs (resource consumption per session) are
    /// [vended logs](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/observability-configure.html),
    /// delivered by the service — independent of what the container writes to stdout.
    List<LoggingConfig> vendedLogs(String appName) {
        var destination = LoggingDestination.cloudWatchLogs(vendedLogGroup(appName));
        return List.of(
                vendedLog(LogType.APPLICATION_LOGS, destination),
                vendedLog(LogType.USAGE_LOGS, destination));
    }

    static LoggingConfig vendedLog(LogType logType, LoggingDestination destination) {
        return LoggingConfig.builder()
                .logType(logType)
                .destination(destination)
                .build();
    }

    ILogGroup vendedLogGroup(String appName) {
        return LogGroup.Builder.create(this, "VendedLogs")
                .logGroupName(vendedLogGroupName(appName))
                .retention(RetentionDays.ONE_WEEK)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
    }

    public static String vendedLogGroupName(String appName) {
        return "/aws/vendedlogs/bedrock-agentcore/%s".formatted(appName);
    }

    /// The LLM API key is a SecureString created outside of this stack (CloudFormation cannot create one):
    /// `/<appName>/bedrock.api.key`. The runtime only learns the parameter's ARN and reads the value at startup.
    IStringParameter apiKeyParameter(String appName) {
        var attributes = SecureStringParameterAttributes.builder()
                .parameterName(apiKeyParameterName(appName))
                .build();
        return StringParameter.fromSecureStringParameterAttributes(this, "BedrockApiKey", attributes);
    }

    public static String apiKeyParameterName(String appName) {
        return "/%s/bedrock.api.key".formatted(appName);
    }

    /// The [InvokeAgentRuntime](https://docs.aws.amazon.com/bedrock-agentcore/latest/APIReference/API_InvokeAgentRuntime.html)
    /// data-plane endpoint; the runtime ARN is URL-encoded into the path. Requests require SigV4 auth.
    String invocationUri(Runtime runtime) {
        var encodedRuntimeArn = "arn%3Aaws%3Abedrock-agentcore%3A" + getRegion() + "%3A" + getAccount()
                + "%3Aruntime%2F" + runtime.getAgentRuntimeId();
        return "https://bedrock-agentcore." + getRegion() + ".amazonaws.com/runtimes/"
                + encodedRuntimeArn + "/invocations?qualifier=DEFAULT";
    }

    /// Packaged as a [CDK container image asset](https://docs.aws.amazon.com/cdk/v2/guide/build-containers.html):
    /// the image is built from the agent module's Dockerfile during deployment and pushed to the bootstrap ECR repository.
    static AgentRuntimeArtifact agentImage() {
        var arm64 = DockerImageAssetOptions.builder()
                .platform(Platform.LINUX_ARM64)
                .build();
        return AgentRuntimeArtifact.fromAsset(AGENT_CONTEXT_DIRECTORY, arm64);
    }
}
