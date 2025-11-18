package uk.co.fleeblewidget.rpp.controllers;

import uk.co.fleeblewidget.rpp.models.*;
import uk.co.fleeblewidget.rpp.services.DomainService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/domains")
@CrossOrigin(origins = "*") // Allow requests from any origin (for development)
public class DomainController {

  @Autowired
  private DomainService domainService;

  // For testing purposes
  public DomainController() {}
  public DomainController(DomainService domainService) {
    this.domainService = domainService;
  }

  @PostMapping
  public ResponseEntity<?> createDomain(
      @RequestBody CreateDomainRequest request,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    User.UserRole role = User.UserRole.valueOf(userRole);
    User user;
    
    if (role == User.UserRole.REGISTRAR) {
      if (registrarId == null) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse("Registrar users must provide X-Registrar-Id header"));
      }
      user = new User(userId, role, registrarId);
    } else {
      user = new User(userId, role);
    }
    
    OperationResult<Domain> result = domainService.createDomain(
        request.name, request.registrar, request.duration, user);

    if (result.isSuccess()) {
      return ResponseEntity.status(HttpStatus.CREATED).body(result.getData());
    } else {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse(result.getError()));
    }
  }

  @GetMapping("/{name}")
  public ResponseEntity<?> readDomain(
      @PathVariable String name,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    User.UserRole role = User.UserRole.valueOf(userRole);
    User user = (role == User.UserRole.REGISTRAR) 
        ? new User(userId, role, registrarId)
        : new User(userId, role);
    
    OperationResult<Domain> result = domainService.readDomain(name, user);

    if (result.isSuccess()) {
      return ResponseEntity.ok(result.getData());
    } else {
      return ResponseEntity.status(HttpStatus.NOT_FOUND)
          .body(new ErrorResponse(result.getError()));
    }
  }

  @PostMapping("/{name}/renew")
  public ResponseEntity<?> renewDomain(
      @PathVariable String name,
      @RequestBody RenewDomainRequest request,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    User.UserRole role = User.UserRole.valueOf(userRole);
    User user = (role == User.UserRole.REGISTRAR) 
        ? new User(userId, role, registrarId)
        : new User(userId, role);
    
    OperationResult<Domain> result = domainService.renewDomain(name, request.duration, user);

    if (result.isSuccess()) {
      return ResponseEntity.ok(result.getData());
    } else {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse(result.getError()));
    }
  }

  @DeleteMapping("/{name}")
  public ResponseEntity<?> deleteDomain(
      @PathVariable String name,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    User.UserRole role = User.UserRole.valueOf(userRole);
    User user = (role == User.UserRole.REGISTRAR) 
        ? new User(userId, role, registrarId)
        : new User(userId, role);
    
    OperationResult<Domain> result = domainService.deleteDomain(name, user);

    if (result.isSuccess()) {
      return ResponseEntity.ok(result.getData());
    } else {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse(result.getError()));
    }
  }

  @PostMapping("/{name}/restore")
  public ResponseEntity<?> restoreDomain(
      @PathVariable String name,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    User.UserRole role = User.UserRole.valueOf(userRole);
    User user = (role == User.UserRole.REGISTRAR) 
        ? new User(userId, role, registrarId)
        : new User(userId, role);
    
    OperationResult<Domain> result = domainService.restoreDomain(name, user);

    if (result.isSuccess()) {
      return ResponseEntity.ok(result.getData());
    } else {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse(result.getError()));
    }
  }

  @GetMapping("/{name}/availability")
  public ResponseEntity<SimpleAvailabilityResponse> checkSimpleAvailability(
      @PathVariable String name) {
    SimpleAvailabilityResponse response = domainService.checkSimpleAvailability(name);
    return ResponseEntity.ok(response);
  }

  @GetMapping("/{name}/operation-check")
  public ResponseEntity<?> checkOperationAvailability(
      @PathVariable String name,
      @RequestParam(required = false) String operation,
      @RequestHeader("X-User-Id") String userId,
      @RequestHeader("X-User-Role") String userRole,
      @RequestHeader(value = "X-Registrar-Id", required = false) String registrarId) {
    
    if (operation == null || operation.isEmpty()) {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse("Operation parameter required"));
    }

    User.UserRole role = User.UserRole.valueOf(userRole);
    User user = (role == User.UserRole.REGISTRAR) 
        ? new User(userId, role, registrarId)
        : new User(userId, role);

    OperationCheckResponse response = domainService.checkOperationAvailability(name, operation, user);
    
    if (response == null) {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(new ErrorResponse("Unsupported operation: " + operation));
    }
    
    return ResponseEntity.ok(response);
  }

  // ========== DTO Classes ==========

  public static class CreateDomainRequest {
    public String name;
    public String registrar;
    public String duration;
  }

  public static class RenewDomainRequest {
    public String duration;
  }

  public static class ErrorResponse {
    public String error;

    public ErrorResponse(String error) {
      this.error = error;
    }
  }
}