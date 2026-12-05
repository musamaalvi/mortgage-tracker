package com.mortgagetracker.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** The users who can log in, from {@code app.users} in application.yml (credentials come from .env). */
@ConfigurationProperties("app")
public record AppUsers(List<User> users) {

    public record User(String username, String password, Role role) {}
}
