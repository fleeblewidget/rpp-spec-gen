package uk.co.fleeblewidget.rpp.services;

import uk.co.fleeblewidget.rpp.models.*;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class DomainService {
  private final Map<String, Domain> domainStore = new HashMap<>();
  private final AuditLog auditLog = new AuditLog();

  // ========== CREATE OPERATION ==========
  
  public OperationResult<Domain> createDomain(
      String name, 
      String registrar, 
      String duration, 
      User user) {
    
    // Precondition: Domain must not exist
    if (domainStore.containsKey(name)) {
      return OperationResult.failure("Domain already exists");
    }

    // Parse duration
    DurationParser.ParsedDuration parsed = DurationParser.parse(duration);
    if (!parsed.isValid()) {
      return OperationResult.failure(
          "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')");
    }

    // Precondition: Duration must be positive
    if (!parsed.isPositive()) {
      return OperationResult.failure("Duration must be positive");
    }

    // Authorization and registrar determination
    String domainRegistrar;
    
    if (user.getRole() == User.UserRole.REGISTRAR) {
      // Registrars cannot provide registrar parameter
      if (registrar != null) {
        return OperationResult.failure(
            "Registrar users cannot specify registrar parameter");
      }
      // Domain registrar is set to user's registrarId
      domainRegistrar = user.getRegistrarId();
      if (domainRegistrar == null) {
        return OperationResult.failure("Registrar user missing registrarId");
      }
    } else if (user.getRole() == User.UserRole.REGISTRY_ADMIN) {
      // RegistryAdmin must provide registrar parameter
      if (registrar == null) {
        return OperationResult.failure("RegistryAdmin must specify registrar parameter");
      }
      domainRegistrar = registrar;
      // TODO: Validate registrar exists via RegistrarService
    } else {
      return OperationResult.failure("Invalid user role");
    }

    // Calculate expiry date
    LocalDate expiryDate = LocalDate.now().plus(parsed.getDuration());

    // Create domain
    Domain domain = new Domain(name, domainRegistrar, expiryDate);
    domainStore.put(name, domain);

    // Audit log
    String auditDetails = "Domain created with registrar: " + domainRegistrar;
    if (user.getRole() == User.UserRole.REGISTRY_ADMIN) {
      auditDetails += ", user: " + user.getId();
    }
    auditLog.log(user.getId(), "CREATE", name, auditDetails);

    System.out.println("Domain created: " + name + " with registrar: " + domainRegistrar);
    
    return OperationResult.success(domain);
  }

  // ========== READ OPERATION ==========
  
  public OperationResult<Domain> readDomain(String name, User user) {
    // Precondition: Domain must exist
    Domain domain = domainStore.get(name);
    if (domain == null) {
      return OperationResult.failure("Domain not found");
    }

    // No authorization check for read (all users can read)
    System.out.println("Domain read: " + name);
    
    return OperationResult.success(domain);
  }

  // ========== RENEW OPERATION ==========
  
  public OperationResult<Domain> renewDomain(
      String name, 
      String duration, 
      User user) {
    
    // Precondition: Domain must exist
    Domain domain = domainStore.get(name);
    if (domain == null) {
      return OperationResult.failure("Domain not found");
    }

    // Precondition: Domain status must be Active
    if (domain.getStatus() != Domain.Status.ACTIVE) {
      return OperationResult.failure(
          "Cannot renew domain with status: " + domain.getStatus());
    }

    // Parse duration
    DurationParser.ParsedDuration parsed = DurationParser.parse(duration);
    if (!parsed.isValid()) {
      return OperationResult.failure(
          "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')");
    }

    if (!parsed.isPositive()) {
      return OperationResult.failure("Duration must be positive");
    }

    // Authorization - check user can manage this domain
    if (user.getRole() == User.UserRole.REGISTRAR) {
      if (!domain.getRegistrar().equals(user.getRegistrarId())) {
        return OperationResult.failure(
            "User not authorized to renew this domain");
      }
    }
    // RegistryAdmin can renew any domain

    // Calculate new expiry date
    LocalDate newExpiryDate = domain.getExpiryDate().plus(parsed.getDuration());

    // Update domain
    domain.setExpiryDate(newExpiryDate);
    domain.setUpdatedAt(LocalDateTime.now());

    // Audit log
    String auditDetails = "Domain renewed, new expiry: " + newExpiryDate;
    if (user.getRole() == User.UserRole.REGISTRY_ADMIN) {
      auditDetails += ", user: " + user.getId();
    }
    auditLog.log(user.getId(), "RENEW", name, auditDetails);

    System.out.println("Domain renewed: " + name + " new expiry: " + newExpiryDate);
    
    return OperationResult.success(domain);
  }

  // ========== DELETE OPERATION ==========
  
  public OperationResult<Domain> deleteDomain(String name, User user) {
    // Precondition: Domain must exist
    Domain domain = domainStore.get(name);
    if (domain == null) {
      return OperationResult.failure("Domain not found");
    }

    // Precondition: Domain status must be Active
    if (domain.getStatus() != Domain.Status.ACTIVE) {
      return OperationResult.failure(
          "Cannot delete domain with status: " + domain.getStatus());
    }

    // Authorization - check user can manage this domain
    if (user.getRole() == User.UserRole.REGISTRAR) {
      if (!domain.getRegistrar().equals(user.getRegistrarId())) {
        return OperationResult.failure(
            "User not authorized to delete this domain");
      }
    }
    // RegistryAdmin can delete any domain

    // Update domain status
    domain.setStatus(Domain.Status.PENDING_DELETE);
    domain.setUpdatedAt(LocalDateTime.now());

    // Audit log
    String auditDetails = "Domain moved to PENDING_DELETE";
    if (user.getRole() == User.UserRole.REGISTRY_ADMIN) {
      auditDetails += ", user: " + user.getId();
    }
    auditLog.log(user.getId(), "DELETE", name, auditDetails);

    System.out.println("Domain deleted: " + name + " status: PENDING_DELETE");
    
    return OperationResult.success(domain);
  }

  // ========== RESTORE OPERATION ==========
  
  public OperationResult<Domain> restoreDomain(String name, User user) {
    // Precondition: Domain must exist
    Domain domain = domainStore.get(name);
    if (domain == null) {
      return OperationResult.failure("Domain not found");
    }

    // Precondition: Domain status must be PendingDelete
    if (domain.getStatus() != Domain.Status.PENDING_DELETE) {
      return OperationResult.failure(
          "Cannot restore domain with status: " + domain.getStatus());
    }

    // Authorization - check user can manage this domain
    if (user.getRole() == User.UserRole.REGISTRAR) {
      if (!domain.getRegistrar().equals(user.getRegistrarId())) {
        return OperationResult.failure(
            "User not authorized to restore this domain");
      }
    }
    // RegistryAdmin can restore any domain

    // Update domain status
    domain.setStatus(Domain.Status.ACTIVE);
    domain.setUpdatedAt(LocalDateTime.now());

    // Audit log
    String auditDetails = "Domain restored to ACTIVE";
    if (user.getRole() == User.UserRole.REGISTRY_ADMIN) {
      auditDetails += ", user: " + user.getId();
    }
    auditLog.log(user.getId(), "RESTORE", name, auditDetails);

    System.out.println("Domain restored: " + name + " status: ACTIVE");
    
    return OperationResult.success(domain);
  }

  // ========== AVAILABILITY CHECK OPERATIONS ==========
  
  public SimpleAvailabilityResponse checkSimpleAvailability(String name) {
    Domain domain = domainStore.get(name);
    
    // Domain is available if it doesn't exist or is Deleted
    boolean available = (domain == null) || (domain.getStatus() == Domain.Status.DELETED);
    
    return new SimpleAvailabilityResponse(available);
  }

  public OperationCheckResponse checkOperationAvailability(String name, String operation, User user) {
    // Validate operation parameter
    if (!operation.equals("CREATE") && !operation.equals("RESTORE") && 
        !operation.equals("RENEW") && !operation.equals("DELETE")) {
      return null; // Controller will handle this as 400 Bad Request
    }

    Domain domain = domainStore.get(name);
    boolean canPerform;
    String reason = null;
    double price;

    switch (operation) {
      case "CREATE":
        price = 10.00;
        if (domain == null) {
          canPerform = true;
        } else if (domain.getStatus() == Domain.Status.DELETED) {
          canPerform = true;
        } else {
          canPerform = false;
          reason = switch (domain.getStatus()) {
            case ACTIVE -> "Domain is currently registered";
            case PENDING_DELETE -> "Domain is pending deletion";
            case EXPIRED -> "Domain is expired";
            default -> "Domain is not available";
          };
        }
        break;

      case "RESTORE":
        price = 15.00;
        if (domain == null) {
          canPerform = false;
          reason = "Domain not found";
        } else if (domain.getStatus() != Domain.Status.PENDING_DELETE) {
          canPerform = false;
          reason = "Domain is not in PendingDelete status";
        } else if (user.getRole() == User.UserRole.REGISTRAR && 
                   !domain.getRegistrar().equals(user.getRegistrarId())) {
          canPerform = false;
          reason = "User not authorized to restore this domain";
        } else {
          canPerform = true;
        }
        break;

      case "RENEW":
        price = 10.00;
        if (domain == null) {
          canPerform = false;
          reason = "Domain not found";
        } else if (domain.getStatus() != Domain.Status.ACTIVE) {
          canPerform = false;
          reason = "Domain is not Active";
        } else if (user.getRole() == User.UserRole.REGISTRAR && 
                   !domain.getRegistrar().equals(user.getRegistrarId())) {
          canPerform = false;
          reason = "User not authorized to renew this domain";
        } else {
          canPerform = true;
        }
        break;

      case "DELETE":
        price = 0.00;
        if (domain == null) {
          canPerform = false;
          reason = "Domain not found";
        } else if (domain.getStatus() != Domain.Status.ACTIVE) {
          canPerform = false;
          reason = "Domain is not Active";
        } else if (user.getRole() == User.UserRole.REGISTRAR && 
                   !domain.getRegistrar().equals(user.getRegistrarId())) {
          canPerform = false;
          reason = "User not authorized to delete this domain";
        } else {
          canPerform = true;
        }
        break;

      default:
        return null;
    }
    
    return new OperationCheckResponse(canPerform, operation, name, price, "GBP", reason);
  }

  // ========== HELPER METHODS ==========
  
  public AuditLog getAuditLog() {
    return auditLog;
  }

  public Map<String, Domain> getDomainStore() {
    return domainStore;
  }
}