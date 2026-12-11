package com.barnabas.aimodeling.platform.llm.tools;

import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.agent.tool.ToolSpecifications;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@Component
public class ToolMethodScanner {

    public record ScannedTool(Object bean, Method method, ToolSpecification specification,
                              boolean readOnly, boolean planOnly) {
    }

    public List<ScannedTool> scan(List<Object> beans) {
        List<ScannedTool> tools = new ArrayList<>();
        for (Object bean : beans) {
            for (Method method : bean.getClass().getDeclaredMethods()) {
                if (!method.isAnnotationPresent(Tool.class)) continue;
                tools.add(new ScannedTool(
                        bean,
                        method,
                        ToolSpecifications.toolSpecificationFrom(method),
                        method.isAnnotationPresent(ReadOnly.class),
                        method.isAnnotationPresent(PlanOnly.class)));
            }
        }
        return tools;
    }
}
