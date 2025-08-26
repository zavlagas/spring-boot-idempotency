-- heartbeat.lua: Atomic heartbeat extension of idempotency record TTL
-- Returns: 1 if extended, 0 if not in progress
-- Keys: 1 = key
-- Args: 1 = extendSeconds

local key = KEYS[1]
local extendSeconds = tonumber(ARGV[1])

-- Check if key exists and state is IN_PROGRESS
local currentState = redis.call('HGET', key, 'state')
if currentState == false or currentState ~= 'IN_PROGRESS' then
    return 0
end

-- Get current TTL
local currentTtl = redis.call('TTL', key)
if currentTtl == -1 then
    -- No TTL set, set it to extendSeconds
    redis.call('EXPIRE', key, extendSeconds)
elseif currentTtl > 0 then
    -- Extend current TTL
    redis.call('EXPIRE', key, currentTtl + extendSeconds)
end

return 1
