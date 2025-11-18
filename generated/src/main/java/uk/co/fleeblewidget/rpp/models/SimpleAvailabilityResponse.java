package uk.co.fleeblewidget.rpp.models;

public class SimpleAvailabilityResponse {
  private boolean available;

  public SimpleAvailabilityResponse(boolean available) {
    this.available = available;
  }

  public boolean isAvailable() { return available; }
}