# DrcomoVTP 通信协议规范 V1.0

## 1. 通道标识
- Channel ID: `drcomo:vtp`

## 2. 协议版本
- version: 1 (int)

## 3. 请求消息格式 (Velocity -> Bridge)

### 3.1 字段定义
| 字段名 | 类型 | 说明 |
|--------|------|------|
| version | int | 协议版本号 |
| requestId | UUID (16 bytes) | 请求唯一标识 |
| action | byte | 动作类型枚举 |
| adminUuid | UUID (16 bytes) | 管理员 UUID |
| targetUuid | UUID (16 bytes) | 目标玩家 UUID |
| timestampEpochMs | long | 请求时间戳(毫秒) |
| nonce | long | 防重放随机数 |
| signature | bytes[32] | HMAC-SHA256 签名 |

### 3.2 Action 枚举值
- 0: TP_ADMIN_TO_TARGET (管理员传送到目标)
- 1: SUMMON_TARGET_TO_ADMIN (召唤目标到管理员)
- 2: QUERY_TARGET_LOCATION (查询目标位置)

### 3.3 二进制布局
```
[4 bytes: version]
[16 bytes: requestId]
[1 byte: action]
[16 bytes: adminUuid]
[16 bytes: targetUuid]
[8 bytes: timestampEpochMs]
[8 bytes: nonce]
[32 bytes: signature]
Total: 101 bytes
```

## 4. 响应消息格式 (Bridge -> Velocity)

### 4.1 字段定义
| 字段名 | 类型 | 说明 |
|--------|------|------|
| version | int | 协议版本号 |
| requestId | UUID (16 bytes) | 请求唯一标识 |
| ok | boolean | 是否成功 |
| reasonCode | byte | 失败原因枚举 |
| reasonText | String (UTF-8, length-prefixed) | 可读失败原因 |
| payload | bytes | 可选负载数据 |
| signature | bytes[32] | HMAC-SHA256 签名 |

### 4.2 ReasonCode 枚举值
- 0: OK
- 1: OFFLINE (目标离线)
- 2: SERVER_DOWN (服务器不可达)
- 3: TIMEOUT (超时)
- 4: NO_PERMISSION (权限不足)
- 5: WORLD_BLOCKED (世界被限制)
- 6: UNSAFE_LOCATION (不安全位置)
- 7: BRIDGE_NOT_READY (桥接未就绪)
- 8: INTERNAL_ERROR (内部错误)

### 4.3 Payload (仅 QUERY_TARGET_LOCATION 成功时)
| 字段名 | 类型 | 说明 |
|--------|------|------|
| worldName | String (UTF-8, length-prefixed) | 世界名 |
| x | double | X 坐标 |
| y | double | Y 坐标 |
| z | double | Z 坐标 |
| yaw | float | 偏航角 |
| pitch | float | 俯仰角 |

## 5. 签名计算

### 5.1 请求签名
签名覆盖字段（按顺序拼接字节）：
1. version (4 bytes)
2. requestId (16 bytes)
3. action (1 byte)
4. adminUuid (16 bytes)
5. targetUuid (16 bytes)
6. timestampEpochMs (8 bytes)
7. nonce (8 bytes)

签名算法: HMAC-SHA256(secret, payload)

### 5.2 响应签名
签名覆盖字段（按顺序拼接字节）：
1. version (4 bytes)
2. requestId (16 bytes)
3. ok (1 byte)
4. reasonCode (1 byte)
5. payload (if any)

签名算法: HMAC-SHA256(secret, payload)

## 6. 安全机制

### 6.1 时间窗口
- 默认: 10000ms
- 请求 timestampEpochMs 必须在 [now - window, now + window] 范围内

### 6.2 Nonce 重放防护
- 维护固定容量 LRU 缓存
- 默认容量: 5000
- 命中缓存的 nonce 直接拒绝

### 6.3 Secret 配置
- 格式: 64 个十六进制字符 (32 bytes)
- 两端必须配置相同的 secret
