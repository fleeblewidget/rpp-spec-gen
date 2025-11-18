package uk.co.fleeblewidget.rpp.services;

import uk.co.fleeblewidget.rpp.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class DomainServiceTest {

  private DomainService domainService;
  private User registryAdmin;
  private User registrar1;

  @BeforeEach
  void setUp() {
    domainService = new DomainService();
    registryAdmin = new User("admin-1", User.UserRole.REGISTRY_ADMIN);
    registrar1 = new User("registrar-user-1", User.UserRole.REGISTRAR, "registrar-1");
  }

  // ========== CREATE TESTS ==========

  @Test
  void testCreateDomainByRegistrar() {
    OperationResult<Domain> result = domainService.createDomain(
        "example.uk", null, "1y", registrar1);

    assertTrue(result.isSuccess());
    assertNotNull(result.getData());
    assertEquals("example.uk", result.getData().getName());
    assertEquals("registrar-1", result.getData().getRegistrar());
    assertEquals(Domain.Status.ACTIVE, result.getData().getStatus());
    assertTrue(domainService.getAuditLog().containsOperation("CREATE", "example.uk"));
  }

  @Test
  void testCreateDomainByAdminForOtherRegistrar() {
    OperationResult<Domain> result = domainService.createDomain(
        "example.uk", "registrar-2", "1y", registryAdmin);

    assertTrue(result.isSuccess());
    assertNotNull(result.getData());
    assertEquals("example.uk", result.getData().getName());
    assertEquals("registrar-2", result.getData().getRegistrar());
  }

  @Test
  void testCreateDomainAlreadyExists() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    OperationResult<Domain> result = domainService.createDomain(
        "example.uk", null, "1y", registrar1);

    assertFalse(result.isSuccess());
    assertEquals("Domain already exists", result.getError());
  }

  @Test
  void testCreateDomainInvalidDuration() {
    OperationResult<Domain> result = domainService.createDomain(
        "newdomain.uk", null, "invalid", registrar1);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("Duration format invalid"));
  }

  @Test
  void testCreateDomainRegistrarProvidedRegistrarParam() {
    OperationResult<Domain> result = domainService.createDomain(
        "newdomain.uk", "registrar-2", "1y", registrar1);

    assertFalse(result.isSuccess());
    assertEquals("Registrar users cannot specify registrar parameter", result.getError());
  }

  @Test
  void testCreateDomainAdminMissingRegistrarParam() {
    OperationResult<Domain> result = domainService.createDomain(
        "newdomain.uk", null, "1y", registryAdmin);

    assertFalse(result.isSuccess());
    assertEquals("RegistryAdmin must specify registrar parameter", result.getError());
  }

  // ========== READ TESTS ==========

  @Test
  void testReadDomainSuccessByAdmin() {
    domainService.createDomain("example.uk", "registrar-1", "1y", registryAdmin);
    OperationResult<Domain> result = domainService.readDomain("example.uk", registryAdmin);

    assertTrue(result.isSuccess());
    assertEquals("example.uk", result.getData().getName());
  }

  @Test
  void testReadDomainSuccessByRegistrar() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    OperationResult<Domain> result = domainService.readDomain("example.uk", registrar1);

    assertTrue(result.isSuccess());
    assertEquals("example.uk", result.getData().getName());
  }

  @Test
  void testReadDomainNotFound() {
    OperationResult<Domain> result = domainService.readDomain("nonexistent.uk", 
                                                               registryAdmin);

    assertFalse(result.isSuccess());
    assertEquals("Domain not found", result.getError());
  }

  // ========== RENEW TESTS ==========

  @Test
  void testRenewDomainSuccess() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    OperationResult<Domain> result = domainService.renewDomain(
        "example.uk", "1y", registrar1);

    assertTrue(result.isSuccess());
    assertTrue(domainService.getAuditLog().containsOperation("RENEW", "example.uk"));
  }

  @Test
  void testRenewDomainUnauthorized() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    User registrar2 = new User("registrar-user-2", User.UserRole.REGISTRAR, "registrar-2");
    OperationResult<Domain> result = domainService.renewDomain(
        "example.uk", "1y", registrar2);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("not authorized"));
  }

  @Test
  void testRenewDomainDeleted() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    OperationResult<Domain> result = domainService.renewDomain(
        "example.uk", "1y", registrar1);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("Cannot renew domain"));
  }

  // ========== DELETE TESTS ==========

  @Test
  void testDeleteDomainSuccess() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    OperationResult<Domain> result = domainService.deleteDomain("example.uk", registrar1);

    assertTrue(result.isSuccess());
    assertEquals(Domain.Status.PENDING_DELETE, result.getData().getStatus());
    assertTrue(domainService.getAuditLog().containsOperation("DELETE", "example.uk"));
  }

  @Test
  void testDeleteDomainUnauthorized() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    User registrar2 = new User("registrar-user-2", User.UserRole.REGISTRAR, "registrar-2");
    OperationResult<Domain> result = domainService.deleteDomain("example.uk", registrar2);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("not authorized"));
  }

  @Test
  void testDeleteAlreadyDeletedDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    OperationResult<Domain> result = domainService.deleteDomain("example.uk", registrar1);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("Cannot delete domain"));
  }

  // ========== RESTORE TESTS ==========

  @Test
  void testRestoreDomainSuccess() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    OperationResult<Domain> result = domainService.restoreDomain("example.uk", registrar1);

    assertTrue(result.isSuccess());
    assertEquals(Domain.Status.ACTIVE, result.getData().getStatus());
    assertTrue(domainService.getAuditLog().containsOperation("RESTORE", "example.uk"));
  }

  @Test
  void testRestoreDomainWrongStatus() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    OperationResult<Domain> result = domainService.restoreDomain("example.uk", registrar1);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("Cannot restore domain"));
  }

  @Test
  void testRestoreDomainUnauthorized() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    User registrar2 = new User("registrar-user-2", User.UserRole.REGISTRAR, "registrar-2");
    OperationResult<Domain> result = domainService.restoreDomain("example.uk", registrar2);

    assertFalse(result.isSuccess());
    assertTrue(result.getError().contains("not authorized"));
  }

  // ========== AVAILABILITY TESTS ==========

  @Test
  void testCheckSimpleAvailabilityForNonExistentDomain() {
    SimpleAvailabilityResponse response = domainService.checkSimpleAvailability("newdomain.uk");
    assertTrue(response.isAvailable());
  }

  @Test
  void testCheckSimpleAvailabilityForActiveDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    SimpleAvailabilityResponse response = domainService.checkSimpleAvailability("example.uk");
    assertFalse(response.isAvailable());
  }

  @Test
  void testCheckOperationCreateForAvailableDomain() {
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "newdomain.uk", "CREATE", registrar1);

    assertTrue(response.isCanPerform());
    assertEquals("CREATE", response.getOperation());
    assertEquals("newdomain.uk", response.getName());
    assertEquals(10.00, response.getPrice().getAmount());
    assertEquals("GBP", response.getPrice().getCurrency());
    assertNull(response.getReason());
  }

  @Test
  void testCheckOperationCreateForActiveDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "CREATE", registrar1);

    assertFalse(response.isCanPerform());
    assertEquals("CREATE", response.getOperation());
    assertEquals("example.uk", response.getName());
    assertEquals(10.00, response.getPrice().getAmount());
    assertEquals("GBP", response.getPrice().getCurrency());
    assertEquals("Domain is currently registered", response.getReason());
  }

  @Test
  void testCheckOperationRestoreForPendingDeleteDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "RESTORE", registrar1);

    assertTrue(response.isCanPerform());
    assertEquals("RESTORE", response.getOperation());
    assertEquals(15.00, response.getPrice().getAmount());
    assertNull(response.getReason());
  }

  @Test
  void testCheckOperationRestoreForActiveDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "RESTORE", registrar1);

    assertFalse(response.isCanPerform());
    assertEquals("Domain is not in PendingDelete status", response.getReason());
  }

  @Test
  void testCheckOperationRestoreUnauthorized() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    User registrar2 = new User("registrar-user-2", User.UserRole.REGISTRAR, "registrar-2");
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "RESTORE", registrar2);

    assertFalse(response.isCanPerform());
    assertEquals("User not authorized to restore this domain", response.getReason());
  }

  @Test
  void testCheckOperationRenewForActiveDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "RENEW", registrar1);

    assertTrue(response.isCanPerform());
    assertEquals("RENEW", response.getOperation());
    assertEquals(10.00, response.getPrice().getAmount());
    assertNull(response.getReason());
  }

  @Test
  void testCheckOperationRenewForDeletedDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    domainService.deleteDomain("example.uk", registrar1);
    
    // Manually set to DELETED status for test
    domainService.getDomainStore().get("example.uk").setStatus(Domain.Status.DELETED);
    
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "RENEW", registrar1);

    assertFalse(response.isCanPerform());
    assertEquals("Domain is not Active", response.getReason());
  }

  @Test
  void testCheckOperationDeleteForActiveDomain() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "DELETE", registrar1);

    assertTrue(response.isCanPerform());
    assertEquals("DELETE", response.getOperation());
    assertEquals(0.00, response.getPrice().getAmount());
    assertNull(response.getReason());
  }

  @Test
  void testCheckOperationDeleteUnauthorized() {
    domainService.createDomain("example.uk", null, "1y", registrar1);
    
    User registrar2 = new User("registrar-user-2", User.UserRole.REGISTRAR, "registrar-2");
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "DELETE", registrar2);

    assertFalse(response.isCanPerform());
    assertEquals("User not authorized to delete this domain", response.getReason());
  }

  @Test
  void testCheckOperationWithInvalidOperation() {
    OperationCheckResponse response = domainService.checkOperationAvailability(
        "example.uk", "TRANSFER", registrar1);
    assertNull(response);
  }
}