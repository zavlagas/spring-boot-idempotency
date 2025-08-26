-- acquire.lua: Atomic acquisition of idempotency record
-- Returns: 1 if acquired, 0 if already exists
-- Keys: 1 = key
-- Args: 1 = state, 2 = requestHash, 3 = createdAt, 4 = expiresAt, 5 = ttlSeconds

local key = KEYS[1]
local state = ARGV[1]
local requestHash = ARGV[2]
local createdAt = ARGV[3]
local expiresAt = ARGV[4]
local ttlSeconds = tonumber(ARGV[5])

-- Check if key exists
if redis.call('EXISTS', key) == 1 then
    return 0
end

-- Create hash with all fields
redis.call('HSET', key, 
    'state', state,
    'requestHash', requestHash,
    'createdAt', createdAt,
    'expiresAt', expiresAt,
    'version', '0'
)

-- Set TTL
redis.call('EXPIRE', key, ttlSeconds)

return 1
