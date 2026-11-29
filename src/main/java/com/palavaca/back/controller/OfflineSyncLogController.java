package com.palavaca.back.controller;

import com.palavaca.back.dto.OfflineSyncLogDTO;
import com.palavaca.back.model.User;
import com.palavaca.back.service.OfflineSyncLogService;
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
@RequestMapping({"/api/v1/offline-sync", "/api/v1/sync-queue"})
@RequiredArgsConstructor
@Tag(name = "Sincronización Offline", description = "Cola de sincronización de datos de campo")
public class OfflineSyncLogController {

    private final OfflineSyncLogService offlineSyncLogService;
    private final ResourceAuthorizationService authorization;

    @GetMapping
    @Operation(summary = "Obtener registros de sincronización pendientes")
    public ResponseEntity<List<OfflineSyncLogDTO.Response>> getPending(
            @RequestParam(value = "user_id", required = false) UUID userId,
            Authentication authentication) {
        User current = authorization.currentUser(authentication);
        if (userId != null) {
            authorization.requireUserScope(authentication, userId, true);
            return ResponseEntity.ok(offlineSyncLogService.findPendingByUser(userId));
        }
        return ResponseEntity.ok(authorization.isOrganizationAdmin(current)
                ? offlineSyncLogService.findPendingByOrganizationId(current.getOrganization().getId())
                : offlineSyncLogService.findPendingByUser(current.getId()));
    }

    @PostMapping
    @Operation(summary = "Registrar evento capturado en modo offline")
    public ResponseEntity<OfflineSyncLogDTO.Response> create(
            @Valid @RequestBody OfflineSyncLogDTO.CreateRequest request,
            Authentication authentication) {
        authorizeOwner(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(offlineSyncLogService.create(request));
    }

    @PostMapping("/batch")
    @Operation(summary = "Registrar varios eventos capturados en modo offline")
    public ResponseEntity<List<OfflineSyncLogDTO.Response>> createBatch(
            @Valid @RequestBody List<OfflineSyncLogDTO.CreateRequest> requests,
            Authentication authentication) {
        requests.forEach(request -> authorizeOwner(request, authentication));
        List<OfflineSyncLogDTO.Response> saved = requests.stream()
                .map(offlineSyncLogService::create)
                .toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PatchMapping("/{id}/processed")
    @Operation(summary = "Marcar evento como procesado correctamente")
    public ResponseEntity<OfflineSyncLogDTO.Response> markAsProcessed(
            @PathVariable UUID id,
            Authentication authentication) {
        authorization.requireSyncLog(authentication, id);
        return ResponseEntity.ok(offlineSyncLogService.markAsProcessed(id));
    }

    private void authorizeOwner(OfflineSyncLogDTO.CreateRequest request, Authentication authentication) {
        if (request.getUserId() == null) {
            request.setUserId(authorization.currentUser(authentication).getId());
        } else {
            authorization.requireUserScope(authentication, request.getUserId(), true);
        }
    }
}
