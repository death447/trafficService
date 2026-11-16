package com.example.backend.exception;

/**
 * 钉钉 userid 尚未绑定本系统账号；Controller 映射为业务码 40401。
 */
public class DingTalkNotBoundException extends RuntimeException {

    public DingTalkNotBoundException(String message) {
        super(message);
    }
}
