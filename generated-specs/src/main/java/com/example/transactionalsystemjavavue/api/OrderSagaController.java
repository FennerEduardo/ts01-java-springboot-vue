package com.example.transactionalsystemjavavue.api;

import com.example.transactionalsystemjavavue.auth.JwtTenantFilter;
import com.example.transactionalsystemjavavue.runtime.CommandService;
import com.example.transactionalsystemjavavue.runtime.Contracts;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** POST /api/v1/order-saga/{id}/{command} (create_order); GET /api/v1/order-saga[/{id}]. Errors: ContractExceptionHandlers. */
// ghk:implements OrderSaga
@RestController
@RequestMapping("/api/v1/order-saga")
public class OrderSagaController {
    private static final Map<String, HttpStatus> STATUS = Map.of("created", HttpStatus.ACCEPTED, "replayed", HttpStatus.OK, "in-progress", HttpStatus.CONFLICT);
    private final CommandService commands;

    public OrderSagaController(CommandService commands) {
        this.commands = commands;
    }

    @PostMapping("/{id}/{command}")
    public ResponseEntity<?> handle(
        @PathVariable("id") String id,
        @PathVariable("command") String command,
        @RequestBody(required = false) Map<String, Object> payload,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
        @RequestHeader(value = "traceparent", required = false) String traceparent,
        @RequestAttribute(JwtTenantFilter.TENANT_ATTRIBUTE) String tenantId,
        @RequestAttribute(JwtTenantFilter.CALLER_ATTRIBUTE) Contracts.Caller caller,
        HttpServletRequest request
    ) throws SQLException {
        CommandService.Result result = commands.handle(new CommandService.Request(tenantId, id, command, payload == null ? Map.of() : payload, idempotencyKey, traceparent, "OrderSaga", caller));
        // RFC 9457: a request still in progress is a problem, not a command result.
        if ("in-progress".equals(result.status()) && Problems.problem()) {
            return ContractExceptionHandlers.problem(request, 409, "A request with this Idempotency-Key is still in progress", "IDEMPOTENCY_IN_PROGRESS", null);
        }
        return ResponseEntity.status(STATUS.getOrDefault(result.status(), HttpStatus.OK)).body(result);
    }

    /** The tenant's Procesamiento de Saga para Creación de Pedidos en Java Spring Boot aggregates (?field=value&page=&size=: the List queries of the feature). */
    @GetMapping
    public ResponseEntity<?> list(
        @RequestParam Map<String, String> query,
        @RequestAttribute(JwtTenantFilter.TENANT_ATTRIBUTE) String tenantId,
        @RequestAttribute(JwtTenantFilter.CALLER_ATTRIBUTE) Contracts.Caller caller,
        @RequestAttribute(JwtTenantFilter.ANONYMOUS_ATTRIBUTE) Boolean anonymous,
        HttpServletRequest request
    ) throws SQLException {
        if (anonymous && !false) return unauthorized(request);
        Map<String, String> filters = new HashMap<>();
        query.forEach((k, v) -> { if (!k.equals("page") && !k.equals("size") && v != null && !v.isEmpty()) filters.put(k, v); });
        return ResponseEntity.ok(commands.list(tenantId, "OrderSaga", filters, parse(query.get("page"), 1), parse(query.get("size"), 20), caller));
    }

    /** One Procesamiento de Saga para Creación de Pedidos en Java Spring Boot (the Get query of the feature). */
    @GetMapping("/{id}")
    public ResponseEntity<?> get(
        @PathVariable("id") String id,
        @RequestAttribute(JwtTenantFilter.TENANT_ATTRIBUTE) String tenantId,
        @RequestAttribute(JwtTenantFilter.CALLER_ATTRIBUTE) Contracts.Caller caller,
        @RequestAttribute(JwtTenantFilter.ANONYMOUS_ATTRIBUTE) Boolean anonymous,
        HttpServletRequest request
    ) throws SQLException {
        if (anonymous && !false) return unauthorized(request);
        return commands.get(tenantId, "OrderSaga", id, caller)
            .<ResponseEntity<?>>map(ResponseEntity::ok)
            .orElseGet(() -> ContractExceptionHandlers.problem(request, 404, "OrderSaga " + id + " was not found", "NOT_FOUND", null));
    }

    private static ResponseEntity<?> unauthorized(HttpServletRequest request) {
        return ContractExceptionHandlers.problem(request, 401, "A valid bearer token with a tenant is required", "UNAUTHENTICATED", null);
    }

    private static int parse(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
