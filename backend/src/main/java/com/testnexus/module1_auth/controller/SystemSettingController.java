package com.testnexus.module1_auth.controller;

import com.testnexus.module1_auth.dto.SystemSettingDto;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.service.SystemSettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/settings")
public class SystemSettingController {

    private final SystemSettingService settings;

    public SystemSettingController(SystemSettingService settings) { this.settings = settings; }

    /** Head Admin only (enforced in SecurityConfig). */
    @GetMapping
    public List<SystemSettingDto.Response> list() { return settings.list(); }

    @GetMapping("/{key}")
    public SystemSettingDto.Response get(@PathVariable String key) { return settings.get(key); }

    @PutMapping("/{key}")
    public SystemSettingDto.Response update(@AuthenticationPrincipal User me, @PathVariable String key,
                                            @Valid @RequestBody SystemSettingDto.UpdateRequest req, HttpServletRequest http) {
        return settings.upsert(key, req, me, http.getRemoteAddr());
    }
}
