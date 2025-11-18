package uk.co.fleeblewidget.rpp.models;

public class OperationResult<T> {
  private boolean success;
  private T data;
  private String error;

  private OperationResult(boolean success, T data, String error) {
    this.success = success;
    this.data = data;
    this.error = error;
  }

  public static <T> OperationResult<T> success(T data) {
    return new OperationResult<>(true, data, null);
  }

  public static <T> OperationResult<T> failure(String error) {
    return new OperationResult<>(false, null, error);
  }

  public boolean isSuccess() { return success; }
  public T getData() { return data; }
  public String getError() { return error; }
}
