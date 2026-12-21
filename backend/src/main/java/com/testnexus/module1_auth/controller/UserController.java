package com.testnexus.module1_auth.controller;

import com.testnexus.module1_auth.dto.UserDto;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.entity.User.Role;
import com.testnexus.module1_auth.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;

    public UserController(UserService users) { this.users = users; }

    // ── Any authenticated user ───────────────────────────────────────────────
    @GetMapping("/profile")
    public UserDto.ProfileResponse profile(@AuthenticationPrincipal User me) { return users.profile(me.getId()); }

    @PutMapping("/profile")
    public UserDto.ProfileResponse updateProfile(@AuthenticationPrincipal User me,
                                                 @RequestBody UserDto.UpdateProfileRequest req, HttpServletRequest http) {
        return users.updateOwnProfile(me, req, http.getRemoteAddr());
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@AuthenticationPrincipal User me,
                                              @Valid @RequestBody UserDto.ChangePasswordRequest req, HttpServletRequest http) {
        users.changePassword(me, req, http.getRemoteAddr());
        return Map.of("message", "Password changed.");
    }

    // ── Lists (Faculty / Head Admin for students; Head Admin for faculty) ────
    @GetMapping("/students")
    public List<UserDto.ProfileResponse> students(@RequestParam(required = false) String search) {
        return users.listByRole(Role.ROLE_STUDENT, search);
    }

    @GetMapping("/faculty")
    public ResponseEntity<?> faculty(@AuthenticationPrincipal User me, @RequestParam(required = false) String search) {
        if (me.getRole() != Role.ROLE_SUPERADMIN) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Only the Head Admin can list faculty."));
        }
        return ResponseEntity.ok(users.listByRole(Role.ROLE_FACULTY, search));
    }

    // ── Head Admin only ──────────────────────────────────────────────────────
    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto.ProfileResponse create(@AuthenticationPrincipal User me,
                                          @Valid @RequestBody UserDto.CreateUserRequest req, HttpServletRequest http) {
        return users.create(me, req, http.getRemoteAddr());
    }

    @PostMapping("/bulk-upload")
    public UserDto.BulkCreateResult bulkUpload(@AuthenticationPrincipal User me,
                                               @RequestBody UserDto.BulkCreateRequest req, HttpServletRequest http) {
        return users.bulkCreate(me, req, http.getRemoteAddr());
    }

    @PatchMapping("/{id}/edit-permission")
    public UserDto.ProfileResponse editPermission(@AuthenticationPrincipal User me, @PathVariable Long id,
                                                  @RequestBody UserDto.EditPermissionRequest req, HttpServletRequest http) {
        return users.setEditPermission(me, id, req.isCanEditProfile(), http.getRemoteAddr());
    }

    @PatchMapping("/{id}/status")
    public UserDto.ProfileResponse status(@AuthenticationPrincipal User me, @PathVariable Long id,
                                          @RequestBody UserDto.StatusRequest req, HttpServletRequest http) {
        return users.setStatus(me, id, req.getStatus(), http.getRemoteAddr());
    }

    @PutMapping("/{id}")
    public UserDto.ProfileResponse update(@AuthenticationPrincipal User me, @PathVariable Long id,
                                          @RequestBody UserDto.AdminUpdateUserRequest req, HttpServletRequest http) {
        return users.adminUpdate(me, id, req, http.getRemoteAddr());
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@AuthenticationPrincipal User me, @PathVariable Long id, HttpServletRequest http) {
        users.delete(me, id, http.getRemoteAddr());
        return Map.of("message", "User deleted.");
    }
}
