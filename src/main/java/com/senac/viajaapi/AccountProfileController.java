package com.senac.viajaapi;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/account/profile")
public class AccountProfileController {

    private final UserRepository users;
    private final InterestRepository interests;
    private final UserInterestRepository userInterests;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AccountProfileController(UserRepository users, InterestRepository interests,
            UserInterestRepository userInterests, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.interests = interests;
        this.userInterests = userInterests;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @GetMapping
    public AccountProfile profile() {
        return response(currentUser());
    }

    @PutMapping
    @Transactional
    public ProfileSession update(@RequestBody ProfileWrite request) {
        User user = currentUser();
        String name = request.name() == null ? "" : request.name().trim();
        String email = request.email() == null ? "" : request.email().trim().toLowerCase();
        if (name.isBlank() || email.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name and email are required");
        boolean emailChanged = !email.equalsIgnoreCase(user.getEmail());
        if (emailChanged && (user.getPasswordHash() == null || request.currentPassword() == null || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is required to change email");
        }
        users.findByEmail(email).filter(existing -> !existing.getId().equals(user.getId())).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
        });
        int preference = request.preferenceLevel() == null
                ? ("work".equals(request.defaultMode()) ? 100 : 0)
                : Math.max(0, Math.min(100, request.preferenceLevel()));
        user.setName(name);
        user.setEmail(email);
        user.setPreferenceLevel(preference);
        user.setDefaultMode(preference >= 63 ? "work" : "tourism");
        user.setUpdatedAt(LocalDateTime.now());
        users.save(user);

        Set<Long> selected = request.interestIds() == null ? Set.of() : request.interestIds();
        if (interests.findAllById(selected).size() != selected.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown interest");
        }
        userInterests.deleteAll(userInterests.findAllById_UserId(user.getId()));
        userInterests.flush();
        userInterests.saveAll(selected.stream().map(id -> new UserInterest(user.getId(), id, LocalDateTime.now())).toList());

        UserDetails details = org.springframework.security.core.userdetails.User.withUsername(email)
                .password("")
                .authorities("ROLE_USER")
                .build();
        return new ProfileSession(jwtService.generateToken(details), response(user));
    }

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private AccountProfile response(User user) {
        List<Long> selected = userInterests.findAllById_UserId(user.getId()).stream().map(UserInterest::getInterestId).toList();
        List<InterestOption> options = interests.findAll().stream().map(item -> new InterestOption(item.getId(), item.getName())).toList();
        int preference = user.getPreferenceLevel() == null ? ("work".equals(user.getDefaultMode()) ? 100 : 0) : user.getPreferenceLevel();
        return new AccountProfile(user.getId(), user.getName(), user.getEmail(), user.getDefaultMode(), selected, options, preference);
    }

    public record InterestOption(Long id, String name) {}
    public record AccountProfile(Long id, String name, String email, String defaultMode,
            List<Long> interestIds, List<InterestOption> interests, Integer preferenceLevel) {}
    public record ProfileWrite(String name, String email, String defaultMode,
            Set<Long> interestIds, String currentPassword, Integer preferenceLevel) {}
    public record ProfileSession(String token, AccountProfile user) {}
}
