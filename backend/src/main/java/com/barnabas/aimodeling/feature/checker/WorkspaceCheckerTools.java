package com.barnabas.aimodeling.feature.checker;

import com.barnabas.aimodeling.model.checker.CheckerJobResponse;

import com.barnabas.aimodeling.platform.llm.tools.ReadOnly;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

@Component
public class WorkspaceCheckerTools {

    private final MerlinCheckerService checkerService;

    public WorkspaceCheckerTools(MerlinCheckerService checkerService) {
        this.checkerService = checkerService;
    }

    @Tool(value = "Runs the Merlin workspace checkers to validate the ENTIRE modeling workspace configuration, "
            + "then returns a report of all findings. Each finding has a severity (CRASH, ERROR, WARNING, "
            + "DEPRECATION, INFO), a message, the file/element location it refers to, and any suggested "
            + "quick-fixes (names and descriptions only — there is no API to apply them automatically, so you "
            + "must fix issues yourself with the modeling tools). Run this after a round of modeling to confirm "
            + "the workspace is valid, and re-run after applying fixes to confirm they resolved the findings.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    @ReadOnly
    public String runWorkspaceCheckers() {
        CheckerJobResponse job = checkerService.runCheckersAndWait(null);
        return CheckerReportFormatter.format(job.checkerResults());
    }
}
