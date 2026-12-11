package com.remotegpa.common;

/**
 * Shared network and application-layer protocol constants for Client and Server.
 */
public final class ProtocolConstants {

    private ProtocolConstants() {
    }

    // Network defaults
    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 8888;
    public static final int SOCKET_TIMEOUT_MS = 30_000;
    public static final int DEFAULT_THREAD_POOL_SIZE = 16;

    // Protocol actions (7 commands)
    public static final String ACTION_REGISTER = "REGISTER";
    public static final String ACTION_LOGIN = "LOGIN";
    public static final String ACTION_CALC_GPA = "CALC_GPA";
    public static final String ACTION_SAVE_RECORD = "SAVE_RECORD";
    public static final String ACTION_GET_TRANSCRIPT = "GET_TRANSCRIPT";
    public static final String ACTION_SIMULATE_TARGET = "SIMULATE_TARGET";
    public static final String ACTION_EXPORT_CSV = "EXPORT_CSV";

    // Response statuses
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_ERROR = "ERROR";

    // Response codes
    public static final int CODE_OK = 200;
    public static final int CODE_CREATED = 201;
    public static final int CODE_BAD_REQUEST = 400;
    public static final int CODE_UNAUTHORIZED = 401;
    public static final int CODE_NOT_FOUND = 404;
    public static final int CODE_CONFLICT = 409;
    public static final int CODE_INTERNAL_ERROR = 500;
}
