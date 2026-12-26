package com.tomato.live.auth;

import com.tomato.live.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountService {
    private final DeliveryArea area;
    private final AccountRepository accounts;
    private final ActorRepository actors;
    private final JwtTokens tokens;
    private final PasswordEncoder passwords;
    private final String unknownAccountHash;
    private final boolean mockPayments;
    private final boolean demoEnabled;

    AccountService(DeliveryArea area, AccountRepository accounts, ActorRepository actors, JwtTokens tokens, PasswordEncoder passwords,
                   @Value("${tomato.workspace.mock-payments:false}") boolean mockPayments,
                   @Value("${tomato.workspace.demo-accounts:false}") boolean demoEnabled) {
        this.area = area;
        this.accounts = accounts;
        this.actors = actors;
        this.tokens = tokens;
        this.passwords = passwords;
        this.unknownAccountHash = passwords.encode(UUID.randomUUID().toString());
        this.mockPayments = mockPayments;
        this.demoEnabled = demoEnabled;
    }

    Session login(AccountRequests.Login request) {
        var credential = accounts.credential(normalize(request.username()))
                .filter(account -> demoEnabled || account.realm() != ActorRealm.DEMO);
        String hash = credential.map(AccountRepository.Credential::passwordHash).orElse(unknownAccountHash);
        if (!validPasswordSize(request.password()) || !passwords.matches(request.password(), hash) || credential.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Username or password is incorrect.");
        }
        var account = credential.get();
        return new Session(account.id(), account.displayName(), account.role(),
                tokens.issue(account.id(), account.role(), account.realm()),
                mockPayments, account.realm() == ActorRealm.DEMO);
    }

    @Transactional
    public Created register(AccountRequests.Registration request) {
        return create(request.username(), request.name(), request.password(), ActorRole.CUSTOMER,
                ActorRealm.WORKSPACE, null, null, null);
    }

    @Transactional
    public Created createStaff(ActorIdentity admin, AccountRequests.Staff request) {
        ActorRealm realm = actors.realm(admin.id()).orElseThrow(AccountService::forbidden);
        if (admin.role() != ActorRole.ADMIN || realm != ActorRealm.WORKSPACE) {
            throw forbidden();
        }
        if (request.role() == ActorRole.RIDER && request.capacity() != null) {
            return create(request.username(), request.name(), request.password(), request.role(), realm,
                    request.capacity(), null, null);
        }
        if (request.role() == ActorRole.RESTAURANT && request.lat() != null && request.lng() != null) {
            return create(request.username(), request.name(), request.password(), request.role(), realm,
                    null, request.lat(), request.lng());
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STAFF",
                "Provide a restaurant with pickup coordinates or a rider with capacity.");
    }

    List<AccountRepository.Restaurant> nearby(ActorIdentity customer, AccountRequests.Destination point) {
        if (customer.role() != ActorRole.CUSTOMER) {
            throw forbidden();
        }
        return area.nearby(customer.id(), point.lat(), point.lng());
    }

    List<AccountRepository.Restaurant> restaurants(ActorIdentity customer) {
        if (customer.role() != ActorRole.CUSTOMER) {
            throw forbidden();
        }
        return accounts.restaurants(actors.realm(customer.id()).orElseThrow(AccountService::forbidden));
    }

    @Transactional
    public void seed(String username, String name, String password, ActorRole role, ActorRealm realm,
                     Integer capacity, Double lat, Double lng) {
        var existing = accounts.credential(normalize(username));
        if (existing.isPresent()) {
            if (existing.get().role() != role || existing.get().realm() != realm) {
                throw new IllegalStateException("A configured account name is already in use by a different role or environment.");
            }
            return;
        }
        create(username, name, password, role, realm, capacity, lat, lng);
    }

    private Created create(String username, String name, String password, ActorRole role, ActorRealm realm,
                           Integer capacity, Double lat, Double lng) {
        if (realm != ActorRealm.DEMO && normalize(username).startsWith("demo-")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USERNAME", "The demo- prefix is reserved for test accounts.");
        }
        if (password.length() < 12 || !validPasswordSize(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Use at least 12 characters and at most 72 UTF-8 bytes.");
        }
        UUID id = UUID.randomUUID();
        actors.insert(id, role, capacity, lat, lng, realm);
        if (!accounts.insert(id, normalize(username), name.trim(), passwords.encode(password))) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "That username is already in use.");
        }
        return new Created(id, role);
    }

    private boolean validPasswordSize(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This account cannot perform that action.");
    }

    record Session(UUID id, String name, ActorRole role, String token, boolean mockPayments, boolean demo) {
    }

    record Created(UUID id, ActorRole role) {
    }
}
