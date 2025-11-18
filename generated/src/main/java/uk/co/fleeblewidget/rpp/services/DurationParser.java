package uk.co.fleeblewidget.rpp.services;

import java.time.Period;

public class DurationParser {
  
  public static class ParsedDuration {
    private boolean valid;
    private Period duration;

    private ParsedDuration(boolean valid, Period duration) {
      this.valid = valid;
      this.duration = duration;
    }

    public boolean isValid() { return valid; }
    public boolean isPositive() { return duration != null && !duration.isZero() && !duration.isNegative(); }
    public Period getDuration() { return duration; }
  }

  public static ParsedDuration parse(String durationStr) {
    if (durationStr == null || durationStr.isEmpty()) {
      return new ParsedDuration(false, null);
    }

    try {
      String unit = durationStr.replaceAll("[0-9]", "");
      String numberStr = durationStr.replaceAll("[^0-9]", "");

      if (numberStr.isEmpty() || unit.isEmpty()) {
        return new ParsedDuration(false, null);
      }

      int number = Integer.parseInt(numberStr);
      Period period = null;

      switch (unit.toLowerCase()) {
        case "d":
          period = Period.ofDays(number);
          break;
        case "m":
          period = Period.ofMonths(number);
          break;
        case "y":
          period = Period.ofYears(number);
          break;
        default:
          return new ParsedDuration(false, null);
      }

      return new ParsedDuration(true, period);
    } catch (NumberFormatException e) {
      return new ParsedDuration(false, null);
    }
  }
}