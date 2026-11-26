package com.palavaca.back.controller;

import com.palavaca.back.dto.InventoryDTO;
import com.palavaca.back.service.InventoryService;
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
@RequestMapping("/api/v1/inventories")
@RequiredArgsConstructor
@Tag(name = "Inventario", description = "Control de existencias de insumos y medicamentos por finca")
public class InventoryController {

    private final InventoryService inventoryService;
    private final ResourceAuthorizationService authorization;

    @GetMapping
    @Operation(summary = "Obtener inventario de una finca")
    public ResponseEntity<List<InventoryDTO.Response>> getByFarm(
            @RequestParam("farm_id") UUID farmId,
            Authentication authentication) {
        authorization.requireFarm(authentication, farmId);
        return ResponseEntity.ok(inventoryService.findByFarmId(farmId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener inventario por ID")
    public ResponseEntity<InventoryDTO.Response> getById(@PathVariable UUID id, Authentication authentication) {
        authorization.requireInventory(authentication, id);
        return ResponseEntity.ok(inventoryService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Crear nuevo registro de inventario")
    public ResponseEntity<InventoryDTO.Response> create(
            @Valid @RequestBody InventoryDTO.CreateRequest request,
            Authentication authentication) {
        authorization.requireFarm(authentication, request.getFarmId());
        authorization.requireProductReference(authentication, request.getProductId());
        authorization.requireMedicationReference(authentication, request.getMedicationId());
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar nivel de inventario o stock mínimo")
    public ResponseEntity<InventoryDTO.Response> update(
            @PathVariable UUID id,
            @Valid @RequestBody InventoryDTO.UpdateRequest request,
            Authentication authentication) {
        authorization.requireInventory(authentication, id);
        return ResponseEntity.ok(inventoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar registro de inventario")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication authentication) {
        authorization.requireInventory(authentication, id);
        inventoryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
