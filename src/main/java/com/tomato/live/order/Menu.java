package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.ActorRepository;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class Menu {
    record Dish(String id, String name, int price, boolean available) {}
    record Input(@NotBlank @Size(max = 80) String name, @Min(1) @Max(100000) int price,
                 @NotNull Boolean available) {}

    private final MenuRepository menus;
    private final ActorRepository actors;

    Menu(MenuRepository menus, ActorRepository actors) {
        this.menus = menus;
        this.actors = actors;
    }

    List<Dish> list(ActorIdentity actor, UUID restaurant) {
        boolean owner = actor.role() == ActorRole.RESTAURANT && actor.id().equals(restaurant);
        if (!owner && !(actor.role() == ActorRole.CUSTOMER && actors.isRestaurantFor(restaurant, actor.id()))) {
            throw forbidden();
        }
        return menus.list(restaurant, owner, false);
    }

    void save(ActorIdentity actor, UUID restaurant, String id, Input input) {
        if (actor.role() != ActorRole.RESTAURANT || !actor.id().equals(restaurant)) {
            throw forbidden();
        }
        try {
            if (id == null) {
                menus.add(restaurant, UUID.randomUUID().toString(), input);
            } else if (!menus.update(restaurant, id, input)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "DISH_NOT_FOUND", "Dish not found.");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_DISH", "This dish already exists.");
        }
    }

    String ticket(OrderRequests.Create request) {
        var items = request.items();
        if (items == null || items.isEmpty() || request.address() == null || request.address().isBlank()) {
            throw invalid("Choose a dish and enter your delivery address.");
        }
        var dishes = menus.list(request.restaurantId(), false, true).stream()
                .filter(dish -> items.containsKey(dish.id())).toList();
        if (dishes.size() != items.size()) {
            throw invalid("A dish is unavailable. Refresh the menu and try again.");
        }
        int total = dishes.stream().mapToInt(dish -> dish.price() * items.get(dish.id())).sum();
        if (request.total().compareTo(BigDecimal.valueOf(total)) != 0) {
            throw invalid("The price has changed. Refresh the menu and try again.");
        }
        return dishes.stream().map(dish -> items.get(dish.id()) + " × " + dish.name())
                .collect(Collectors.joining(", "));
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot access this menu.");
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CART", message);
    }
}
