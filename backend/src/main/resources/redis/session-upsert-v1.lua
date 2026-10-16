local members = redis.call('ZRANGE', KEYS[1], 0, -1)
for _, member in ipairs(members) do
    if string.sub(member, 1, string.len(ARGV[1])) == ARGV[1] then
        redis.call('ZREM', KEYS[1], member)
    end
end

redis.call('ZADD', KEYS[1], ARGV[3], ARGV[1] .. ARGV[2])
local size = redis.call('ZCARD', KEYS[1])
local maximum = tonumber(ARGV[4])
if size > maximum then
    redis.call('ZREMRANGEBYRANK', KEYS[1], 0, size - maximum - 1)
end
redis.call('EXPIRE', KEYS[1], tonumber(ARGV[5]))
return redis.call('ZCARD', KEYS[1])
