package org.exalt.gateway.auth;

public record UserRecord(Long id, String username, String passwordHash, String role) {}
