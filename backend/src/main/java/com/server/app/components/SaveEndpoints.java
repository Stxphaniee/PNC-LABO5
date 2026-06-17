package com.server.app.components;

import com.server.app.config.SecurityRules;
import com.server.app.services.PermissionService;
import com.server.app.entities.Role;
import com.server.app.entities.Permission;
import com.server.app.repositories.RoleRepository;
import com.server.app.repositories.PermissionRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SaveEndpoints implements ApplicationListener<ApplicationReadyEvent> {

    private final RequestMappingHandlerMapping handlerMapping;
    private final PermissionService permissionService;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public SaveEndpoints(RequestMappingHandlerMapping handlerMapping, 
                         PermissionService permissionService,
                         RoleRepository roleRepository,
                         PermissionRepository permissionRepository) {
        this.handlerMapping = handlerMapping;
        this.permissionService = permissionService;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    @Override
    @Transactional
    public void onApplicationEvent(ApplicationReadyEvent event) {

        handlerMapping.getHandlerMethods()
                .forEach((info, method) -> {

                    Set<String> paths = getPaths(info);
                    Set<org.springframework.web.bind.annotation.RequestMethod> methods =
                            info.getMethodsCondition().getMethods();

                    if (methods.isEmpty()) {
                        methods = Set.of(org.springframework.web.bind.annotation.RequestMethod.GET);
                    }

                    for (String path : paths) {
                        for (var httpMethod : methods) {
                            processEndpoint(path, httpMethod.name());
                        }
                    }
                });

        // Asignar dinámicamente todos los permisos al rol ADMIN
        Role adminRole = roleRepository.findByName("ADMIN").orElse(null);
        if (adminRole != null) {
            List<Permission> allPermissions = permissionRepository.findAll();
            adminRole.setPermissions(new HashSet<>(allPermissions));
            roleRepository.save(adminRole);
            System.out.println(">>> Asignados " + allPermissions.size() + " permisos al rol ADMIN de forma dinámica.");
        }
    }

    private Set<String> getPaths(RequestMappingInfo info) {

        if (info.getPathPatternsCondition() != null) {
            return info.getPathPatternsCondition()
                    .getPatterns()
                    .stream()
                    .map(Object::toString)
                    .collect(Collectors.toSet());
        }

        else if (info.getPatternsCondition() != null) {
            return info.getPatternsCondition()
                    .getPatterns();
        }

        return Set.of();
    }

    private void processEndpoint(String path, String method) {

        if (SecurityRules.isIgnored(path)) {
            return;
        }

        if (SecurityRules.isPublic(method, path)) {
            return;
        }

        if (SecurityRules.isAuthOnly(method, path)) {
            return;
        }

        permissionService.createIfNotExists(path, method);
    }
}
