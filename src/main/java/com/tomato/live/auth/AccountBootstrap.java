package com.tomato.live.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class AccountBootstrap implements ApplicationRunner {
    private final AccountRepository repository;
    private final AccountService accounts;
    private final String adminUsername;
    private final String adminPassword;
    private final boolean demoEnabled;

    AccountBootstrap(AccountService accounts, AccountRepository repository,
                      @Value("${TOMATO_ADMIN_USERNAME:}") String adminUsername,
                     @Value("${TOMATO_ADMIN_PASSWORD:}") String adminPassword,
                     @Value("${tomato.workspace.demo-accounts:false}") boolean demoEnabled) {
        this.accounts = accounts;
        this.repository = repository;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.demoEnabled = demoEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!adminUsername.isBlank() || !adminPassword.isBlank()) {
            if (!adminUsername.matches("[A-Za-z0-9][A-Za-z0-9._-]{2,63}") || adminPassword.isBlank()) {
                throw new IllegalArgumentException("Configure both a valid TOMATO_ADMIN_USERNAME and a TOMATO_ADMIN_PASSWORD.");
            }
            accounts.seed(adminUsername, "Workspace admin", adminPassword, ActorRole.ADMIN, ActorRealm.WORKSPACE,
                    null, null, null);
        }
        if (demoEnabled) {
            seedDemoAccounts();
            repository.seedMenus();
        }
    }

    private void seedDemoAccounts() {
        String password = "TomatoDemo2026!";
        accounts.seed("demo-customer", "Demo Customer", password, ActorRole.CUSTOMER, ActorRealm.DEMO, null, null, null);
        accounts.seed("demo-restaurant", "Demo Kitchen", password, ActorRole.RESTAURANT, ActorRealm.DEMO, null,
                28.6139, 77.209);
        accounts.seed("demo-pizza", "Slice House", password, ActorRole.RESTAURANT, ActorRealm.DEMO, null,
                28.621, 77.214);
        accounts.seed("demo-dosa", "Bengaluru Tiffin House", password, ActorRole.RESTAURANT, ActorRealm.DEMO, null,
                12.899, 77.611);
        accounts.seed("demo-rider", "Demo Rider", password, ActorRole.RIDER, ActorRealm.DEMO, 2, null, null);
    }
}
