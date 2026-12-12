package io.anchormind.backend.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record ClinicDTO(
        Long id,

        @NotBlank(message = "El nombre de la clínica es obligatorio")
        @Size(max = 255, message = "El nombre de la clínica no puede superar los 255 caracteres")
        String name,

        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 255, message = "La dirección no puede superar los 255 caracteres")
        String address,

        @NotBlank(message = "El teléfono es obligatorio")
        @Size(max = 50, message = "El teléfono no puede superar los 50 caracteres")
        String phone,

        Boolean active,
        LocalDateTime createdAt
) {}
