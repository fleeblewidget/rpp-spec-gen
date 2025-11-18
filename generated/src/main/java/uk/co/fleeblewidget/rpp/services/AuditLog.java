package uk.co.fleeblewidget.rpp.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuditLog {
  private final List<AuditEntry> entries = new ArrayList<>();

  public static class AuditEntry {
    public final LocalDateTime timestamp;
    public final String userId;
    public final String operation;
    public final String domainName;
    public final String details;

    public AuditEntry(LocalDateTime timestamp, String userId, String operation,
                      String domainName, String details) {
      this.timestamp = timestamp;
      this.userId = userId;
      this.operation = operation;
      this.domainName = domainName;
      this.details = details;
    }

    @Override
    public String toString() {
      return String.format("[%s] %s: %s on %s - %s",
          timestamp, userId, operation, domainName, details);
    }
  }

  public void log(String userId, String operation, String domainName, String details) {
    entries.add(new AuditEntry(LocalDateTime.now(), userId, operation, 
                                domainName, details));
    System.out.println("AUDIT: " + entries.get(entries.size() - 1));
  }

  public List<AuditEntry> getEntries() {
    return new ArrayList<>(entries);
  }

  public boolean containsOperation(String operation, String domainName) {
    return entries.stream()
        .anyMatch(e -> e.operation.equals(operation) && e.domainName.equals(domainName));
  }
}