package uk.co.fleeblewidget.rpp.models;

public class User {
  private String id;
  private UserRole role;
  private String registrarId;

  public enum UserRole {
    REGISTRAR,
    REGISTRY_ADMIN
  }

  public User(String id, UserRole role) {
    this.id = id;
    this.role = role;
    this.registrarId = null;
  }

  public User(String id, UserRole role, String registrarId) {
    this.id = id;
    this.role = role;
    this.registrarId = registrarId;
  }

  public String getId() { return id; }
  public UserRole getRole() { return role; }
  public String getRegistrarId() { return registrarId; }
}
