package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/restaurants/{restaurant}/menu")
class MenuController {
    private final Menu menu;

    MenuController(Menu menu) {
        this.menu = menu;
    }

    @GetMapping
    List<Menu.Dish> list(@PathVariable UUID restaurant, JwtAuthenticationToken token) {
        return menu.list(ActorIdentity.from(token), restaurant);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void add(@PathVariable UUID restaurant, @Valid @RequestBody Menu.Input dish, JwtAuthenticationToken token) {
        menu.save(ActorIdentity.from(token), restaurant, null, dish);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(@PathVariable UUID restaurant, @PathVariable String id, @Valid @RequestBody Menu.Input dish,
              JwtAuthenticationToken token) {
        menu.save(ActorIdentity.from(token), restaurant, id, dish);
    }
}
