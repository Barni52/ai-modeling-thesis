package com.barnabas.aimodeling.feature.plan;

import com.barnabas.aimodeling.chat.persistence.PlanDocStore;
import com.barnabas.aimodeling.platform.llm.tools.PlanOnly;
import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PlanTools {

    private static final Logger log = LoggerFactory.getLogger(PlanTools.class);

    private final PlanDocStore planDocStore;
    private final ProgressPublisher progressPublisher;

    public PlanTools(PlanDocStore planDocStore, ProgressPublisher progressPublisher) {
        this.planDocStore = planDocStore;
        this.progressPublisher = progressPublisher;
    }

    @Tool(value = "Writes the plan document for this workspace, replacing its previous contents. Use this in PLAN " +
            "mode to record a concise, ordered implementation plan as markdown: a short '## Goal' line followed by " +
            "an ordered list of concrete modeling steps. Call it again with the full text to revise the plan as you " +
            "refine it. The plan is shown to the user to review before they choose to execute it.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @PlanOnly
    public String writePlan(@P("The full plan as markdown: a short '## Goal' section followed by an ordered list of " +
            "concrete modeling steps.") String markdown) {
        String workspaceId = MerlinContextHolder.get().getWorkspaceId();
        String content = markdown == null ? "" : markdown;
        planDocStore.savePlan(workspaceId, content);
        publishPlanUpdated(workspaceId, content);
        return "Plan saved.";
    }

    @Tool(value = "Reads the current plan document for this workspace as markdown, or an empty string if no plan " +
            "exists yet.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String readPlan() {
        String workspaceId = MerlinContextHolder.get().getWorkspaceId();
        return planDocStore.getPlan(workspaceId);
    }

    private void publishPlanUpdated(String workspaceId, String markdown) {
        try {
            progressPublisher.publish(
                    workspaceId,
                    ProgressEvent.of("plan.updated", null, Map.of("markdown", markdown)));
        } catch (RuntimeException e) {
            log.warn("Failed to publish plan.updated: {}", e.toString());
        }
    }
}
