package io.github.ggour4.scanner.user;

import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.ggour4.scanner.security.TokenService;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        // Used when the username does not exist, so the response takes the same time either way
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameTakenException(request.username());
        }

        String passwordHash = passwordEncoder.encode(request.password());

        AppUser user;
        try {
            user = userRepository.saveAndFlush(new AppUser(request.username(), passwordHash));
        } catch (DataIntegrityViolationException e) {
            // Another request registered the same username at the same moment
            throw new UsernameTakenException(request.username());
        }

        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<AppUser> result = userRepository.findByUsername(request.username());

        if (result.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }

        AppUser user = result.get();
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        String token = tokenService.createToken(user.getId(), user.getUsername());
        return new LoginResponse(token, "Bearer", tokenService.getTtlSeconds());
    }
}