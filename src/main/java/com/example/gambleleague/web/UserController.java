package com.example.gambleleague.web;

import com.example.gambleleague.domain.User;
import com.example.gambleleague.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public List<User> getUsers() {
        return userRepository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(@PathVariable("id") Long id) {
        return userRepository.findById(id)
                .map(user -> ResponseEntity.ok(new UserResponse(user)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/leagues")
    @Transactional(readOnly = true)
    public ResponseEntity<List<LeagueSummary>> getUserLeagues(@PathVariable("id") Long id) {
        return userRepository.findById(id)
                .map(user -> ResponseEntity.ok(
                        user.getLeagues().stream()
                                .map(league -> new LeagueSummary(
                                        league.getId(),
                                        league.getName(),
                                        league.getDescription(),
                                        league.getCurrency(),
                                        league.getStartingBankroll().doubleValue(),
                                        league.getShareCode(),
                                        league.getUsers().size()
                                ))
                                .toList()
                ))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody CreateUserRequest request) {
        // Check if username already exists
        if (userRepository.findByUsername(request.username()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        // Hash the password before storing
        String hashedPassword = passwordEncoder.encode(request.password());
        User user = new User(request.username(), hashedPassword);
        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@RequestBody LoginRequest request) {
        Optional<User> userOpt = userRepository.findByUsername(request.username());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userOpt.get();
        // Verify password using BCrypt
        if (user.getPassword() == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(new UserResponse(user));
    }

    public record CreateUserRequest(
            String username,
            String password
    ) {}

    public record LoginRequest(
            String username,
            String password
    ) {}

    public record UserResponse(
            Long id,
            String username
    ) {
        public UserResponse(User user) {
            this(user.getId(), user.getUsername());
        }
    }

    public record LeagueSummary(
            Long id,
            String name,
            String description,
            String currency,
            double startingBankroll,
            String shareCode,
            int memberCount
    ) {}
}
