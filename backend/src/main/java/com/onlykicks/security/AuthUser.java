package com.onlykicks.security;

import com.onlykicks.user.Role;

// Prijavljeni korisnik, procitan iz JWT-a (bez upita u bazu)
public record AuthUser(long id, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
