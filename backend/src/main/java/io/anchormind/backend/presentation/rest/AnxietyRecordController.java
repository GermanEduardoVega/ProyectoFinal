package io.anchormind.backend.presentation.rest;

import io.anchormind.backend.business.facade.AnxietyRecordFacade;
import io.anchormind.backend.config.security.SecurityAuthorizationService;
import io.anchormind.backend.domain.dto.AnxietyRecordDTO;
import io.anchormind.backend.domain.dto.AnxietyRecordRequestDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/anxiety-records")
public class AnxietyRecordController {

    private final AnxietyRecordFacade recordFacade;
    private final SecurityAuthorizationService authorizationService;

    public AnxietyRecordController(AnxietyRecordFacade recordFacade,
                                   SecurityAuthorizationService authorizationService) {
        this.recordFacade = recordFacade;
        this.authorizationService = authorizationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT', 'ADMIN')")
    public ResponseEntity<AnxietyRecordDTO> createRecord(
            @Valid @RequestBody AnxietyRecordRequestDTO requestDTO,
            @RequestParam String username,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        authorizationService.verifyCanCreateRecordForUser(username, jwt, authentication);
        AnxietyRecordDTO response = recordFacade.analyzeAndSave(requestDTO.getRawInput(), username);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AnxietyRecordDTO>> getAllRecords() {
        List<AnxietyRecordDTO> records = recordFacade.findAllRecords();
        return ResponseEntity.ok(records);
    }

    @GetMapping("/patient/{username}")
    @PreAuthorize("hasAnyRole('PATIENT', 'PROFESSIONAL', 'CLINIC_ADMIN', 'ADMIN')")
    public ResponseEntity<List<AnxietyRecordDTO>> getRecordsByPatient(
            @PathVariable String username,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        authorizationService.verifyCanAccessPatientData(username, jwt, authentication);
        List<AnxietyRecordDTO> records = recordFacade.findRecordsByPatient(username);
        return ResponseEntity.ok(records);
    }

    @GetMapping("/clinic/{clinicId}")
    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'ADMIN')")
    public ResponseEntity<List<AnxietyRecordDTO>> getRecordsByClinic(
            @PathVariable Long clinicId,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        authorizationService.verifyCanAccessClinic(clinicId, jwt, authentication);
        return ResponseEntity.ok(recordFacade.findRecordsByClinic(clinicId));
    }
}
