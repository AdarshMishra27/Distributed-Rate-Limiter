-- KEYS[1]: Current window key (e.g., rl:resource:userId:timestamp)
-- KEYS[2]: Previous window key (e.g., rl:resource:userId:prev_timestamp)
-- ARGV[1]: The limit (integer)
-- ARGV[2]: Seconds elapsed in current minute (0-59)
-- ARGV[3]: TTL for the keys (e.g., 120 seconds)

-- 1. Increment current window counter
local current_count = redis.call("INCR", KEYS[1])

-- 2. Set expiry if this is the first request in this window
if current_count == 1 then
    redis.call("EXPIRE", KEYS[1], tonumber(ARGV[3]))
end

-- 3. Get previous window counter
local prev_count = tonumber(redis.call("GET", KEYS[2]) or 0)

-- 4. Calculate Weighted Moving Average
-- Formula: count = current_count + prev_count * ((60 - seconds_elapsed) / 60)
local seconds_elapsed = tonumber(ARGV[2])
local weight = (60 - seconds_elapsed) / 60
local estimated_count = current_count + (prev_count * weight)

-- 5. Final Check
if estimated_count > tonumber(ARGV[1]) then
    -- Optional: If you want to be very strict, you could DECR current_count here
    -- but usually, we allow the increment to stand as a signal of high traffic
    return 0 -- REJECT
else
    return 1 -- ALLOW
end