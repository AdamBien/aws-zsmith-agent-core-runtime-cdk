package airhacks;

import airhacks.agent.runtime.boundary.AgentRuntime;

public interface App {

    static void main(String... args) {
        AgentRuntime.serve();
    }

}
