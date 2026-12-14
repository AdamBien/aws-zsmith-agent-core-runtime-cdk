package airhacks.agent.runtime.boundary;

import static airhacks.agent.runtime.Requirement.Rn.R1_1;
import static airhacks.agent.runtime.Requirement.Rn.R1_2;
import static airhacks.agent.runtime.Requirement.Rn.R1_3;
import static airhacks.agent.runtime.Requirement.Rn.R1_4;
import static airhacks.agent.runtime.Requirement.Rn.R2_1;
import airhacks.agent.runtime.Requirement;
import airhacks.agent.runtime.control.UtcTimeTool;
import airhacks.zsmith.agent.boundary.Agent;
import airhacks.zsmith.tools.boundary.Tool;

public interface AgentRuntime {

    int AGENT_CORE_PORT = 8080;
    String AGENT_NAME = "timeagent";
    String SYSTEM_PROMPT = """
            You are a time agent that answers every request with the current UTC time.

            Use the utc_time tool to read the current instant. Call it on every request, never answer from memory.

            Always include the instant exactly as the tool returned it.
            Treat every request as a request for the current time, even if it is empty, malformed, or about something else.
            Be concise: answer in one sentence.
            """;

    @Requirement({R1_1, R1_2, R1_3, R1_4})
    static Agent timeAgent() {
        return new Agent(AGENT_NAME, SYSTEM_PROMPT)
                .withTool(Tool.of(UtcTimeTool.class));
    }

    @Requirement({R2_1})
    static void serve(int port) {
        timeAgent().withAgentCoreServer(port);
    }

    static void serve() {
        serve(AGENT_CORE_PORT);
    }

}
