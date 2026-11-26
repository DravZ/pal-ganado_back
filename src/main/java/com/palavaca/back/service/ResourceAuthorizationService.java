package com.palavaca.back.service;

import com.palavaca.back.model.Farm;
import com.palavaca.back.model.FinancialRecord;
import com.palavaca.back.model.Inventory;
import com.palavaca.back.model.InventoryMovement;
import com.palavaca.back.model.Medication;
import com.palavaca.back.model.MilkProduction;
import com.palavaca.back.model.OfflineSyncLog;
import com.palavaca.back.model.Organization;
import com.palavaca.back.model.Product;
import com.palavaca.back.model.PurchaseRecord;
import com.palavaca.back.model.Supplier;
import com.palavaca.back.model.User;
import com.palavaca.back.repository.FarmRepository;
import com.palavaca.back.repository.FinancialRecordRepository;
import com.palavaca.back.repository.InventoryMovementRepository;
import com.palavaca.back.repository.InventoryRepository;
import com.palavaca.back.repository.MedicationRepository;
import com.palavaca.back.repository.MilkProductionRepository;
import com.palavaca.back.repository.OfflineSyncLogRepository;
import com.palavaca.back.repository.ProductRepository;
import com.palavaca.back.repository.PurchaseRecordRepository;
import com.palavaca.back.repository.SupplierRepository;
import com.palavaca.back.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Autorización de recursos que antes solo exigían sesión (OWASP API1 / BOLA).
 * Reutiliza las reglas de organización/finca de {@link HatoAuthorizationService}.
 */
@Service
@RequiredArgsConstructor
public class ResourceAuthorizationService {

    private final HatoAuthorizationService hato;
    private final FarmRepository farmRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final FinancialRecordRepository financialRecordRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final MedicationRepository medicationRepository;
    private final MilkProductionRepository milkProductionRepository;
    private final PurchaseRecordRepository purchaseRecordRepository;
    private final SupplierRepository supplierRepository;
    private final OfflineSyncLogRepository offlineSyncLogRepository;

    public User currentUser(Authentication authentication) {
        return hato.currentUser(authentication);
    }

    public UUID currentOrganizationId(Authentication authentication) {
        return organizationId(currentUser(authentication));
    }

    public boolean isOrganizationAdmin(User user) {
        return hato.isOrganizationAdmin(user);
    }

    public void requireOrganization(Authentication authentication, UUID organizationId) {
        hato.requireOrganization(authentication, organizationId);
    }

    public void requireFarm(Authentication authentication, UUID farmId) {
        if (farmId == null) forbidden();
        try {
            hato.requireFarm(authentication, farmId);
        } catch (EntityNotFoundException exception) {
            throw notFound(exception.getMessage());
        }
    }

    public void requireAnimal(Authentication authentication, UUID animalId) {
        if (animalId == null) forbidden();
        try {
            hato.requireAnimal(authentication, animalId);
        } catch (EntityNotFoundException exception) {
            throw notFound(exception.getMessage());
        }
    }

    /** Valida una organización y, si se envía, una finca; sin ambos se rechaza para evitar listados globales. */
    public void requireScope(Authentication authentication, UUID organizationId, UUID farmId) {
        User user = currentUser(authentication);
        UUID effectiveOrgId = organizationId;
        Farm farm = null;
        if (farmId != null) {
            farm = farmRepository.findById(farmId)
                    .orElseThrow(() -> notFound("Finca no encontrada"));
            if (effectiveOrgId == null) effectiveOrgId = organizationId(farm.getOrganization());
            if (!effectiveOrgId.equals(organizationId(farm.getOrganization()))) forbidden();
            if (!"active".equalsIgnoreCase(farm.getStatus())) forbidden();
        }
        if (effectiveOrgId == null || !effectiveOrgId.equals(organizationId(user))) forbidden();

        if (farmId != null && !isOrganizationAdmin(user)
                && (user.getFarm() == null || !farmId.equals(user.getFarm().getId()))) {
            forbidden();
        }
    }

