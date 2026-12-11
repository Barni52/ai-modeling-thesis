package com.barnabas.aimodeling.model.workspace;

import com.barnabas.aimodeling.model.file.FileEntry;

import java.util.List;

public record NavigatorElementsResponse(List<ProjectEntry> projects, List<FileEntry> files) {
}
