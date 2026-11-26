package com.palavaca.back.controller;

import com.palavaca.back.dto.MedicationDTO;
import com.palavaca.back.service.MedicationService;
import com.palavaca.back.service.ResourceAuthorizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/medications")
@RequiredArgsConstructor
@Tag(name = "Medicamentos", description = "Catálogo de medicamentos y vacunas por organización")
public class MedicationController {

    private final MedicationService medicationService;
    private final ResourceAuthorizationService authorization;

    @GetMapping
    @Operation(summary = "Obtener catálogo de medicamentos de la organización")
    public ResponseEntity<List<MedicationDTO.Response>> getAll(Authentication authentication) {
        return ResponseEntity.ok(medicationService.findAll(authorization.currentOrganizationId(authentication)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener medicamento por UUID")
    public ResponseEntity<MedicationDTO.Response> getById(
            @PathVariable UUID id,
            Authentication authentication) {
        UUID organizationId = authorization.currentOrganizationId(authentication);
        authorization.requireMedication(authentication, id, false);
        return ResponseEntity.ok(medicationService.findById(id, organizationId));
    }

    @PostMapping
    @Operation(summary = "Registrar nuevo medicamento en el catálogo de la organización")
    public ResponseEntity<MedicationDTO.Response> create(
            @Valid @RequestBody MedicationDTO.CreateRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                medicationService.create(request, authorization.currentOrganizationId(authentication)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar información de un medicamento")
    public ResponseEntity<MedicationDTO.Response> update(
            @PathVariable UUID id,
            @Valid @RequestBody MedicationDTO.UpdateRequest request,
            Authentication authentication) {
        authorization.requireMedication(authentication, id, true);
        return ResponseEntity.ok(medicationService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un medicamento")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication authentication) {
        authorization.requireMedication(authentication, id, true);
        medicationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
