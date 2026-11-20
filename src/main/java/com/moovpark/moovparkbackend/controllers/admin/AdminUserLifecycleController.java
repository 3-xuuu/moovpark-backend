package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/** TC-M-18: safe user deletion by anonymizing identity and blocking login. */
@RestController
@RequestMapping("/api/admin/system/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "User lifecycle")
public class AdminUserLifecycleController {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "Anonymize a user and revoke login without deleting audit/financial FKs")
    @PostMapping("/{id}/anonymize")
    public Map<String, Object> anonymize(@PathVariable Integer id,
                                         @RequestBody(required = false) Map<String, String> body) {
        User user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        user.setFullName("Deleted user #" + id);
        user.setUsername("deleted-" + id + "-" + UUID.randomUUID().toString().substring(0, 8));
        user.setEmail(null);
        user.setPhoneNumber(null);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setIsActive(false);
        user.setEmailConfirmed(false);
        users.save(user);
        return Map.of("success", true, "userId", id, "reason", body == null ? "" : body.getOrDefault("reason", ""));
    }
}
