package com.tomato.live.common;

public record ApiError(int status, String code, String message) {
}
