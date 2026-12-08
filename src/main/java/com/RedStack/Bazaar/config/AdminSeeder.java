package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.model.AppUser;
import com.RedStack.Bazaar.model.Role;
import com.RedStack.Bazaar.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminSeeder {

    @Bean
    ApplicationRunner seedAdmin(
            UserRepository users,
            PasswordEncoder encoder,
            @Value("${ADMIN_EMAIL:}") String adminEmail,
            @Value("${ADMIN_PASSWORD:}") String adminPassword) {
        return args -> {
            if (adminEmail.isBlank() && adminPassword.isEmpty()) {
                return;
            }
            if (adminEmail.isBlank() || adminPassword.isBlank()) {
                throw new IllegalStateException("Set both ADMIN_EMAIL and ADMIN_PASSWORD to seed an admin.");
            }

            String email = adminEmail.strip();
            if (users.findByEmailIgnoreCase(email).isEmpty()) {
                users.save(new AppUser(email, encoder.encode(adminPassword), Role.ADMIN, true));
            }
        };
    }
}
