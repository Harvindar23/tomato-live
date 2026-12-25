package com.tomato.live.order;

import com.tomato.live.common.ApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class Menu {
    record Dish(String id, String name, int price) {}

    private static final List<Dish> DISHES = List.of(
            new Dish("paneer", "Paneer tikka bowl", 249),
            new Dish("biryani", "Vegetable biryani", 219),
            new Dish("dal", "Dal makhani with rice", 189),
            new Dish("lassi", "Mango lassi", 100));

    @GetMapping("/api/menu")
    List<Dish> menu() {
        return DISHES;
    }

    static void validate(OrderRequests.Create request) {
        var items = request.items();
        if (items == null || items.isEmpty() || request.address() == null || request.address().isBlank()) {
            throw invalid("Choose a dish and enter your delivery address.");
        }
        int total = 0;
        for (var entry : items.entrySet()) {
            var dish = DISHES.stream().filter(d -> d.id().equals(entry.getKey())).findFirst()
                    .orElseThrow(() -> invalid("This dish is unavailable."));
            total += dish.price() * entry.getValue();
        }
        if (request.total().compareTo(BigDecimal.valueOf(total)) != 0) {
            throw invalid("The price has changed. Refresh the menu and try again.");
        }
    }

    static String summary(Map<String, Integer> items) {
        if (items == null) return null;
        return DISHES.stream().filter(d -> items.containsKey(d.id()))
                .map(d -> items.get(d.id()) + " × " + d.name()).collect(Collectors.joining(", "));
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CART", message);
    }
}
