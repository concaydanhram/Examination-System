package com.testnexus.module1_auth.service;

import com.testnexus.module1_auth.dto.UserDto;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module1_auth.entity.User.AccountStatus;
import com.testnexus.module1_auth.entity.User.Role;
import com.testnexus.module3_taking.repository.ExamAttemptRepository;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import com.testnexus.module1_auth.repository.RefreshTokenRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import com.testnexus.module1_auth.repository.UserSessionRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    public static final String DEFAULT_PASSWORD = "TestNexus@123";

    private final UserRepository userRepo;
    private final PasswordEncoder encoder;
    private final UserSessionRepository sessionRepo;
    private final RefreshTokenRepository refreshRepo;
    private final ExamResultRepository resultRepo;
    private final ExamAttemptRepository attemptRepo;
    private final AuditLogService audit;
    private final EmailService email;

    public UserService(UserRepository userRepo, PasswordEncoder encoder, UserSessionRepository sessionRepo,
                       RefreshTokenRepository refreshRepo, ExamResultRepository resultRepo,
                       ExamAttemptRepository attemptRepo, AuditLogService audit, EmailService email) {
        this.userRepo = userRepo; this.encoder = encoder; this.sessionRepo = sessionRepo;
        this.refreshRepo = refreshRepo; this.resultRepo = resultRepo; this.attemptRepo = attemptRepo;
        this.audit = audit; this.email = email;
    }

    // ── Mapping ──────────────────────────────────────────────────────────────
    public static UserDto.ProfileResponse toProfile(User u) {
        return new UserDto.ProfileResponse(u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                u.getBranch(), u.getYear(), u.getRoll(), u.getDept(), u.getSubject(), u.getInstitute(),
                u.getPhone(), u.getStatus().name(), u.isCanEditProfile(), u.isMustChangePassword());
    }

    // ── Queries ──────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public UserDto.ProfileResponse profile(Long id) { return toProfile(find(id)); }

    @Transactional(readOnly = true)
    public List<UserDto.ProfileResponse> listByRole(Role role, String search) {
        List<User> users = (search == null || search.isBlank())
                ? userRepo.findByRole(role)
                : userRepo.findByRoleAndNameContainingIgnoreCase(role, search.trim());
        return users.stream().map(UserService::toProfile).toList();
    }

    // ── Own profile ──────────────────────────────────────────────────────────
    @Transactional
    public UserDto.ProfileResponse updateOwnProfile(User actor, UserDto.UpdateProfileRequest r, String ip) {
        User u = find(actor.getId());
        if (!u.isCanEditProfile()) {
            throw new org.springframework.security.access.AccessDeniedException("Profile editing is disabled for your account.");
        }
        if (notBlank(r.getName())) u.setName(r.getName().trim());
        if (r.getPhone() != null) u.setPhone(r.getPhone());
        if (u.getRole() == Role.ROLE_STUDENT) {
            if (r.getBranch() != null) u.setBranch(r.getBranch());
            if (r.getYear() != null) u.setYear(r.getYear());
        } else if (u.getRole() == Role.ROLE_FACULTY) {
            if (r.getDept() != null) u.setDept(r.getDept());
            if (r.getSubject() != null) u.setSubject(r.getSubject());
        } else if (r.getInstitute() != null) {
            u.setInstitute(r.getInstitute());
        }
        audit.log(u, "UPDATE_PROFILE", "User", u.getId(), null, null, ip);
        return toProfile(userRepo.save(u));
    }

    @Transactional
    public void changePassword(User actor, UserDto.ChangePasswordRequest r, String ip) {
        User u = find(actor.getId());
        if (!encoder.matches(r.getCurrentPassword(), u.getPassword())) {
            throw new BadCredentialsException("Current password is incorrect.");
        }
        if (encoder.matches(r.getNewPassword(), u.getPassword())) {
            throw new IllegalArgumentException("New password must be different from the current one.");
        }
        u.setPassword(encoder.encode(r.getNewPassword()));
        u.setMustChangePassword(false);
        userRepo.save(u);
        audit.log(u, "CHANGE_PASSWORD", "User", u.getId(), null, null, ip);
    }

    // ── Head Admin operations ────────────────────────────────────────────────
    @Transactional
    public UserDto.ProfileResponse create(User actor, UserDto.CreateUserRequest r, String ip) {
        User saved = createInternal(r);
        audit.log(actor, "CREATE_USER", "User", saved.getId(), null, saved.getEmail() + " (" + saved.getRole() + ")", ip);
        return toProfile(saved);
    }

    /** Creates each row independently; bad rows are skipped and reported, never abort the batch. */
    public UserDto.BulkCreateResult bulkCreate(User actor, UserDto.BulkCreateRequest req, String ip) {
        List<String> errors = new ArrayList<>();
        int added = 0, skipped = 0;
        List<UserDto.CreateUserRequest> rows = req.getUsers() == null ? List.of() : req.getUsers();
        for (int i = 0; i < rows.size(); i++) {
            UserDto.CreateUserRequest row = rows.get(i);
            try {
                createInternal(row);
                added++;
            } catch (RuntimeException e) {
                skipped++;
                errors.add("Row " + (i + 1) + (row.getEmail() != null ? " (" + row.getEmail() + ")" : "") + ": " + e.getMessage());
            }
        }
        audit.log(actor, "BULK_CREATE_USERS", "User", null, null, added + " added, " + skipped + " skipped", ip);
        return new UserDto.BulkCreateResult(added, skipped, errors);
    }

    @Transactional
    public UserDto.ProfileResponse adminUpdate(User actor, Long id, UserDto.AdminUpdateUserRequest r, String ip) {
        User u = find(id);
        if (u.getRole() == Role.ROLE_SUPERADMIN) throw new IllegalStateException("The Head Admin account cannot be edited here.");
        String old = u.getName() + " <" + u.getEmail() + ">";
        if (notBlank(r.getName())) u.setName(r.getName().trim());
        if (notBlank(r.getEmail())) {
            String newEmail = normalizeEmail(r.getEmail());
            if (!newEmail.equals(u.getEmail()) && userRepo.existsByEmail(newEmail)) {
                throw new IllegalArgumentException("Email is already in use: " + newEmail);
            }
            u.setEmail(newEmail);
        }
        if (u.getRole() == Role.ROLE_STUDENT) {
            if (r.getRoll() != null) u.setRoll(r.getRoll());
            if (r.getBranch() != null) u.setBranch(r.getBranch());
        } else {
            if (r.getDept() != null) u.setDept(r.getDept());
            if (r.getSubject() != null) u.setSubject(r.getSubject());
        }
        User saved = userRepo.save(u);
        audit.log(actor, "UPDATE_USER", "User", id, old, saved.getName() + " <" + saved.getEmail() + ">", ip);
        return toProfile(saved);
    }

    @Transactional
    public UserDto.ProfileResponse setStatus(User actor, Long id, String status, String ip) {
        User u = find(id);
        if (u.getId().equals(actor.getId())) throw new IllegalStateException("You cannot change your own account status.");
        AccountStatus s;
        try { s = AccountStatus.valueOf(status == null ? "" : status.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Status must be ACTIVE or INACTIVE."); }
        AccountStatus old = u.getStatus();
        u.setStatus(s);
        if (s == AccountStatus.INACTIVE) endSessions(u.getId()); // kick the user out immediately
        userRepo.save(u);
        audit.log(actor, s == AccountStatus.ACTIVE ? "ACTIVATE_USER" : "DEACTIVATE_USER", "User", id, old.name(), s.name(), ip);
        return toProfile(u);
    }

    @Transactional
    public UserDto.ProfileResponse setEditPermission(User actor, Long id, boolean allowed, String ip) {
        User u = find(id);
        boolean old = u.isCanEditProfile();
        u.setCanEditProfile(allowed);
        userRepo.save(u);
        audit.log(actor, "EDIT_PERMISSION", "User", id, String.valueOf(old), String.valueOf(allowed), ip);
        return toProfile(u);
    }

    @Transactional
    public void delete(User actor, Long id, String ip) {
        User u = find(id);
        if (u.getId().equals(actor.getId())) throw new IllegalStateException("You cannot delete your own account.");
        if (u.getRole() == Role.ROLE_SUPERADMIN) throw new IllegalStateException("The Head Admin account cannot be deleted.");
        if (!resultRepo.findByStudentId(id).isEmpty() || !attemptRepo.findByStudentId(id).isEmpty()) {
            throw new IllegalStateException("This user has exam attempts or results and cannot be deleted. Deactivate the account instead.");
        }
        endSessions(id);
        userRepo.delete(u);
        audit.log(actor, "DELETE_USER", "User", id, u.getEmail() + " (" + u.getRole() + ")", null, ip);
    }

    // ── Internals ────────────────────────────────────────────────────────────
    private User createInternal(UserDto.CreateUserRequest r) {
        if (!notBlank(r.getName())) throw new IllegalArgumentException("Name is required.");
        if (!notBlank(r.getEmail())) throw new IllegalArgumentException("Email is required.");
        String mail = normalizeEmail(r.getEmail());
        if (!mail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new IllegalArgumentException("Invalid email address.");
        if (userRepo.existsByEmail(mail)) throw new IllegalArgumentException("Email already exists.");

        Role role = switch (r.getRole() == null ? "" : r.getRole().trim().toLowerCase(Locale.ROOT)) {
            case "faculty", "role_faculty" -> Role.ROLE_FACULTY;
            case "student", "role_student" -> Role.ROLE_STUDENT;
            default -> throw new IllegalArgumentException("Role must be 'faculty' or 'student'.");
        };
        String plain = notBlank(r.getPassword()) ? r.getPassword() : DEFAULT_PASSWORD;
        if (plain.length() < 6) throw new IllegalArgumentException("Password must be at least 6 characters.");

        User u = User.builder().name(r.getName().trim()).email(mail).password(encoder.encode(plain)).role(role)
                .roll(r.getRoll()).branch(r.getBranch()).dept(r.getDept()).subject(r.getSubject())
                .mustChangePassword(true).canEditProfile(false).build();
        User saved = userRepo.save(u);
        email.sendAccountCreated(mail, saved.getName(), plain);
        return saved;
    }

    private void endSessions(Long userId) {
        sessionRepo.deleteByUserId(userId);
        refreshRepo.deleteByUserId(userId);
    }

    private User find(Long id) {
        return userRepo.findById(id).orElseThrow(() -> new EntityNotFoundException("User not found: " + id));
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static String normalizeEmail(String s) { return s.trim().toLowerCase(Locale.ROOT); }
}
