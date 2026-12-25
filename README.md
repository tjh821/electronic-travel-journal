# AI 旅行手帐 P0 · A 组

Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.7、MySQL 8、JJWT 0.12.6。入口为 com.traveljournal.TravelJournalApplication。默认只监听 127.0.0.1:8091。启动前确认同端口没有另一个实例。

## 本地运行

1. 本机已执行 src/main/resources/db/schema.sql。本次升级无需重建表。项目根目录的 local.properties 已配置 DB_USER、DB_PASSWORD、JWT_SECRET 和 SESSION_CACHE_KEY。其他环境可以设置同名环境变量。两个密钥分别用于 JWT 签名和会话响应加密，各自使用独立随机生成的 32 字节密钥，经标准 Base64 编码后保存。不要提交或分享本地配置、私有环境文件和日志。
2. IDEA 同步 Maven 后运行 TravelJournalApplication (local)，或在项目根目录运行 mvn spring-boot:run。打包使用 mvn package，同时运行 JWT 和会话缓存单元测试。
3. IDEA HTTP Client 打开 travel.http，选择 local 环境，依次发请求。本地 idea_demo 身份有效期 24 小时。运行 .\local-user.ps1 可替换此测试会话。该脚本仅适用于独立开发库。
4. 服务启动后执行 mvn dependency:build-classpath "-Dmdep.outputFile=target/cp"，再执行 node tools/test.cjs。测试使用随机账号，自动删除本轮测试数据。覆盖 52 个操作的示例流程和部分错误分支。需 Node.js 22、JDK 17 和 Maven。

## 工程结构

业务包按 controller、service、entity、mapper 组织。common/Api 负责请求校验、鉴权、事务和幂等。common/Data 通过 JournalStore 调用 MyBatis-Plus Mapper。22 张业务表共用 DocumentRow 和 DocumentMapper，使用 BaseMapper 查询和逻辑删除，保留 MySQL 原子写入语句。会话和幂等表使用独立实体和 Mapper。common/TrackWorker 处理轨迹任务。a.json 是 A 组 OpenAPI 原稿，contract.json 是运行时校验规则。

## JWT 与会话

客户端仍使用 `Authorization: Bearer <accessToken>` 和原有的 `X-Device-Id`。普通访问令牌有效期 15 分钟。服务端验证 HS256 签名、签发方、用途、过期时间和设备，再与 tj_session 中的令牌摘要、账号和角色核对。游客只能浏览允许的资源，不能刷新。

正式账号刷新凭证是有效期 30 天的随机串。调用 POST /auth/refresh 时同时轮换两种凭证，退出当前设备使用 DELETE /auth/sessions/current。刷新或退出会撤销旧会话。迁移前的随机访问令牌不能继续使用，有效的旧刷新凭证仍可换取 JWT。本地测试账号使用 local-user.ps1 生成仅供开发的 24 小时 JWT。

新签发的游客及刷新响应使用 JWE 加密后存入幂等表，保留同键重试能力。旧版明文会话响应不再重放，将随原来的过期清理任务删除。轮换 JWT_SECRET 会让原访问令牌失效，轮换 SESSION_CACHE_KEY 会使旧的加密响应无法重放。

| 包 | 对应表（省略 tj_ 前缀） |
|---|---|
| user | profile、session、consent |
| trip | trip、plan、poi |
| assistant | message、record、receipt |
| ledger | budget、expense |
| notebook | journal |
| task | task |
| upload | material |
| organization | batch、finding、draft |
| guide | sample、track |
| community | publication、post、reaction、report |
| common | idempotency |

业务表按账号、实体 ID 和旅行 ID 索引，body 保存 JSON，version 为生成列，deleted 标记软删除。模板、协议和样式使用本地配置，协议链接为占位地址。游客不能调用正式用户接口。A7～A9 的素材、批次及公开作品在测试时临时预置。B 组登录、真实上传、模型、地图和发布审核未接入。

本版本供单机开发联调。列表在应用内分页，普通业务操作的幂等缓存仍保留响应内容，数据库应限制访问。生产前需完善敏感数据保护、任务失败恢复、压测及完整异常场景验收。
