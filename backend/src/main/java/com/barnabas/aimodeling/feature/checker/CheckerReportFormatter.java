package com.barnabas.aimodeling.feature.checker;

import com.barnabas.aimodeling.model.checker.CheckerFinding;
import com.barnabas.aimodeling.model.checker.CheckerQuickFix;
import com.barnabas.aimodeling.model.checker.CheckerSeverity;
import com.barnabas.aimodeling.model.checker.ResourceReference;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class CheckerReportFormatter {

    private static final int MAX_RENDERED = 50;

    private CheckerReportFormatter() {
    }

    static String format(List<CheckerFinding> results) {
        if (results == null || results.isEmpty()) {
            return "Workspace validation passed: no findings.";
        }

        List<CheckerFinding> sorted = new ArrayList<>(results);
        sorted.sort(Comparator.comparingInt(r -> CheckerSeverity.fromWire(r.severity()).order()));

        Map<CheckerSeverity, Integer> totalCounts = countBySeverity(sorted);
        boolean hasBlocking = totalCounts.entrySet().stream()
                .anyMatch(e -> e.getKey().isBlocking() && e.getValue() > 0);

        StringBuilder sb = new StringBuilder();
        sb.append("Workspace validation: ")
                .append(sorted.size())
                .append(sorted.size() == 1 ? " finding" : " findings")
                .append(" — ")
                .append(summarize(totalCounts))
                .append(".\n\n");

        int rendered = Math.min(sorted.size(), MAX_RENDERED);
        for (int i = 0; i < rendered; i++) {
            appendFinding(sb, sorted.get(i));
        }

        if (sorted.size() > MAX_RENDERED) {
            List<CheckerFinding> remainder = sorted.subList(MAX_RENDERED, sorted.size());
            sb.append("… and ")
                    .append(remainder.size())
                    .append(" more (")
                    .append(summarize(countBySeverity(remainder)))
                    .append("). Address the most severe first.\n");
        }

        if (hasBlocking) {
            sb.append("\nFix all CRASH and ERROR findings using the modeling tools, then run this tool again to " +
                    "confirm.");
        }

        return sb.toString();
    }

    private static void appendFinding(StringBuilder sb, CheckerFinding result) {
        CheckerSeverity severity = CheckerSeverity.fromWire(result.severity());
        String message = result.translatedMessage() == null ? "(no message)" : result.translatedMessage();
        sb.append('[').append(severity.name()).append("] ").append(message).append('\n');
        sb.append("  at: ").append(locationOf(result)).append('\n');
        if (result.quickfixes() != null) {
            for (CheckerQuickFix fix : result.quickfixes()) {
                if (fix == null) continue;
                sb.append("  fix: ").append(fix.name() == null ? "(unnamed)" : fix.name());
                if (fix.description() != null && !fix.description().isBlank()) {
                    sb.append(" — ").append(fix.description());
                }
                sb.append('\n');
            }
        }
    }

    private static String locationOf(CheckerFinding result) {
        List<ResourceReference> refs = result.resourceReferences();
        if (refs != null) {
            for (ResourceReference ref : refs) {
                if (ref != null && ref.location() != null && !ref.location().isBlank()) {
                    return ref.location();
                }
            }
        }
        return "(workspace-level)";
    }

    private static Map<CheckerSeverity, Integer> countBySeverity(List<CheckerFinding> results) {
        Map<CheckerSeverity, Integer> counts = new EnumMap<>(CheckerSeverity.class);
        for (CheckerFinding result : results) {
            counts.merge(CheckerSeverity.fromWire(result.severity()), 1, Integer::sum);
        }
        return counts;
    }

    private static String summarize(Map<CheckerSeverity, Integer> counts) {
        List<String> parts = new ArrayList<>();
        for (CheckerSeverity severity : CheckerSeverity.values()) {
            int count = counts.getOrDefault(severity, 0);
            if (count > 0) {
                parts.add(count + " " + severity.name());
            }
        }
        return String.join(", ", parts);
    }
}
