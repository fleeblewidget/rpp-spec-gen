package uk.co.fleeblewidget.rpp.models;

public class OperationCheckResponse {
  private boolean canPerform;
  private String operation;
  private String name;
  private Price price;
  private String reason;

  public static class Price {
    private double amount;
    private String currency;

    public Price(double amount, String currency) {
      this.amount = amount;
      this.currency = currency;
    }

    public double getAmount() { return amount; }
    public String getCurrency() { return currency; }
  }

  public OperationCheckResponse(boolean canPerform, String operation, String name, 
                                 double priceAmount, String priceCurrency, String reason) {
    this.canPerform = canPerform;
    this.operation = operation;
    this.name = name;
    this.price = new Price(priceAmount, priceCurrency);
    this.reason = reason;
  }

  public boolean isCanPerform() { return canPerform; }
  public String getOperation() { return operation; }
  public String getName() { return name; }
  public Price getPrice() { return price; }
  public String getReason() { return reason; }
}