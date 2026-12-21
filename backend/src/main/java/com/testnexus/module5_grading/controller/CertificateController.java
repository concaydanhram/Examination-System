package com.testnexus.module5_grading.controller;

import com.testnexus.module5_grading.service.CertificateService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * REST endpoints for certificate issuance, listing, and public verification.
 */
@RestController
@RequestMapping("/api/certificates")
public class CertificateController {

    private final CertificateService certificateService;

    public CertificateController(CertificateService certificateService) {
        this.certificateService = certificateService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<List<CertificateService.CertificateResponseDto>> getAllCertificates() {
        return ResponseEntity.ok(certificateService.getAllCertificates());
    }

    @GetMapping("/my")
    public ResponseEntity<List<CertificateService.CertificateResponseDto>> getMyCertificates(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(certificateService.getMyCertificates(auth.getName()));
    }

    @GetMapping("/{certId}")
    public ResponseEntity<?> verifyCertificate(@PathVariable String certId) {
        try {
            return ResponseEntity.ok(certificateService.verifyByCertId(certId));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<?> issueCertificate(@RequestBody Map<String, Long> body, Authentication auth) {
        Long examResultId = body != null ? body.get("examResultId") : null;
        if (examResultId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "examResultId is required."));
        }
        try {
            String issuer = auth != null ? auth.getName() : null;
            return ResponseEntity.ok(certificateService.issueCertificate(examResultId, issuer));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(Map.of("message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }
}
