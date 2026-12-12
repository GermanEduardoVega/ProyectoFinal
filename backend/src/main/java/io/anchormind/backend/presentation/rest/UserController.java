package io.anchormind.backend.presentation.rest;

import io.anchormind.backend.business.facade.UserFacade;
import io.anchormind.backend.config.security.SecurityAuthorizationService;
import io.anchormind.backend.domain.dto.UserCreateDTO;
import io.anchormind.backend.domain.dto.UserDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserFacade userFacade;
    private final SecurityAuthorizationService authorizationService;

    public UserController(UserFacade userFacade, SecurityAuthorizationService authorizationService) {
        this.userFacade = userFacade;
        this.authorizationService = authorizationService;
    }

    @PostMapping("/create")
    public ResponseEntity<UserDTO> create(@Valid @RequestBody UserCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userFacade.create(dto));
    }

    @GetMapping("/username/{username}")
    @PreAuthorize("hasAnyRole('PATIENT', 'PROFESSIONAL', 'CLINIC_ADMIN', 'ADMIN')")
    public ResponseEntity<UserDTO> getByUsername(
            @PathVariable String username,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        authorizationService.verifyCanAccessPatientData(username, jwt, authentication);
        return ResponseEntity.ok(userFacade.findByUsername(username));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'ADMIN')")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) throws Exception {
        authorizationService.verifyCanDeleteUser(id, jwt, authentication);
        userFacade.delete(id);
        return ResponseEntity.noContent().build();
    }
}