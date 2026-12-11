package com.remotegpa.common;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Application-layer NDJSON Response packet:
 * {"status": "SUCCESS|ERROR", "code": 200, "message": "...", "data": {...}}
 */
public class Response {

    private String status;
    private int code;
    private String message;
    private JsonElement data;

    public Response() {
    }

    public Response(String status, int code, String message, JsonElement data) {
        this.status = status;
        this.code = code;
        this.message = message;
        this.data = data != null ? data : new JsonObject();
    }

    public static Response success(int code, String message, JsonElement data) {
        return new Response(ProtocolConstants.STATUS_SUCCESS, code, message, data);
    }

    public static Response ok(String message, JsonElement data) {
        return success(ProtocolConstants.CODE_OK, message, data);
    }

    public static Response error(int code, String message) {
        return new Response(ProtocolConstants.STATUS_ERROR, code, message, new JsonObject());
    }

    public boolean isSuccess() {
        return ProtocolConstants.STATUS_SUCCESS.equalsIgnoreCase(status);
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public JsonElement getData() {
        return data;
    }

    public void setData(JsonElement data) {
        this.data = data;
    }
}
