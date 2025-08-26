# Spring Boot Idempotency

A comprehensive Spring Boot starter for implementing idempotency in REST APIs, providing automatic request deduplication, response caching, and safe storage with support for multiple backend storage options.

## What is Idempotency?

Idempotency ensures that multiple identical requests to an API endpoint produce the same result without side effects. This is crucial for:

- **Reliability**: Handling network failures and retries safely
- **Consistency**: Preventing duplicate resource creation or updates
- **User Experience**: Avoiding confusion from duplicate operations
- **Compliance**: Meeting financial and business process requirements

## Architecture Overview

The project follows a modular architecture with clear separation of concerns:

```
spring-boot-idempotency/
├── idempotency-spec/                    # Core interfaces and contracts
├── idempotency-core/                    # Core implementation and AOP logic
├── idempotency-backend-postgres/        # PostgreSQL backend implementation
├── idempotency-backend-redis/           # Redis backend implementation
├── spring-boot-idempotency-starter/     # Spring Boot auto-configuration               
```

### Module Responsibilities

- **`idempotency-spec`**: Pure Java interfaces defining the contract between core and backends
- **`idempotency-core`**: Core idempotency logic, AOP aspects, and servlet wrappers
- **`idempotency-backend-*`**: Backend-specific storage implementations
- **`spring-boot-idempency-starter`**: Spring Boot auto-configuration and bean wiring

## Key Features

### 🔒 Automatic Request Deduplication
- **Header-based key resolution**: Uses `Idempotency-Key` header (configurable)
- **Pattern-based scoping**: Combines HTTP method with Spring's best matching pattern
- **Request hashing**: SHA-256 hash of canonicalized request content

### 🚀 Smart Backend Selection
- **Auto-detection**: Automatically selects Redis or PostgreSQL based on available dependencies
- **Explicit configuration**: Override with `idempotency.backend=redis|postgres|auto`
- **Fallback handling**: Graceful degradation when preferred backend unavailable

### 🛡️ Safe Storage & Processing
- **Content canonicalization**: Normalizes JSON for consistent hashing
- **Header redaction**: Automatically removes sensitive headers (Authorization, Cookie, Set-Cookie)
- **Size limits**: Configurable body size limits with truncation support
- **TTL management**: Automatic cleanup of expired records

### ⚡ Performance Optimizations
- **Response caching**: Caches successful responses for replay
- **Lease management**: Heartbeat-based lease extension for long-running operations
- **Async cleanup**: Scheduled cleanup jobs for expired records

## Quick Start

### 1. Add Dependency

```xml
<dependency>
    <groupId>com.agileactors</groupId>
    <artifactId>spring-boot-idempotency-starter</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

### 2. Annotate Your Endpoints

```java
@RestController
public class UserController {
    
    @PostMapping("/users")
    @Idempotent(ttlSeconds = 3600) // 1 hour TTL
    public User createUser(@RequestBody CreateUserRequest request) {
        // Your business logic here
        return userService.createUser(request);
    }
}
```

### 3. Send Requests with Idempotency Key

```bash
curl -X POST /users \
  -H "Idempotency-Key: user-123-create" \
  -H "Content-Type: application/json" \
  -d '{"name": "John Doe", "email": "john@example.com"}'
```

## Configuration

### Basic Properties

```properties
# Idempotency header name
idempotency.header=Idempotency-Key

# TTL for idempotency records (seconds)
idempotency.ttlSeconds=86400

# Maximum request body size (bytes)
idempotency.maxBodyBytes=1048576

# Include request hash in storage
idempotency.includeRequestHash=true

# HTTP status for in-progress requests
idempotency.inProgressHttpStatus=425

# Heartbeat interval (seconds)
idempotency.leaseHeartbeatSeconds=15
```

### Backend Selection

```properties
# Auto-detect backend (default)
idempotency.backend=auto

# Or explicitly specify
idempotency.backend=redis
idempotency.backend=postgres
```

### Redis Configuration

```properties
idempotency.redis.host=localhost
idempotency.redis.port=6379
idempotency.redis.database=0
idempotency.redis.password=
idempotency.redis.timeout=2000
```

### PostgreSQL Configuration

```properties
idempotency.datasource.url=jdbc:postgresql://localhost:5432/idempotency
idempotency.datasource.username=postgres
idempotency.datasource.password=password
idempotency.datasource.driver-class-name=org.postgresql.Driver
```

## How It Works

### 1. Request Processing Flow

```
HTTP Request → CachingFilter → IdempotencyAspect → Backend Storage
     ↓              ↓              ↓              ↓
