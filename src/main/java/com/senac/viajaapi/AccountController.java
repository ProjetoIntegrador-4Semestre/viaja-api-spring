package com.senac.viajaapi;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
@RestController
@RequestMapping("/account/profile")
public class AccountController {
    private final UserRepository users;
    private final UserInterestRepository links;
    private final InterestRepository interests;
    private final TripAccess access;
    private final JwtService jwt;
    private final PasswordEncoder passwords;
    private final AccountDeletionService deletion;
    public AccountController(UserRepository users, UserInterestRepository links, InterestRepository interests, TripAccess access, JwtService jwt, PasswordEncoder passwords,AccountDeletionService deletion) {
        this.users=users;
        this.links=links;
        this.interests=interests;
        this.access=access;
        this.jwt=jwt;
        this.passwords=passwords;
        this.deletion=deletion;
    }
    @GetMapping public ProfileView get() {
        return view(users.findById(access.currentUserId()).orElseThrow());
    }
    @PutMapping @Transactional public ProfileSession save(@Valid @RequestBody ProfileWrite request) {
        Long id=access.currentUserId();
        User user=users.lockById(id).orElseThrow();
        String email=request.email().trim().toLowerCase(Locale.ROOT);
        if (!Set.of("work","tourism").contains(request.defaultMode()) || request.interestIds()==null || request.interestIds().size()>50) throw new IllegalArgumentException("Invalid preferences");
        if (!user.getEmail().equals(email)) {
            if (request.currentPassword()==null || user.getPasswordHash()==null || !passwords.matches(request.currentPassword(),user.getPasswordHash())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Current password required to change email");
            if(users.findByEmail(email).filter(other->!other.getId().equals(id)).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Email already registered");
        }
        for(Long interest:request.interestIds()) if(interest==null || !interests.existsById(interest)) throw new IllegalArgumentException("Invalid interest");
        user.setName(request.name().trim());
        user.setEmail(email);
        int preference=request.preferenceLevel()==null?("work".equals(request.defaultMode())?100:0):Math.max(0,Math.min(100,request.preferenceLevel()));
        user.setPreferenceLevel(preference);
        user.setDefaultMode(preference>=63?"work":"tourism");
        user.setUpdatedAt(LocalDateTime.now());
        users.saveAndFlush(user);
        var previous=links.findById_UserId(id,org.springframework.data.domain.Pageable.unpaged()).getContent();
        links.deleteAll(previous);
        links.flush();
        for(Long interest:request.interestIds()) links.save(new UserInterest(id,interest,LocalDateTime.now()));
        String token=jwt.generateToken(org.springframework.security.core.userdetails.User.withUsername(email).password("").authorities("ROLE_USER").build());
        return new ProfileSession(token,view(user));
    }
    @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@RequestBody(required=false) DeleteAccount request){
        deletion.delete(access.currentUserId(),request==null?null:request.currentPassword());
    }
    private ProfileView view(User user) {
        var selected=links.findById_UserId(user.getId(),org.springframework.data.domain.Pageable.unpaged()).stream().map(UserInterest::getInterestId).toList();
        int preference=user.getPreferenceLevel()==null?("work".equals(user.getDefaultMode())?100:0):user.getPreferenceLevel();
        return new ProfileView(user.getId(),user.getName(),user.getEmail(),user.getDefaultMode(),selected,interests.findAll().stream().map(i->new InterestOption(i.getId(),i.getName())).toList(),preference);
    }
    public record InterestOption(Long id,String name) {
    }
    public record ProfileView(Long id,String name,String email,String defaultMode,List<Long> interestIds,List<InterestOption> interests,Integer preferenceLevel) {
    }
    public record ProfileSession(String token,ProfileView user) {
    }
    public record ProfileWrite(@NotBlank @Size(max=120) String name,@NotBlank @Email @Size(max=254) String email,@NotNull String defaultMode,@NotNull Set<Long> interestIds,String currentPassword,Integer preferenceLevel) {
        public ProfileWrite(String name,String email,String defaultMode,Set<Long> interestIds,String currentPassword){this(name,email,defaultMode,interestIds,currentPassword,null);}
    }
    public record DeleteAccount(String currentPassword){
    }
}
