package dev.sanadev.financas.audit;

import dev.sanadev.financas.common.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
public class AuditController {
    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/deleted/{entityType}")
    public List<DeletedAuditEntryResponse> deleted(Authentication authentication, @PathVariable AuditEntityType entityType) {
        return auditService.deleted(CurrentUser.id(authentication), entityType);
    }

    @GetMapping("/{entityType}/{entityId}")
    public List<AuditLogResponse> history(Authentication authentication, @PathVariable AuditEntityType entityType,
                                          @PathVariable UUID entityId) {
        return auditService.history(CurrentUser.id(authentication), entityType, entityId);
    }
}
