package com.agileactors.idem.core;

import com.agileactors.idem.spec.*;
import com.agileactors.idem.spec.AcquireResult;
import com.agileactors.idem.spec.IdempotencyBackend;
import com.agileactors.idem.spec.StoredRecord;
import com.agileactors.idem.spec.StoredSnapshot;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Spring AOP aspect that provides idempotency functionality for methods annotated with {@link Idempotent}.
 * This aspect intercepts method calls, manages idempotency keys, and handles request deduplication.
 */
@Aspect
@Order(100) // High priority to run early in the chain
public class IdempotencyAspect {

    private final IdempotencyBackend backend;
    private final IdempotencyProperties properties;
    private final CanonicalRequestExtractor canonicalRequestExtractor;
    private final RequestHasher requestHasher;
    private final ResponseSnapshotter responseSnapshotter;
    private final ClockProvider clockProvider;
    private final ScheduledExecutorService heartbeatExecutor;

    public IdempotencyAspect(
            IdempotencyBackend backend,
            IdempotencyProperties properties,
            CanonicalRequestExtractor canonicalRequestExtractor,
            RequestHasher requestHasher,
            ResponseSnapshotter responseSnapshotter,
            ClockProvider clockProvider,
            ScheduledExecutorService heartbeatExecutor) {
        this.backend = backend;
        this.properties = properties;
        this.canonicalRequestExtractor = canonicalRequestExtractor;
        this.requestHasher = requestHasher;
        this.responseSnapshotter = responseSnapshotter;
        this.clockProvider = clockProvider;
        this.heartbeatExecutor = heartbeatExecutor;
    }

    /**
     * Pointcut that matches methods annotated with {@link Idempotent} on classes with {@link RequestMapping}.
     */
    @Pointcut("@annotation(com.agileactors.idem.core.Idempotent) && " +
              "(@within(org.springframework.web.bind.annotation.RequestMapping) || " +
              "@within(org.springframework.web.bind.annotation.RestController))")
    public void idempotentMethod() {}

    /**
     * Around advice that provides idempotency functionality.
     * 
     * @param joinPoint the method execution join point
     * @return the method result or a replayed response
     * @throws Throwable if an error occurs during execution
     */
    @Around("idempotentMethod()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            // Not in a web request context, proceed normally
            return joinPoint.proceed();
        }

        HttpServletRequest request = attributes.getRequest();
        HttpServletResponse response = attributes.getResponse();
        
        if (request == null || response == null) {
            return joinPoint.proceed();
        }

        // Get the @Idempotent annotation from the method
        Idempotent idempotent = getMethodAnnotation(joinPoint);
        if (idempotent == null) {
            return joinPoint.proceed();
        }

