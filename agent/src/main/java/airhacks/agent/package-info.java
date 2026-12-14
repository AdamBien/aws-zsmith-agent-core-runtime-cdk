/// # Time Agent
/// > Answer every AgentCore Runtime invocation with the current UTC time.
///
/// ## Ubiquitous language
/// - Invocation — a single AgentCore Runtime request for the agent's answer. Owned by `runtime`.
/// - Current time — the present UTC instant, ISO-8601 formatted. Owned by `runtime`.
///
/// ## Decisions
/// - D1 — `runtime` and `timeteller` are separate BCs. _(why: the AgentCore service contract and the domain answer evolve independently; rejected: single `timeagent` BC)_ — superseded by D2.
/// - D2 — `timeteller` is folded into `runtime`; the system is a single BC. _(why: one tiny domain answer does not warrant a second boundary; rejected: the two-BC split of D1)_
/// - D3 — The agent is a [zsmith](https://github.com/AdamBien/zsmith) agent resolved from Maven Central; zsmith serves the AgentCore contract and runs the reasoning loop. _(why: the contract server and the agentic loop are framework concerns; rejected: the hand-written `jdk.httpserver` endpoint without an LLM)_
///
/// ## Stack
/// - java-cli-app (Maven) · zsmith-agent · base package `airhacks.agent`
package airhacks.agent;
