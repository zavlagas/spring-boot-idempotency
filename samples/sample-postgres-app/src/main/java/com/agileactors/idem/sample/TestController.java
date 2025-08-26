package com.agileactors.idem.sample;

import com.agileactors.idem.core.Idempotent;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Test controller to verify idempotency functionality.
 * This will fail at runtime when the aspect tries to use the backend.
 */
@RestController
@RequestMapping("/api/test")
public class TestController {

    @PostMapping("/idempotent")
    @Idempotent
    public Map<String, String> testIdempotent(@RequestBody Map<String, Object> request) {
        return Map.of(
            "message", "Hello " + request.get("name"),
            "timestamp", String.valueOf(System.currentTimeMillis())
        );
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
