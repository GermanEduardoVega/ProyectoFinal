package io.anchormind.backend.business.services.impl;

import io.anchormind.backend.business.services.UserService;
import io.anchormind.backend.business.services.base.BaseServiceImpl;
import io.anchormind.backend.domain.dto.UserCreateDTO;
import io.anchormind.backend.domain.dto.UserDTO;
import io.anchormind.backend.business.mapper.UserMapper;
import io.anchormind.backend.domain.entities.Clinic;
import io.anchormind.backend.domain.entities.User;
import io.anchormind.backend.domain.enums.Role;
import io.anchormind.backend.repositories.ClinicRepository;
import io.anchormind.backend.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class UserServiceImpl extends BaseServiceImpl<User, Long> implements UserService {

    private final UserRepository userRepository;
    private final ClinicRepository clinicRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository,
                           ClinicRepository clinicRepository,
                           UserMapper userMapper,
                           PasswordEncoder passwordEncoder) {
        super(userRepository);
        this.userRepository = userRepository;
        this.clinicRepository = clinicRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Optional<User> getUserByUsername(String username) {
        return userRepository.findActiveByUsername(username);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDTO findByUsername(String username) {
        return userRepository.findActiveByUsername(username)
                .map(userMapper::toDTO)
                .orElseThrow(() -> new EntityNotFoundException("El usuario '" + username + "' no existe o está inactivo."));
    }

    @Override
    @Transactional
    public UserDTO create(UserCreateDTO dto) {
        validateRoleAssignmentPermission(dto.role());

        String normalizedUsername = dto.username().trim();
        String normalizedEmail = dto.email().trim().toLowerCase();

        // 1. Validaciones de unicidad
        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("El nombre de usuario '" + normalizedUsername + "' ya existe.");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("El email '" + normalizedEmail + "' ya está registrado.");
        }

        // 2. Validación de clínica activa
        Clinic clinic = clinicRepository.findByIdAndActiveTrue(dto.clinicId())
                .orElseThrow(() -> new IllegalArgumentException("La clínica con ID " + dto.clinicId() + " no existe o está inactiva."));

        // 3. Mapeo a entidad y cifrado BCrypt de contraseña
        User user = userMapper.toEntity(dto);
        user.setPassword(passwordEncoder.encode(dto.password()));
        user.setClinic(clinic);

        // 4. Persistencia
        User savedUser = userRepository.save(user);
        return userMapper.toDTO(savedUser);
    }

    @Override
    @Transactional
    public boolean delete(Long id) {
        User user = userRepository.findActiveById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado o ya inactivo con ID: " + id));
        user.setActive(false); // Auditoría: Borrado Lógico
        userRepository.save(user);
        return true;
    }

    private void validateRoleAssignmentPermission(Role requestedRole) {
        if (requestedRole == Role.PATIENT) {
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean isClinicAdmin = auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CLINIC_ADMIN".equals(a.getAuthority()));

        if (isAdmin) {
            return;
        }
        if (isClinicAdmin && requestedRole == Role.PROFESSIONAL) {
            return;
        }
        throw new AccessDeniedException("No tienes permisos para crear usuarios con el rol: " + requestedRole);
    }
}
