package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.api.AcknowledgeRequest;
import com.barnabas.aimodeling.model.changelog.api.ChangeMarkersResponse;
import com.barnabas.aimodeling.model.changelog.api.ChangeTurn;
import com.barnabas.aimodeling.model.changelog.api.ChangesPreview;
import com.barnabas.aimodeling.model.changelog.api.RevertRequest;
import com.barnabas.aimodeling.model.changelog.api.RevertResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/changes")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class ChangeController {

    private final ChangeQueryService changeQueryService;
    private final ChangePreviewService changePreviewService;
    private final RevertService revertService;

    public ChangeController(ChangeQueryService changeQueryService,
                            ChangePreviewService changePreviewService,
                            RevertService revertService) {
        this.changeQueryService = changeQueryService;
        this.changePreviewService = changePreviewService;
        this.revertService = revertService;
    }

    @GetMapping("/{workspaceId}")
    public List<ChangeTurn> listTurns(@PathVariable String workspaceId) {
        return changeQueryService.listTurns(workspaceId);
    }

    @GetMapping("/{workspaceId}/markers")
    public ChangeMarkersResponse markers(@PathVariable String workspaceId) {
        return changeQueryService.markers(workspaceId);
    }

    @PostMapping("/{workspaceId}/acknowledge")
    public ResponseEntity<Void> acknowledge(@PathVariable String workspaceId,
                                            @RequestBody AcknowledgeRequest request) {
        changeQueryService.acknowledge(workspaceId, request.upToTurnId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{workspaceId}/preview")
    public ChangesPreview preview(@PathVariable String workspaceId,
                                  @RequestParam String anchorTurnId) {
        return changePreviewService.preview(workspaceId, anchorTurnId);
    }

    @PostMapping("/{workspaceId}/revert")
    public RevertResult revert(@PathVariable String workspaceId,
                               @RequestBody RevertRequest request) {
        return revertService.revert(workspaceId, request.anchorTurnId());
    }

    @ExceptionHandler(PreviewConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(PreviewConflictException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", e.reason());
        if (e.blockingTurnId() != null) {
            body.put("blockingTurnId", e.blockingTurnId());
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }
}
