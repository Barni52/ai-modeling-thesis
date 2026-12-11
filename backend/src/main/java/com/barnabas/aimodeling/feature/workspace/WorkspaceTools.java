package com.barnabas.aimodeling.feature.workspace;

import com.barnabas.aimodeling.feature.regressiontest.MerlinRegressionTestService;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

@Component
public class WorkspaceTools {

    private final MerlinRegressionTestService regressionTestService;

    public WorkspaceTools(MerlinRegressionTestService regressionTestService) {
        this.regressionTestService = regressionTestService;
    }

    @Tool(value = "Publishes the current state of the workspace to the user's own sandbox tenant and waits for the "
            + "publish job to finish, so the user can try the model in the configurator. Call it when the user asks "
            + "to publish, or after a round of modeling is complete and verified. It deploys the WHOLE workspace as "
            + "it currently is, so make sure the model is valid (runWorkspaceCheckers, checkModelLoads) before "
            + "publishing.")
    public String publishWorkspace() {
        regressionTestService.publishSandboxAndWait();
        return "Workspace published to the sandbox tenant.";
    }
}
