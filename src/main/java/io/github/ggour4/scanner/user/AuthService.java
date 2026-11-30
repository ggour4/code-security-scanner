package io.github.ggour4.scanner.user;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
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
}