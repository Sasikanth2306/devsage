package com.devsage.user;

import com.devsage.common.ApiException;
import com.devsage.security.JwtService;
import com.devsage.user.UserDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    /** Self-registration always creates an ENGINEER. Only admins can grant ADMIN. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (users.existsByUsername(req.username())) throw ApiException.conflict("Username is already taken");
        if (users.existsByEmail(req.email())) throw ApiException.conflict("Email is already registered");
        String team = req.team() == null || req.team().isBlank() ? null : req.team().trim().toLowerCase();
        User user = users.save(new User(req.username(), req.email(), encoder.encode(req.password()),
                req.displayName(), Role.ENGINEER, team));
        return token(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByUsername(req.username())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return token(user);
    }

    private AuthResponse token(User user) {
        return new AuthResponse(jwt.issue(user.getId(), user.getUsername(), user.getRole().name()), UserView.of(user));
    }
}
