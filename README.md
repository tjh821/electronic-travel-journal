# AI 旅行手帐 P0 · A 组

Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.7、MySQL 8、JJWT 0.12.6。入口为 com.traveljournal.TravelJournalApplication。默认只监听 127.0.0.1:8091。启动前确认同端口没有另一个实例。

## 本地运行

1. 本机已执行 src/main/resources/db/schema.sql。本次升级新增 tj_account、tj_challenge 两张表，已有库需要重新执行一次 schema.sql（均为 CREATE TABLE IF NOT EXISTS，不会改动已有数据）。项目根目录的 local.properties 已配置 DB_USER、DB_PASSWORD、JWT_SECRET、SESSION_CACHE_KEY，以及仅用于本地联调的 AUTH_DEV_FIXED_CODE=123456。其他环境可以设置同名环境变量；AUTH_DEV_FIXED_CODE 留空即关闭固定验证码，短信服务未接入时申请验证码返回 10503（服务暂不可用）。两个密钥分别用于 JWT 签名和会话响应加密，各自使用独立随机生成的 32 字节密钥，经标准 Base64 编码后保存。不要提交或分享本地配置、私有环境文件和日志。
2. IDEA 同步 Maven 后运行 TravelJournalApplication (local)，或在项目根目录运行 mvn spring-boot:run。打包使用 mvn package，同时运行 JWT 和会话缓存单元测试。
3. IDEA HTTP Client 打开 travel.http，选择 local 环境，依次发请求。本地 idea_demo 身份有效期 24 小时。运行 .\local-user.ps1 可替换此测试会话。该脚本仅适用于独立开发库。
4. 服务启动后执行 mvn dependency:build-classpath "-Dmdep.outputFile=target/cp"，再执行 node tools/test.cjs。测试使用随机账号，自动删除本轮测试数据。覆盖 52 个 A 组操作，以及开启固定验证码时的 14.2 / 14.3 两个登录接口（共 54 个）的示例流程和部分错误分支。需 Node.js 22、JDK 17 和 Maven。
5. 服务端会在控制台为每个 HTTP 请求打印一行访问日志（方法、路径、状态码、耗时、traceId），只记录元数据，不打印请求体、验证码或令牌。traceId 取请求头 `X-Request-Id`，缺失时显示 `-`。

## 工程结构

业务包按 controller、service、entity、mapper 组织。common/Api 负责请求校验、鉴权、事务和幂等。common/Data 通过 JournalStore 调用 MyBatis-Plus Mapper。22 张业务表共用 DocumentRow 和 DocumentMapper，使用 BaseMapper 查询和逻辑删除，保留 MySQL 原子写入语句。会话、幂等、账号和验证码流水使用独立实体和 Mapper。common/TrackWorker 处理轨迹任务。A 组 OpenAPI 原稿为 `AI旅行手帐开发文档/AI旅行手帐_P0_A基础接口_OpenAPI.json`，根目录 a.json 是同步副本；两份文件均已并入 B1 的 14.2 / 14.3 两个登录接口及 SendCode、Challenge、Login 三个 schema，可直接供 Apifox 重新同步。contract.json 是运行时校验规则（同样已手工合并；tools/generate.cjs 是一次性脚手架，勿重跑覆盖）。

## JWT 与会话

客户端仍使用 `Authorization: Bearer <accessToken>` 和原有的 `X-Device-Id`。普通访问令牌有效期 15000 分钟（约 10.4 天）。服务端验证 HS256 签名、签发方、用途、过期时间和设备，再与 tj_session 中的令牌摘要、账号和角色核对。游客只能浏览允许的资源，不能刷新。

正式账号刷新凭证是有效期 30 天的随机串。调用 POST /auth/refresh 时同时轮换两种凭证，退出当前设备使用 DELETE /auth/sessions/current。刷新或退出会撤销旧会话。迁移前的随机访问令牌不能继续使用，有效的旧刷新凭证仍可换取 JWT。本地测试账号使用 local-user.ps1 生成仅供开发的 24 小时 JWT。

