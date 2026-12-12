package io.anchormind.backend.config.security;

import io.anchormind.backend.domain.entities.User;
import io.anchormind.backend.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Servicio centralizado de autorización multi-tenant y control de pertenencia (anti-IDOR).
 * Contrasta el JWT autenticado de Auth0 con el usuario y la clínica registrados en PostgreSQL.
 */
@Service
public class SecurityAuthorizationService {

    private final UserRepository userRepository;

    @Value("${auth0.username.claim:https://anchormind.io/username}")
    private String usernameClaim;

    @Value("${auth0.email.claim:https://anchormind.io/email}")
    private String emailClaim;

    @Value("${auth0.clinic-id.claim:https://anchormind.io/clinic_id}")
    private String clinicIdClaim;

    public SecurityAuthorizationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean hasRole(Authentication authentication, String role) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        String expected = "ROLE_" + role;
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> expected.equals(authority.getAuthority()));
    }

    @Transactional(readOnly = true)
    public Optional<User> resolveAuthenticatedUser(Jwt jwt) {
        if (jwt == null) {
            return Optional.empty();
        }

        List<String> usernameCandidates = List.of(
                extractStringClaim(jwt, usernameClaim),
                extractStringClaim(jwt, "preferred_username"),
                extractStringClaim(jwt, "nickname"),
                jwt.getSubject() != null ? jwt.getSubject() : ""
        );

        for (String candidate : usernameCandidates) {
            if (!candidate.isBlank()) {
                Optional<User> user = userRepository.findActiveByUsername(candidate);
                if (user.isPresent()) {
                    return user;
                }
            }
        }

        List<String> emailCandidates = List.of(
                extractStringClaim(jwt, emailClaim),
                extractStringClaim(jwt, "email")
        );

        for (String email : emailCandidates) {
            if (!email.isBlank()) {
                Optional<User> user = userRepository.findActiveByEmail(email);
                if (user.isPresent()) {
                    return user;
                }
            }
        }

        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public Optional<Long> resolveAuthenticatedClinicId(Jwt jwt) {
        if (jwt == null) {
            return Optional.empty();
        }

        Object rawClinicId = jwt.getClaim(clinicIdClaim);
        if (rawClinicId instanceof Number number) {
            return Optional.of(number.longValue());
        }
        if (rawClinicId instanceof String text && !text.isBlank()) {
            try {
                return Optional.of(Long.parseLong(text.trim()));
            } catch (NumberFormatException ignored) {
                // Continuar con resolución desde base de datos
            }
        }

        return resolveAuthenticatedUser(jwt)
                .map(User::getClinic)
                .filter(Objects::nonNull)
                .map(clinic -> clinic.getId());
    }

    @Transactional(readOnly = true)
    public void verifyCanCreateRecordForUser(String targetUsername, Jwt jwt, Authentication authentication) {
        if (hasRole(authentication, "ADMIN")) {
            return;
        }

        User currentUser = resolveAuthenticatedUser(jwt)
                .orElseThrow(() -> new AccessDeniedException(
                        "No se pudo vincular el token autenticado con un usuario activo."));

        if (!currentUser.getUsername().equalsIgnoreCase(targetUsername)) {
            throw new AccessDeniedException("No tienes permiso para crear registros a nombre de otro usuario.");
        }
    }

    @Transactional(readOnly = true)
    public void verifyCanAccessPatientData(String targetUsername, Jwt jwt, Authentication authentication) {
        if (hasRole(authentication, "ADMIN")) {
            return;
        }

        User currentUser = resolveAuthenticatedUser(jwt)
                .orElseThrow(() -> new AccessDeniedException(
                        "No se pudo vincular el token autenticado con un usuario activo."));

        if (currentUser.getUsername().equalsIgnoreCase(targetUsername)) {
            return;
        }

        if (hasRole(authentication, "PROFESSIONAL") || hasRole(authentication, "CLINIC_ADMIN")) {
            Long currentClinicId = currentUser.getClinic() != null ? currentUser.getClinic().getId() : null;
            if (currentClinicId == null) {
                throw new AccessDeniedException("El usuario autenticado no tiene una clínica asignada.");
            }

            Optional<User> targetUserOpt = userRepository.findActiveByUsername(targetUsername);
            if (targetUserOpt.isPresent()) {
                User targetUser = targetUserOpt.get();
                Long targetClinicId = targetUser.getClinic() != null ? targetUser.getClinic().getId() : null;
                if (!currentClinicId.equals(targetClinicId)) {
                    throw new AccessDeniedException("No tienes permiso para acceder a datos de usuarios de otra clínica.");
                }
            }
            return;
        }

        throw new AccessDeniedException("No tienes permiso para acceder a los datos de otro usuario.");
    }

    @Transactional(readOnly = true)
    public void verifyCanAccessClinic(Long clinicId, Jwt jwt, Authentication authentication) {
        if (hasRole(authentication, "ADMIN")) {
            return;
        }

        Long authenticatedClinicId = resolveAuthenticatedClinicId(jwt)
                .orElseThrow(() -> new AccessDeniedException(
                        "No se pudo determinar la clínica asociada al usuario autenticado."));

        if (!authenticatedClinicId.equals(clinicId)) {
            throw new AccessDeniedException("No tienes permiso para acceder o modificar información de otra clínica.");
        }
    }

    @Transactional(readOnly = true)
    public void verifyCanDeleteUser(Long targetUserId, Jwt jwt, Authentication authentication) {
        if (hasRole(authentication, "ADMIN")) {
            return;
        }

        if (hasRole(authentication, "CLINIC_ADMIN")) {
            Long authenticatedClinicId = resolveAuthenticatedClinicId(jwt)
                    .orElseThrow(() -> new AccessDeniedException(
                            "No se pudo determinar la clínica asociada al administrador autenticado."));

            Optional<User> targetUserOpt = userRepository.findActiveById(targetUserId);
            if (targetUserOpt.isPresent()) {
                User targetUser = targetUserOpt.get();
                Long targetClinicId = targetUser.getClinic() != null ? targetUser.getClinic().getId() : null;
                if (!authenticatedClinicId.equals(targetClinicId)) {
                    throw new AccessDeniedException("No tienes permiso para dar de baja usuarios de otra clínica.");
                }
            }
            return;
        }

        throw new AccessDeniedException("No tienes permiso para dar de baja usuarios.");
    }

    private String extractStringClaim(Jwt jwt, String claimName) {
        if (claimName == null || claimName.isBlank()) {
            return "";
        }
        String value = jwt.getClaimAsString(claimName);
        return value != null ? value.trim() : "";
    }
}