    public void requireProduct(Authentication authentication, UUID id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> notFound("Producto no encontrado"));
        requireScope(authentication, organizationId(product.getOrganization()), null);
    }

    public void requireProductReference(Authentication authentication, UUID id) {
        if (id == null) return;
        requireProduct(authentication, id);
    }

    public void requireFinancialRecord(Authentication authentication, UUID id) {
        FinancialRecord record = financialRecordRepository.findById(id)
                .orElseThrow(() -> notFound("Movimiento financiero no encontrado"));
        requireScope(authentication, organizationId(record.getOrganization()),
                record.getFarm() == null ? null : record.getFarm().getId());
    }

    public void requireInventory(Authentication authentication, UUID id) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> notFound("Inventario no encontrado"));
        requireScope(authentication, organizationId(inventory.getFarm().getOrganization()),
                inventory.getFarm().getId());
    }

    public void requireInventoryMovement(Authentication authentication, UUID id) {
        InventoryMovement movement = inventoryMovementRepository.findById(id)
                .orElseThrow(() -> notFound("Movimiento de inventario no encontrado"));
        requireInventory(authentication, movement.getInventory().getId());
    }

    /**
     * Los medicamentos creados antes de añadir el campo de organización son visibles pero no
     * modificables; el resto solo puede ser consultado por su propia organización.
     */
    public void requireMedication(Authentication authentication, UUID id, boolean writing) {
        Medication medication = medicationRepository.findById(id)
                .orElseThrow(() -> notFound("Medicamento no encontrado"));
        UUID orgId = organizationId(medication.getOrganization());
        if (orgId == null) {
            if (writing) forbidden();
            return;
        }
        requireOrganization(authentication, orgId);
    }

    public void requireMedicationReference(Authentication authentication, UUID id) {
        if (id == null) return;
        requireMedication(authentication, id, false);
    }

    public void requireSupplierReference(Authentication authentication, UUID id) {
        if (id == null) return;
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> notFound("Proveedor no encontrado"));
        requireOrganization(authentication, organizationId(supplier.getOrganization()));
    }

    public void requireMilkProduction(Authentication authentication, UUID id) {
        MilkProduction production = milkProductionRepository.findById(id)
                .orElseThrow(() -> notFound("Registro de producción no encontrado"));
        requireAnimal(authentication, production.getAnimal().getId());
    }

    public void requirePurchaseRecord(Authentication authentication, UUID id) {
        PurchaseRecord purchase = purchaseRecordRepository.findById(id)
                .orElseThrow(() -> notFound("Compra no encontrada"));
        requireScope(authentication, organizationId(purchase.getOrganization()),
                purchase.getFarm() == null ? null : purchase.getFarm().getId());
    }

    /** Admin: cualquier usuario de su organización; usuario normal: solo sus propios registros. */
    public void requireUserScope(Authentication authentication, UUID userId, boolean adminMayReadOthers) {
        User current = currentUser(authentication);
        if (userId == null) forbidden();
        if (userId.equals(current.getId())) return;
        if (!adminMayReadOthers || !isOrganizationAdmin(current)) forbidden();
        User target = userRepository.findById(userId)
                .orElseThrow(() -> notFound("Usuario no encontrado"));
        if (!organizationId(target.getOrganization()).equals(organizationId(current))) forbidden();
    }

    public void requireSyncLog(Authentication authentication, UUID id) {
        OfflineSyncLog log = offlineSyncLogRepository.findById(id)
                .orElseThrow(() -> notFound("Registro de sincronización no encontrado"));
        requireUserScope(authentication, log.getUser() == null ? null : log.getUser().getId(), true);
    }

    private static UUID organizationId(Organization organization) {
        return organization == null ? null : organization.getId();
    }

    private static UUID organizationId(User user) {
        return organizationId(user.getOrganization());
    }

    private static void forbidden() {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "El recurso está fuera de tu alcance autorizado.");
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