新签发的游客及刷新响应使用 JWE 加密后存入幂等表，保留同键重试能力。旧版明文会话响应不再重放，将随原来的过期清理任务删除。轮换 JWT_SECRET 会让原访问令牌失效，轮换 SESSION_CACHE_KEY 会使旧的加密响应无法重放。

## 本地联调登录（B1 验证码替身）

按 B 组 V2.1 文档 14.2 / 14.3 实现了正式账号登录，前端调用方式与正式接口一致，仅在显式配置 `AUTH_DEV_FIXED_CODE`（或环境变量 `AUTH_DEV_FIXED_CODE`）时启用固定验证码替身（本地为 `123456`）。未配置时不会回退到固定码；`prod` profile 下配置了固定码会直接拒绝启动。验证码不会出现在响应或日志中，库中只存带流水的 SHA-256 摘要。

1. `POST /auth/challenges`（免登录，必传 `Idempotency-Key`）：`{"phone":"+8613800138000","purpose":"login"}`。手机号需为带国家码的 `+` 加 6～19 位数字（会去掉空格、`-`、括号后规范化）；`purpose` 支持 `login`、`delete_account`（后者目前只签发流水，注销账号接口属 B1 未实现范围）。返回 `challengeId`、`expireAt`（Unix 秒）、`retryAfterSec`。同一手机号或同一设备同一用途 60 秒内不可重复申请，否则返回 10003 并带 `Retry-After` 响应头。验证码 5 分钟有效。
2. `POST /auth/sessions`（免登录，必传 `Idempotency-Key`）：`{"challengeId":"...","code":"123456","consent":{"termsVersion":"terms-v1","privacyVersion":"privacy-v1","decision":"confirmed"}}`。协议版本不是当前 `terms-v1` / `privacy-v1` 时返回 40002 且不消费流水；验证码错误、过期、已消费或连续错 5 次均返回 40001。验证通过后流水一次性消费：新手机号创建正式账号与默认资料（`isNew=true`），已有手机号直接登录并复用同一 `accountId`（`isNew=false`），每次登录都记录一条带服务端时间的同意记录，返回与游客/刷新相同结构的 `Session`（`role=user`，15000 分钟 access、30 天 refresh）。
3. 返回的 `accessToken` 像普通正式用户一样配合 `Authorization: Bearer <accessToken>` 和同一 `X-Device-Id` 访问 `/me` 等正式用户接口；`/auth/refresh`、`/auth/sessions/current` 照常可用。`verifyLogin` 与 `guest` / `refresh` 一样用 JWE 加密缓存响应，同一 `Idempotency-Key` 重试会得到同一份会话，换键重用已消费流水返回 40001。

真实短信发送、图形/频控风控、注销账号（14.10）与数据导出（14.11）尚未实现；生产接入前必须关闭 `AUTH_DEV_FIXED_CODE`。

Apifox 联调：在 Apifox 里把数据源重新指向或同步 `AI旅行手帐开发文档/AI旅行手帐_P0_A基础接口_OpenAPI.json`，会看到「B1 验证码与个人数据」分组下的「14.2 申请验证码」与「14.3 注册或登录」。登录示例中的验证码已设为本地固定码 `123456`，`challengeId` 请填申请接口返回的值；临时环境 `servers` 仍为占位地址，记得在 Apifox 里改成 `http://127.0.0.1:8091`（或你的联调地址）。

| 包 | 对应表（省略 tj_ 前缀） |
|---|---|
| user | profile、session、consent、account、challenge |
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

业务表按账号、实体 ID 和旅行 ID 索引，body 保存 JSON，version 为生成列，deleted 标记软删除。模板、协议和样式使用本地配置，协议链接为占位地址。游客不能调用正式用户接口。A7～A9 的素材、批次及公开作品在测试时临时预置。B 组登录已以本地固定验证码替身接入 14.2 / 14.3；真实短信、真实上传、模型、地图和发布审核未接入。

本版本供单机开发联调。列表在应用内分页，普通业务操作的幂等缓存仍保留响应内容，数据库应限制访问。生产前需完善敏感数据保护、任务失败恢复、压测及完整异常场景验收。