Wrap Request → Check Key → Try Acquire → Store/Retrieve
     ↓              ↓              ↓              ↓
Proceed/Replay ← Build Snapshot ← Complete ← Response
```

### 2. Key Resolution

The system generates a unique scope by combining:
- **HTTP Method** (GET, POST, PUT, DELETE)
- **Best Matching Pattern** (e.g., `/api/users/{id}`)
- **Idempotency Key** (from request header)

Example: `POST:/api/users/{id}:user-123-create`

### 3. Request Hashing

For payload validation, the system creates a SHA-256 hash of:
```
{method}\n{pattern}\n{contentType}\n{bodyBytes}
```

This ensures identical requests produce identical hashes regardless of formatting.

### 4. State Management

Each idempotency record goes through these states:

1. **IN_PROGRESS**: Initial state when request is being processed
2. **COMPLETED**: Final state with stored response
3. **EXPIRED**: Automatically cleaned up after TTL

### 5. Response Handling

- **First Request**: Proceeds normally, stores response
- **Duplicate Request**: Replays stored response with `Idempotent-Replayed: true` header
- **In-Progress Request**: Returns `425 Too Early` with `Retry-After` header

## Backend Implementations

### PostgreSQL Backend

- **Storage**: Dedicated table with proper indexing
- **Atomicity**: Uses PostgreSQL's `ON CONFLICT` and `UPDATE` for atomic operations
- **Schema**: Configurable schema and table names
- **Migration**: Automatic Flyway migration support

### Redis Backend

- **Storage**: Redis hash with TTL
- **Atomicity**: Lua scripts for atomic acquire/complete/heartbeat operations
- **Performance**: In-memory storage for high-throughput scenarios
- **Clustering**: Supports Redis Cluster and Sentinel

## Error Handling

The system provides clear error responses for various scenarios:

### 400 Bad Request
- **IDEMPOTENCY_KEY_MISSING**: Missing or empty idempotency key
- **IDEMPOTENCY_PAYLOAD_MISMATCH**: Request hash doesn't match stored hash

### 425 Too Early
- **IDEMPOTENCY_IN_PROGRESS**: Request is currently being processed
- Includes `Retry-After` header with suggested wait time

## Testing

### Unit Tests
- **Core Logic**: MockMvc tests for AOP aspects
- **Backend Operations**: Integration tests with Testcontainers
- **Configuration**: Property binding and validation tests

### Integration Tests
- **PostgreSQL**: Testcontainers with real database
- **Redis**: Testcontainers with real Redis instance
- **End-to-End**: Full request/response cycle testing

## Current Implementation Status

### ✅ Completed Features

1. **Core Infrastructure**
   - Maven multi-module project structure
   - Pure Java interfaces and contracts
   - Spring Boot auto-configuration

2. **Core Implementation**
   - `@Idempotent` annotation and AOP aspect
   - Request/response canonicalization and hashing
   - Servlet wrappers for content caching
   - Response snapshotting and replay

3. **Backend Implementations**
   - PostgreSQL backend with JDBC and Flyway
   - Redis backend with Lua scripts
   - Auto-backend selection logic

4. **Configuration & Validation**
   - Comprehensive configuration properties
   - Guard rails and validation
   - Error handling and HTTP status codes

5. **Testing**
   - Unit tests for all components
   - Integration tests with Testcontainers
   - MockMvc tests for web layer

### 🔄 In Progress

- Performance optimization and benchmarking
- Additional backend implementations (if needed)
- Enhanced monitoring and metrics

### 📋 Future Enhancements

- **Monitoring**: Metrics and health checks
- **Distributed Locking**: Support for clustered deployments
- **Custom Key Resolvers**: Flexible key generation strategies
- **Response Compression**: Efficient storage of large responses
- **Audit Logging**: Detailed operation tracking

## Development

### Prerequisites

- Java 21+
- Maven 3.8+
- Docker (for Testcontainers)

### Building

```bash
# Build all modules
./mvnw clean install

# Run tests
./mvnw test

# Build specific module
./mvnw -pl idempotency-core clean install
```

### Testing

```bash
# Run all tests
./mvnw test

# Run specific module tests
./mvnw -pl idempotency-core test

# Run specific test class
./mvnw -pl idempotency-core test -Dtest=IdempotencyAspectTest
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests for new functionality
5. Ensure all tests pass
6. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Support

For questions, issues, or contributions:
- Create an issue on GitHub
- Review the test suite for usage examples
- Check the configuration properties for customization options

---

**Note**: This is a development version (0.0.1-SNAPSHOT). The API may evolve before the first stable release.
