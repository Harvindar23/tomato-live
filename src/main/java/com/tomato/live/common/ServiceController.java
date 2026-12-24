package com.tomato.live.common;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ServiceController {
    @GetMapping("/")
    Map<String, String> serviceInfo() {
        return Map.of("service", "Tomato Live", "docs", "/docs", "health", "/actuator/health");
    }
}
