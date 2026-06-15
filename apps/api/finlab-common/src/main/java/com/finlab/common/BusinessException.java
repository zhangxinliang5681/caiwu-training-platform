package com.finlab.common;

/** 业务异常基类，携带错误码（见 ubiquitous-language / OpenAPI 错误码约定）。 */
public class BusinessException extends RuntimeException {
    private final String code;
    public BusinessException(String code, String message) { super(message); this.code = code; }
    public String getCode() { return code; }
}
