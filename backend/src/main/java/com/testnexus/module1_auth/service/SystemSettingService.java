package com.testnexus.module1_auth.service;

import com.testnexus.module1_auth.dto.SystemSettingDto;
import com.testnexus.module1_auth.entity.SystemSetting;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.repository.SystemSettingRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SystemSettingService {

    private final SystemSettingRepository repo;
    private final AuditLogService audit;

    public SystemSettingService(SystemSettingRepository repo, AuditLogService audit) {
        this.repo = repo; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<SystemSettingDto.Response> list() {
        return repo.findAll().stream().map(SystemSettingDto.Response::new).toList();
    }

    @Transactional(readOnly = true)
    public SystemSettingDto.Response get(String key) {
        return repo.findBySettingKey(key).map(SystemSettingDto.Response::new)
                .orElseThrow(() -> new EntityNotFoundException("Setting not found: " + key));
    }

    /** Creates the setting if it does not exist yet, otherwise updates its value. */
    @Transactional
    public SystemSettingDto.Response upsert(String key, SystemSettingDto.UpdateRequest req, User actor, String ip) {
        SystemSetting s = repo.findBySettingKey(key).orElseGet(() -> {
            SystemSetting n = new SystemSetting();
            n.setSettingKey(key);
            n.setSettingType(req.getSettingType() != null ? req.getSettingType() : "STRING");
            return n;
        });
        String old = s.getSettingValue();
        s.setSettingValue(req.getValue());
        if (req.getDescription() != null) s.setDescription(req.getDescription());
        s.setUpdatedBy(actor.getId());
        SystemSetting saved = repo.save(s);
        audit.log(actor, "UPDATE_SETTING", "SystemSetting", saved.getId(), old, req.getValue(), ip);
        return new SystemSettingDto.Response(saved);
    }
}
