package uk.co.fleeblewidget.rpp.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Domain {
  private String name;
  private String registrar;
  private LocalDate expiryDate;
  private Status status;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  public enum Status {
    ACTIVE,
    EXPIRED,
    DELETED,
    PENDING_DELETE
  }

  public Domain(String name, String registrar, LocalDate expiryDate) {
    this.name = name;
    this.registrar = registrar;
    this.expiryDate = expiryDate;
    this.status = Status.ACTIVE;
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }

  // Getters and setters
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public String getRegistrar() { return registrar; }
  public void setRegistrar(String registrar) { this.registrar = registrar; }

  public LocalDate getExpiryDate() { return expiryDate; }
  public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

  public Status getStatus() { return status; }
  public void setStatus(Status status) { this.status = status; }

  public LocalDateTime getCreatedAt() { return createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}