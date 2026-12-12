package io.anchormind.backend.business.mapper;

import io.anchormind.backend.domain.dto.UserCreateDTO;
import io.anchormind.backend.domain.dto.UserDTO;
import io.anchormind.backend.domain.entities.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserMapper {


    public UserDTO toDTO(User user) {
        if (user == null) return null;

        Long clinicId = (user.getClinic() != null) ? user.getClinic().getId() : null;
        String clinicName = (user.getClinic() != null) ? user.getClinic().getName() : "Sin Clínica";

        return new UserDTO(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().name(),
                clinicId,
                clinicName,
                user.isActive(),
                user.getCreatedAt()
        );
    }

    public User toEntity(UserCreateDTO dto) {
        if (dto == null) return null;

        User user = new User();
        user.setUsername(dto.username().trim());
        user.setFullName(dto.fullName().trim());
        user.setEmail(dto.email().trim().toLowerCase());
        user.setRole(dto.role());
        user.setActive(true);

        // El cifrado de contraseña (BCrypt) y el vínculo con la clínica se aplican en UserServiceImpl
        return user;
    }
}