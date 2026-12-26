package com.tomato.live.auth;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AccountController {
    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/api/auth/login")
    AccountService.Session login(@Valid @RequestBody AccountRequests.Login request) {
        return accounts.login(request);
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    AccountService.Created register(@Valid @RequestBody AccountRequests.Registration request) {
        return accounts.register(request);
    }

    @PostMapping("/api/admin/staff")
    @ResponseStatus(HttpStatus.CREATED)
    AccountService.Created createStaff(JwtAuthenticationToken token, @Valid @RequestBody AccountRequests.Staff request) {
        return accounts.createStaff(ActorIdentity.from(token), request);
    }

    @PostMapping("/api/restaurants/nearby")
    List<AccountRepository.Restaurant> nearby(JwtAuthenticationToken token,
                                              @Valid @RequestBody AccountRequests.Destination destination) {
        return accounts.nearby(ActorIdentity.from(token), destination);
    }

    @GetMapping("/api/restaurants")
    List<AccountRepository.Restaurant> restaurants(JwtAuthenticationToken token) {
        return accounts.restaurants(ActorIdentity.from(token));
    }
}
