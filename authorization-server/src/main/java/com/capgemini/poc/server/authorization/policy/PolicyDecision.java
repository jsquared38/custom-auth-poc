package com.capgemini.poc.server.authorization.policy;

import java.util.Map;

/**
 * Represents a policy decision from OPA
 */
public class PolicyDecision {
    private final boolean allowed;
    private final String reason;
    private final Map<String, Object> metadata;

    public PolicyDecision(boolean allowed, String reason) {
        this(allowed, reason, Map.of());
    }

    public PolicyDecision(boolean allowed, String reason, Map<String, Object> metadata) {
        this.allowed = allowed;
        this.reason = reason;
        this.metadata = metadata;
    }

    public boolean isAllowed() {
        return allowed;
    }

    public String getReason() {
        return reason;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return "PolicyDecision{" +
                "allowed=" + allowed +
                ", reason='" + reason + '\'' +
                ", metadata=" + metadata +
                '}';
    }
}
