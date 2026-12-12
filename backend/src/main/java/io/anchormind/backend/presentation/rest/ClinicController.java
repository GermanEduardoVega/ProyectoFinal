package io.anchormind.backend.presentation.rest;

import io.anchormind.backend.business.facade.ClinicFacade;
import io.anchormind.backend.config.security.SecurityAuthorizationService;
import io.anchormind.backend.domain.dto.ClinicDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/clinics")
public class ClinicController {

    private final ClinicFacade clinicFacade;
    private final SecurityAuthorizationService authorizationService;

    public ClinicController(ClinicFacade clinicFacade, SecurityAuthorizationService authorizationService) {
        this.clinicFacade = clinicFacade;
        this.authorizationService = authorizationService;
    }

    @GetMapping("")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'PROFESSIONAL', 'ADMIN')")
    public ResponseEntity<List<ClinicDTO>> getAll(
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) throws Exception {
        if (authorizationService.hasRole(authentication, "ADMIN")) {
            return ResponseEntity.ok(clinicFacade.findAll());
        }
        Long clinicId = authorizationService.resolveAuthenticatedClinicId(jwt)
                .orElseThrow(() -> new AccessDeniedException("No se pudo determinar la clínica del usuario autenticado."));
        return ResponseEntity.ok(List.of(clinicFacade.findById(clinicId)));
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClinicDTO> create(@Valid @RequestBody ClinicDTO dto) throws Exception {
        return ResponseEntity.status(HttpStatus.CREATED).body(clinicFacade.save(dto));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'PROFESSIONAL', 'ADMIN')")
    public ResponseEntity<ClinicDTO> getOne(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) throws Exception {
        authorizationService.verifyCanAccessClinic(id, jwt, authentication);
        return ResponseEntity.ok(clinicFacade.findById(id));
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'PROFESSIONAL', 'ADMIN')")
    public ResponseEntity<ClinicDTO> getByName(
            @RequestParam String name,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) throws Exception {
        ClinicDTO clinic = clinicFacade.findByName(name);
        authorizationService.verifyCanAccessClinic(clinic.id(), jwt, authentication);
        return ResponseEntity.ok(clinic);
    }

    @PutMapping("/update/{id}")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'ADMIN')")
    public ResponseEntity<ClinicDTO> updateInstitutional(
            @PathVariable Long id,
            @Valid @RequestBody ClinicDTO dto,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) throws Exception {
        authorizationService.verifyCanAccessClinic(id, jwt, authentication);
        return ResponseEntity.ok(clinicFacade.updateInstitutionalData(id, dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) throws Exception {
        clinicFacade.delete(id);
        return ResponseEntity.noContent().build();
    }
}