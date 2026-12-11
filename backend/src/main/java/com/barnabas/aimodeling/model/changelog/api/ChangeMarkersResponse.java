package com.barnabas.aimodeling.model.changelog.api;

import java.util.List;

public record ChangeMarkersResponse(List<ChangeMarkersFileEntry> files) {
}