        try {
            return processIdempotentRequest(joinPoint, request, response, idempotent);
        } catch (Exception e) {
            // Log the error and rethrow
            throw e;
        }
    }

    private Object processIdempotentRequest(
            ProceedingJoinPoint joinPoint,
            HttpServletRequest request,
            HttpServletResponse response,
            Idempotent idempotent) throws Throwable {

        // Resolve the idempotency key from the request header
        String key = resolveKey(request, idempotent.header());
        if (key == null || key.trim().isEmpty()) {
            throw new IdempotencyKeyMissingException(
                "Missing required idempotency key in header: " + idempotent.header());
        }

        // Resolve the scope (METHOD + bestMatchingPattern)
        String scope = resolveScope(request);

        // Compute request hash if required
        String requestHash = null;
        if (idempotent.includeRequestHash()) {
            requestHash = computeRequestHash(request);
        }

        // Try to acquire the idempotency lock
        Duration ttl = Duration.ofSeconds(idempotent.ttlSeconds());
        AcquireResult acquireResult = backend.tryAcquire(scope, key, ttl, requestHash);

        if (acquireResult.acquired()) {
            // Successfully acquired, proceed with method execution
            return executeWithHeartbeat(joinPoint, request, response, scope, key, ttl);
        } else {
            // Not acquired, handle existing record
            StoredRecord existingRecord = acquireResult.existing();
            if (existingRecord != null) {
                return handleExistingRecord(existingRecord, request, response, requestHash, idempotent);
            }
            // No existing record, proceed normally
            return joinPoint.proceed();
        }
    }

    String resolveKey(HttpServletRequest request, String headerName) {
        return request.getHeader(headerName);
    }

    String resolveScope(HttpServletRequest request) {
        String bestMatchingPattern = (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (bestMatchingPattern == null) {
            bestMatchingPattern = request.getRequestURI();
        }
        return "METHOD:" + bestMatchingPattern;
    }

    String computeRequestHash(HttpServletRequest request) {
        try {
            byte[] canonicalBody = canonicalRequestExtractor.canonicalBody(request, 
                request.getInputStream().readAllBytes());
            return requestHasher.hash(request, canonicalBody);
        } catch (Exception e) {
            // If we can't compute the hash, return null to indicate no hash comparison
            return null;
        }
    }

    private Object executeWithHeartbeat(
            ProceedingJoinPoint joinPoint,
            HttpServletRequest request,
            HttpServletResponse response,
            String scope,
            String key,
            Duration ttl) throws Throwable {

        ScheduledFuture<?> heartbeatTask = null;
        try {
            // Start heartbeat task
            heartbeatTask = startHeartbeat(scope, key);

            // Execute the method
            Object result = joinPoint.proceed();

            // Capture response snapshot and complete
            StoredSnapshot snapshot = responseSnapshotter.snapshot(response);
            backend.complete(scope, key, snapshot);

            return result;
        } finally {
            // Cancel heartbeat
            if (heartbeatTask != null) {
                heartbeatTask.cancel(false);
            }
        }
    }

    ScheduledFuture<?> startHeartbeat(String scope, String key) {
        if (properties.getLeaseHeartbeatSeconds() <= 0) {
            return null;
        }

        return heartbeatExecutor.scheduleAtFixedRate(
            () -> {
                try {
                    backend.heartbeat(scope, key, Duration.ofSeconds(properties.getLeaseHeartbeatSeconds()));
                } catch (Exception e) {
                    // Log heartbeat failure but don't throw
                }
            },
            properties.getLeaseHeartbeatSeconds(),
            properties.getLeaseHeartbeatSeconds(),
            TimeUnit.SECONDS
        );
    }

    private Object handleExistingRecord(
            StoredRecord record,
            HttpServletRequest request,
            HttpServletResponse response,
            String requestHash,
            Idempotent idempotent) throws Throwable {

        if (record.state() == StoredRecord.State.IN_PROGRESS) {
            // Request is still in progress, throw exception with retry-after
            throw createInProgressException(record);
        } else if (record.state() == StoredRecord.State.COMPLETED) {
            // Request completed, check for payload mismatch or replay
            return handleCompletedRecord(record, request, response, requestHash, idempotent);
        }

        // Unknown state, proceed normally
        return null;
    }

    IdempotencyInProgressException createInProgressException(StoredRecord record) {
        long retryAfterSeconds = properties.getInProgressRetryAfterSeconds();
        if (retryAfterSeconds <= 0) {
            // Calculate remaining TTL
            Clock clock = clockProvider.clock();
            Instant now = clock.instant();
            if (record.expiresAt() != null && record.expiresAt().isAfter(now)) {
                retryAfterSeconds = Duration.between(now, record.expiresAt()).getSeconds();
            } else {
                retryAfterSeconds = properties.getTtlSeconds();
            }
        }

        // Add jitter
        long jitterSeconds = properties.getInProgressRetryJitterSeconds();
        if (jitterSeconds > 0) {
            retryAfterSeconds += (long) (Math.random() * jitterSeconds);
        }

        return new IdempotencyInProgressException("Request already in progress", (int) retryAfterSeconds);
    }

    private Object handleCompletedRecord(
            StoredRecord record,
            HttpServletRequest request,
            HttpServletResponse response,
            String requestHash,
            Idempotent idempotent) throws Exception {

        // Check for payload mismatch if request hash comparison is enabled
        if (idempotent.includeRequestHash() && requestHash != null && 
            record.requestHash() != null && !requestHash.equals(record.requestHash())) {
            throw new IdempotencyPayloadMismatchException(
                "Request payload does not match previous request with same idempotency key");
        }

        // Replay the stored response
        replayStoredResponse(record, response);
        return null; // Short-circuit, don't proceed to controller
    }

    void replayStoredResponse(StoredRecord record, HttpServletResponse response) throws Exception {
        // Set status
        if (record.status() != null) {
            response.setStatus(record.status());
        }

        // Set headers
        if (record.headersJson() != null && !record.headersJson().isEmpty()) {
            // Parse headers from JSON and set them
            // This is a simplified implementation - in practice, you'd use SnapshotSerializer
            // For now, we'll set the basic headers we know about
            if (record.contentType() != null) {
                response.setContentType(record.contentType());
            }
        }

        // Set idempotent-replayed header
        response.setHeader("Idempotent-Replayed", "true");

        // Set body truncated header if applicable
        if (record.bodyTruncated() != null && record.bodyTruncated()) {
            response.setHeader("X-Idempotency-Body-Truncated", "true");
        }

        // Write body if available
        Optional<byte[]> bodyBytes = record.bodyBytes();
        if (bodyBytes.isPresent()) {
            byte[] bytes = bodyBytes.get();
            if (bytes.length > 0) {
                response.getOutputStream().write(bytes);
            }
        }
    }

    private Idempotent getMethodAnnotation(ProceedingJoinPoint joinPoint) {
        try {
            // Get the method signature
            org.aspectj.lang.Signature signature = joinPoint.getSignature();
            if (signature instanceof org.aspectj.lang.reflect.MethodSignature) {
                org.aspectj.lang.reflect.MethodSignature methodSignature = (org.aspectj.lang.reflect.MethodSignature) signature;
                java.lang.reflect.Method method = methodSignature.getMethod();
                
                // Check for @Idempotent annotation
                Idempotent annotation = method.getAnnotation(Idempotent.class);
                if (annotation != null) {
                    return annotation;
                }
                
                // Check if the method is in a class with @RequestMapping
                Class<?> declaringClass = method.getDeclaringClass();
                if (declaringClass.isAnnotationPresent(RequestMapping.class) || 
                    declaringClass.isAnnotationPresent(RestController.class)) {
                    return annotation;
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
