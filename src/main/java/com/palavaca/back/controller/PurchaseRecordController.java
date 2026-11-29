package com.palavaca.back.controller;

import com.palavaca.back.dto.PurchaseRecordDTO;
import com.palavaca.back.service.PurchaseRecordService;
import com.palavaca.back.service.ResourceAuthorizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/purchase-records", "/api/v1/purchases"})
@RequiredArgsConstructor
@Tag(name = "Compras", description = "Gestión de compras a proveedores de la organización")
public class PurchaseRecordController {

    private final PurchaseRecordService purchaseRecordService;
    private final ResourceAuthorizationService authorization;

    @GetMapping
    @Operation(summary = "Obtener historial de compras de una organización o finca")
    public ResponseEntity<List<PurchaseRecordDTO.Response>> getByOrganization(
            @RequestParam(value = "organization_id", required = false) UUID organizationId,
            @RequestParam(value = "farm_id", required = false) UUID farmId,
            Authentication authentication) {
        if (farmId == null && organizationId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requiere organization_id o farm_id");
        }
        authorization.requireScope(authentication, organizationId, farmId);
        if (farmId != null) return ResponseEntity.ok(purchaseRecordService.findByFarmId(farmId));
        return ResponseEntity.ok(purchaseRecordService.findByOrganizationId(organizationId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener registro de compra por ID")
    public ResponseEntity<PurchaseRecordDTO.Response> getById(
            @PathVariable UUID id,
            Authentication authentication) {
        authorization.requirePurchaseRecord(authentication, id);
        return ResponseEntity.ok(purchaseRecordService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Registrar nueva compra")
    public ResponseEntity<PurchaseRecordDTO.Response> create(
            @Valid @RequestBody PurchaseRecordDTO.CreateRequest request,
            Authentication authentication) {
        authorization.requireScope(authentication, request.getOrganizationId(), request.getFarmId());
        authorization.requireSupplierReference(authentication, request.getSupplierId());
        authorization.requireProductReference(authentication, request.getProductId());
        authorization.requireMedicationReference(authentication, request.getMedicationId());
        if (request.getLines() != null) {
            request.getLines().forEach(line ->
                    authorization.requireProductReference(authentication, line.getProductId()));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseRecordService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar registro de compra")
    public ResponseEntity<PurchaseRecordDTO.Response> update(
            @PathVariable UUID id,
            @Valid @RequestBody PurchaseRecordDTO.UpdateRequest request,
            Authentication authentication) {
        authorization.requirePurchaseRecord(authentication, id);
        authorization.requireSupplierReference(authentication, request.getSupplierId());
        if (request.getLines() != null) {
            request.getLines().forEach(line ->
                    authorization.requireProductReference(authentication, line.getProductId()));
        }
        return ResponseEntity.ok(purchaseRecordService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un registro de compra")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication authentication) {
        authorization.requirePurchaseRecord(authentication, id);
        purchaseRecordService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
