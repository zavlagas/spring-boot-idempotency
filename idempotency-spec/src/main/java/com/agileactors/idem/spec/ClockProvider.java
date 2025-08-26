package com.agileactors.idem.spec;

import java.time.Clock;

/**
 * Provider for a clock instance used for timestamp operations.
 * 
 * <p>The clock provider supplies a consistent time source for the
 * idempotency framework. This allows for:
 * <ul>
 *   <li>Deterministic timestamp generation</li>
 *   <li>Testable time-dependent behavior</li>
 *   <li>Consistent time handling across the application</li>
 *   <li>Flexibility in time source selection</li>
 * </ul></p>
 * 
 * <p>In production, this typically provides the system clock.
 * In testing, it can provide a fixed or controllable clock for
 * deterministic test execution.</p>
 */
public interface ClockProvider {

    /**
     * Returns the clock instance to use for timestamp operations.
     * 
     * <p>The returned clock should be:
     * <ul>
     *   <li>Thread-safe - safe for concurrent access</li>
     *   <li>Consistent - provides stable time progression</li>
     *   <li>Appropriate - suitable for the current environment</li>
     * </ul></p>
     * 
     * <p>Common clock implementations:
     * <ul>
     *   <li>System clock - for production use</li>
     *   <li>Fixed clock - for testing with known timestamps</li>
     *   <li>Offset clock - for testing with time offsets</li>
     *   <li>Tick clock - for testing with controlled time increments</li>
     * </ul></p>
     * 
     * @return the clock instance to use
     */
    Clock clock();
}
