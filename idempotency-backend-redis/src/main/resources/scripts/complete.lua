-- complete.lua: Atomic completion of idempotency record
-- Returns: 1 if completed, 0 if not in progress
-- Keys: 1 = key
-- Args: 1 = state, 2 = status, 3 = headersJson, 4 = body, 5 = bodyTruncated, 6 = contentType, 7 = retentionSeconds

local key = KEYS[1]
local newState = ARGV[1]
local status = ARGV[2]
local headersJson = ARGV[3]
local body = ARGV[4]
local bodyTruncated = ARGV[5]
local contentType = ARGV[6]
local retentionSeconds = tonumber(ARGV[7])

-- Check if key exists and state is IN_PROGRESS
local currentState = redis.call('HGET', key, 'state')
if currentState == false or currentState ~= 'IN_PROGRESS' then
    return 0
end

-- Update hash with completion fields
redis.call('HSET', key,
    'state', newState,
    'status', status,
    'headersJson', headersJson,
    'body', body,
    'bodyTruncated', bodyTruncated,
    'contentType', contentType
)

-- Increment version
redis.call('HINCRBY', key, 'version', 1)

-- Set TTL for retention period
redis.call('EXPIRE', key, retentionSeconds)

return 1
