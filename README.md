# aws-zsmith-agent-core-runtime-cdk

A minimalistic [AWS Bedrock AgentCore Runtime](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/agents-tools-runtime.html) agent implemented with [zsmith](https://github.com/AdamBien/zsmith), a zero-dependency Java 25 AI agent harness, and deployed as an ARM64 container image via AWS CDK.

The sample agent answers every invocation with the current UTC time, read from a `utc_time` tool and returned in zsmith's result envelope: `{"response":"…","status":"success"}`.

## Modules

- [agent](agent/) — a zsmith agent serving the runtime contract: `POST /invocations` and `GET /ping` on port 8080, packaged with zsmith (`com.airhacks:zsmith` from Maven Central) as a single `agent.jar` into an [Amazon Corretto 25](https://aws.amazon.com/corretto/) container image.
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

The agent calls its model through Amazon Bedrock with a [Bedrock API key](https://docs.aws.amazon.com/bedrock/latest/userguide/api-keys.html), read at startup from a Parameter Store SecureString in the stack's region. Create it once, before the first invocation:

```
aws ssm put-parameter --region eu-central-1 --name /timeagent/bedrock.api.key --type SecureString --value bedrock-api-...
```

The Bedrock region and the model are set in [agent/app.properties](agent/app.properties) (`bedrock.region`, `claude.model`); the account needs access to that model in that region.

The stack grants the runtime's execution role read access to that parameter and passes its ARN as `BEDROCK_API_KEY_PARAMETER`. The agent reads the key once, when the runtime starts: after changing the value, redeploy or wait for a new runtime session.
