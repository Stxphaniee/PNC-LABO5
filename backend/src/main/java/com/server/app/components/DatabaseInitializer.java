package com.server.app.components;

import com.server.app.entities.Role;
import com.server.app.entities.User;
import com.server.app.repositories.RoleRepository;
import com.server.app.repositories.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashSet;

@Component
public class DatabaseInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DatabaseInitializer(RoleRepository roleRepository, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) throws Exception {
        // Inicializar roles
        Role adminRole = roleRepository.findByName("ADMIN").orElse(null);
        if (adminRole == null) {
            adminRole = Role.builder()
                    .name("ADMIN")
                    .active(true)
                    .permissions(new HashSet<>())
                    .build();
            adminRole = roleRepository.save(adminRole);
        } else if (adminRole.getActive() == null || !adminRole.getActive()) {
            adminRole.setActive(true);
            adminRole = roleRepository.save(adminRole);
        }

        Role userRole = roleRepository.findByName("USER").orElse(null);
        if (userRole == null) {
            userRole = Role.builder()
                    .name("USER")
                    .active(true)
                    .permissions(new HashSet<>())
                    .build();
            roleRepository.save(userRole);
        } else if (userRole.getActive() == null || !userRole.getActive()) {
            userRole.setActive(true);
            roleRepository.save(userRole);
        }

        // Crear usuario admin inicial si no hay usuarios
        if (userRepository.count() == 0) {
            User admin = User.builder()
                    .username("admin")
                    .name("Administrador")
                    .surname("Sistema")
                    .email("admin@sistema.com")
                    .password(passwordEncoder.encode("mi-carnet"))
                    .blocked(false)
                    .role(adminRole)
                    .build();
            userRepository.save(admin);
            System.out.println(">>> Usuario administrador inicial creado con éxito (admin/mi-carnet).");
        }
    }
}
