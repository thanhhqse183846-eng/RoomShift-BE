package edu.roomshift.api.security;

import edu.roomshift.api.domain.Role;

public record AuthenticatedUser(String id, String name, String email, Role role) {}
