# agent

## About

A [zsmith](https://github.com/AdamBien/zsmith) agent serving the [AWS Bedrock AgentCore Runtime](https://docs.aws.amazon.com/bedrock-agentcore/latest/devguide/agents-tools-runtime.html) contract: `POST /invocations` and `GET /ping` on port 8080. It answers every invocation with the current UTC time, read from the `utc_time` tool.

zsmith (`com.airhacks:zsmith`) is resolved from Maven Central and packaged with the agent into a single executable `target/agent.jar`.

## Prerequisites

Java 25+, Maven

## Build & run

```
mvn clean package
java -jar target/agent.jar
```

```
curl localhost:8080/ping
curl -X POST -d '{"prompt":"what time is it?"}' localhost:8080/invocations
```

An invocation is answered with zsmith's result envelope: `{"response":"…","status":"success"}`.

## Configuration

zsmith loads `app.properties` from the working directory, then `~/.zsmith/app.properties`, `~/.zsmith/timeagent/app.properties` and `./timeagent/app.properties`; `-D` system properties override all of them.

- [app.properties](app.properties) holds the non-secret configuration and is copied into the container image. It allows the `utc_time` tool, because a server cannot confirm a tool call on stdin.
- An LLM is required. Configure `anthropic.api.key` for the Anthropic API, or `llm.provider=bedrock`, `bedrock.region` and `bedrock.api.key` for Amazon Bedrock. Keep keys out of the committed `app.properties`.

## Specification

The capability spec lives in [package-info.java](src/main/java/airhacks/agent/runtime/package-info.java) ([sbce.space](https://sbce.space)).
