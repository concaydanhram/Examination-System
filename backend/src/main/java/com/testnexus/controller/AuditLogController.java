package com.testnexus.controller;

import com.testnexus.dto.AuditLogDto;
import com.testnexus.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogService audit;

    public AuditLogController(AuditLogService audit) { this.audit = audit; }

    /** Head Admin only (enforced in SecurityConfig). */
    @GetMapping
    public Page<AuditLogDto.Response> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return audit.list(page, size);
    }
}
