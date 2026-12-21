package com.testnexus.module1_auth.service;

import com.testnexus.module1_auth.dto.AuditLogDto;
import com.testnexus.module1_auth.entity.AuditLog;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records significant administrative actions for the Head Admin to review. */
@Service
public class AuditLogService {

    private final AuditLogRepository repo;

    public AuditLogService(AuditLogRepository repo) { this.repo = repo; }

    @Transactional
    public void log(User actor, String action, String entity, Long entityId,
                    String oldValue, String newValue) {
        log(actor, action, entity, entityId, oldValue, newValue, null);
    }

    @Transactional
    public void log(User actor, String action, String entity, Long entityId,
                    String oldValue, String newValue, String ip) {
        repo.save(new AuditLog(
                actor != null ? actor.getId() : null,
                actor != null ? actor.getName() : "system",
                action, entity, entityId, oldValue, newValue, ip));
    }

    @Transactional(readOnly = true)
    public Page<AuditLogDto.Response> list(int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        return repo.findAllByOrderByTimestampDesc(PageRequest.of(Math.max(page, 0), safeSize))
                .map(AuditLogDto.Response::new);
    }
}
