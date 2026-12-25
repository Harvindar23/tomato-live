package com.tomato.live.common;

import java.util.Map;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ServiceController {
    @GetMapping(value = "/", produces = "application/json")
    Map<String, String> serviceInfo() {
        return Map.of("service", "Tomato Live", "app", "/app/", "demo", "/demo/", "docs", "/docs", "health", "/actuator/health");
    }

    @GetMapping(value = "/", produces = "text/html")
    ModelAndView home() {
        return new ModelAndView("redirect:/app/");
    }

    @GetMapping({"/demo", "/demo/", "/app", "/app/"})
    ModelAndView demo() {
        return new ModelAndView("forward:/demo/index.html");
    }
}
