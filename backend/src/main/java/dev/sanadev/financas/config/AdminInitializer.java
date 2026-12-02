package dev.sanadev.financas.config;

import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.user.Role;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);
    private final AdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminInitializer(AdminProperties properties, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = AuthService.normalize(properties.email());
        User admin = userRepository.findByEmail(email)
            .orElseGet(() -> new User(properties.name(), email, passwordEncoder.encode(properties.password()), Role.ADMIN));
        admin.setName(properties.name());
        admin.setRole(Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(properties.password()));
        userRepository.save(admin);
        log.info("Administrador configurado: {}", email);
    }
}
