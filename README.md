# aws-java-agent-core-runtime-cdk

A minimalistic [AWS Bedrock AgentCore Runtime](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/agents-tools-runtime.html) agent implemented with plain Java 25 (zero dependencies, `jdk.httpserver`) and deployed as an ARM64 container image via AWS CDK.

The sample agent answers every invocation with the current UTC time as JSON.

## Modules

- [agent](agent/) — the runtime contract: `POST /invocations` and `GET /ping` on port 8080, packaged as `agent.jar` into an [Amazon Corretto 25](https://aws.amazon.com/corretto/) container image.
- [cdk](cdk/) — Java CDK app provisioning a `bedrockagentcore.Runtime` from the agent's Dockerfile as a [container image asset](https://docs.aws.amazon.com/cdk/v2/guide/build-containers.html). Outputs the runtime ARN and the SigV4-signed invocation URI.
- [agent-st](agent-st/) — system tests invoking the deployed runtime with the AWS SDK (`BedrockAgentCoreClient`).

## Prerequisites

Java 25, Maven, Docker, AWS CDK CLI, AWS credentials with a [bootstrapped](https://docs.aws.amazon.com/cdk/v2/guide/bootstrapping.html) account.

## Build and Deploy

```
./buildAndDeploy.sh
```

Builds `agent.jar`, then deploys the CDK stack — the container image is built and pushed during `cdk deploy`. Use `buildAndDeployDontAsk.sh` to skip approval prompts, `cdk/destroy.sh` to tear down.

## System Tests

```
cd agent-st && mvn verify
```

The tests read the runtime ARN from `cdk/target/cdk-outputs.json` (written on deploy); override with `-Dagent.arn=<runtime-arn>`. They are skipped when no deployment is configured.

## Configuration

The target region is set in [cdk/app.properties](cdk/app.properties) (`stack.props.region`).
