package net;

import java.io.Serializable;

public class Request implements Serializable {
    private static final long serialVersionUID = 1L;
    private String action; // e.g., "REGISTER", "LOGIN", "ADD_RECIPE", "GET_ALL", "SEARCH", "RATE"
    private Object payload;

    public Request(String action, Object payload) {
        this.action = action;
        this.payload = payload;
    }
    public String getAction() { return action; }
    public Object getPayload() { return payload; }
}
