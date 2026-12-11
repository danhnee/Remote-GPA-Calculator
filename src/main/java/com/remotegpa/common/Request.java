package com.remotegpa.common;

import com.google.gson.JsonObject;

/**
 * Application-layer NDJSON Request packet:
 * {"action": "COMMAND_NAME", "token": "session_token", "payload": {...}}
 */
public class Request {

    private String action;
    private String token;
    private JsonObject payload;

    public Request() {
    }

    public Request(String action, String token, JsonObject payload) {
        this.action = action;
        this.token = token;
        this.payload = payload != null ? payload : new JsonObject();
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public JsonObject getPayload() {
        return payload;
    }

    public void setPayload(JsonObject payload) {
        this.payload = payload;
    }
}
