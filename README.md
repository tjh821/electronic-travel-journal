# AI 旅行手帐 P0 · 后端

Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.7、MySQL 8、JJWT 0.12.6。入口为 com.traveljournal.TravelJournalApplication。默认只监听 127.0.0.1:8091。启动前确认同端口没有另一个实例。

## 本地运行

1. 本机已执行 src/main/resources/db/schema.sql。该脚本已包含原有业务表、账号与验证码表、tj_command / tj_upload / tj_nav / tj_preview 等扩展表；已有库升级时需要重新执行一次 schema.sql（均为 CREATE TABLE IF NOT EXISTS，不会改动已有数据）。项目根目录的 local.properties 已配置 DB_USER、DB_PASSWORD、JWT_SECRET、SESSION_CACHE_KEY，以及仅用于本地联调的 AUTH_DEV_FIXED_CODE=123456。其他环境可以设置同名环境变量；AUTH_DEV_FIXED_CODE 留空即关闭固定验证码，短信服务未接入时申请验证码返回 10503（服务暂不可用）。两个密钥分别用于 JWT 签名和会话响应加密，各自使用独立随机生成的 32 字节密钥，经标准 Base64 编码后保存。不要提交或分享本地配置、私有环境文件和日志。
2. IDEA 同步 Maven 后运行 TravelJournalApplication (local)，或在项目根目录运行 mvn spring-boot:run。打包使用 mvn package，同时运行 JWT 和会话缓存单元测试。
3. IDEA HTTP Client 打开 travel.http，选择 local 环境，依次发请求。本地 idea_demo 身份有效期 24 小时。运行 .\local-user.ps1 可替换此测试会话。该脚本仅适用于独立开发库。
4. 服务启动后执行 mvn dependency:build-classpath "-Dmdep.outputFile=target/cp"，再执行 node tools/test.cjs。测试使用随机账号，自动删除本轮测试数据。覆盖 52 个 A 组操作，以及开启固定验证码时的 14.2 / 14.3 两个登录接口（共 54 个）的示例流程和部分错误分支。需 Node.js 22、JDK 17 和 Maven。B 组与新增接口测试见下方“接口实现范围”和“回归测试”。
5. 服务端会在控制台为每个 HTTP 请求打印一行访问日志（方法、路径、状态码、耗时、traceId），只记录元数据，不打印请求体、验证码或令牌。traceId 取请求头 `X-Request-Id`，缺失时显示 `-`。

## 接口实现范围

在 B 组 32 个操作中，已实现 B2–B5 全部 24 个接口，以及 B6 的相册导出 3 个、社区发布/信息流/帖子详情 3 个接口。未实现范围：B1 的注销账号与个人数据导出、B6 的审核接口（reviewPost）。

| 模块 | 已实现接口 | 说明 |
|---|---|---|
| B1 | `POST /auth/challenges`、`POST /auth/sessions` | 正式账号登录，本地可配置固定验证码替身，见下文 |
| B2 | `GET /map/pois`、`GET /map/pois/nearby`、`POST /map/routes`、`POST /trips/{tripId}/plans/generate`、`POST /trips/{tripId}/plans/replan`、`POST /destinations/recommendations` | 高德地点/周边/路线；异步行程生成与重排；目的地推荐 |
| B3 | `POST /material-uploads`、`POST /material-uploads/complete`、`GET /material-uploads/{uploadId}`、`GET /materials/{id}`、`DELETE /materials/{id}`、`POST /trips/{tripId}/live-photos`、`POST /ai/images/generate` | 分片上传/续传/实况照片/素材管理；异步生图默认 Seedream-5.5，可选 MiniMax |
| B4 | `POST /assistant/commands/{commandId}/decision`、`POST /trips/{tripId}/organizations`、`POST /trips/{tripId}/journal-generations` | 助手指令确认/取消/补充、记录整理、手帐草稿生成；文本理解接入 DeepSeek |
| B5 | `POST /trips/{tripId}/navigation/preview`、`POST /trips/{tripId}/navigation`、`GET /navigation/{navId}`、`POST /navigation/{navId}/deviations`、`POST /navigation/{navId}/actions`、`POST /trips/{tripId}/route-previews`、`POST /trips/{tripId}/route-imports`、`POST /share-packages` | 导航试算/会话/偏航处理/路线决策、透明路线图预览与导入、异步导出包任务 |
| B6（新增部分） | 相册导出、发布作品、社区信息流、帖子详情，共 6 个接口 | 见下方两节；审核接口未实现，公开发布当前直接进入 `published` |

外部依赖与降级边界：

- 地图、地点、路线和导航调用真实高德 Web 服务（`app.map.amap.*`，密钥可由 `AMAP_KEY` 提供）；未配置密钥时 B2/B5 会退回本地确定性数据，此时不属于真实高德验收。
- 生图默认使用 Seedream-5.5（`doubao-seedream-5-5-261028`）；请求体 `provider` 传 `minimax` 可切换到 MiniMax-H3-Image。供应商不可用或参数不支持时返回业务错误，不生成占位图片。
- B4 文本理解使用 DeepSeek（`app.ai.deepseek.*`，`DEEPSEEK_API_KEY` 或密钥文件）；接口契约仍允许本地规则解析兜底。
- 文件统一经本地存储镜像与阿里云 OSS（见“阿里云 OSS 存储”），所有下载仍通过本服务短时签名地址。

### 相册导出（B6）

相册导出复用了原有 `package` 异步任务、渲染与下载内核，在 `ShareService` 内新增 `album_png` 分支，并新增适配层把结果转换为 B6 的 `Export` 契约；原 `POST /share-packages` 入口保持不变。

| 方法与路径 | 说明 |
|---|---|
| `POST /album-exports` | 请求 `{journalId, version}`；校验旅行手帐存在（70007）、版本一致（70002）、非空（70003）；保存当前版本快照后异步入队，返回 `{exportId, status:"queued"}`；必传 `Idempotency-Key` |
| `GET /album-exports/{exportId}` | 查询导出状态与文件；图片输出 `image/png`，宽 1080，按内容块边界自动分页（单页高度不超过 2400）；`files[]` 含 `index`、`fileName`、`downloadUrl`、`expireAt`、`fileSize`；成功文件清理后返回 70009 |
| `POST /album-exports/{exportId}/cancel` | 只有 `queued/running` 可取消；取消后 `status=cancelled`、`errorCode=70011`；重复取消幂等；对已成功的终态任务返回 70010 |

相册导出创建后继续编辑旅行手帐不会改变本次快照；下载地址过期后重新 `GET` 会重新签发。错误码：70002（版本冲突）、70003（空手帐不可导出）、70007（手帐不存在）、70008（导出任务不存在）、70009（导出文件已清理）、70010（导出已结束）、70011（任务已取消，任务 `errorCode`）。

### 社区发布、信息流与帖子详情（B6）

| 方法与路径 | 说明 |
|---|---|
| `PUT /community/publication` | 请求 `{journalId, version, visibility, decision}`；`visibility=public` 时保存版本快照并直接生成 `published` 作品（当前未接人工审核）；`visibility=private` 为撤回，立即从信息流、详情和公开媒体下架；重复发布同一版本幂等，显式发布新版本会生成新 `postId` 并退役旧快照 |
| `GET /community/posts` | 支持正式用户令牌或游客令牌；查询参数 `pageNum`、`pageSize`（1–50）、`sort`：`recommended`（默认）/`latest`/`favorites`（兼容前端单数别名 `recommend`）；`favorites` 仅正式用户可用（游客返回 40005）；返回分页 `PostCardPage`，列表只出封面和公开摘要字段 |
| `GET /community/posts/{postId}` | 支持正式用户令牌或游客令牌；仅返回公开且未撤回的作品（否则 71003）；详情块按白名单输出文字 runs、说明文字和公开媒体地址；`shareUrl` 指向同一公开详情，撤回后失效 |

公开媒体通过 `/media/public/{postId}/{name}?token=...&expires=...` 提供，只允许访问白名单文件并受短时 token/过期时间校验；作品快照保存在 `tj_post` 中，原始手帐 `tj_journal` 的后续编辑不会影响已发布作品。点赞/收藏计数同步更新 `tj_post`，`likes`/`favorites`/`liked`/`favorited`/`followed`/`mine` 等卡片字段按访问者身份生成。原有 `GET /journals/{journalId}/publication`、`PUT /community/posts/{postId}/reaction`、举报接口继续保留。

## 工程结构

业务包按 controller、service、entity、mapper 组织。common/Api 负责请求校验、鉴权、事务和幂等。common/Data 通过 JournalStore 调用 MyBatis-Plus Mapper。业务文档表共用 DocumentRow 和 DocumentMapper，使用 BaseMapper 查询和逻辑删除，保留 MySQL 原子写入语句；扩展命令、上传会话、导航会话、路线预览分别使用 tj_command、tj_upload、tj_nav、tj_preview。会话、幂等、账号和验证码流水使用独立实体和 Mapper。common/TrackWorker 处理轨迹任务，common/JobWorker 与 JobHandlers 处理 plan/replan/image/organize/journal/package 等异步任务。A 组 OpenAPI 原稿为 `AI旅行手帐开发文档/AI旅行手帐_P0_A基础接口_OpenAPI.json`，根目录 a.json 是同步副本；两份文件均已并入 B1 的 14.2 / 14.3 两个登录接口及 SendCode、Challenge、Login 三个 schema，可直接供 Apifox 重新同步。`src/main/resources/contract.json` 是运行时校验与错误码的唯一来源，已包含 B2–B5、B6 新增接口的 schemas、errors 与操作规则；修改后需重新打包并重启服务。`AI旅行手帐开发文档/AI旅行手帐_P0_B服务接入接口_OpenAPI.json`（v2.2.0）已同步增补相册导出 13.1–13.3 与 Export 系列 schema，并更新 Seedream/MiniMax 生图路由、社区实际发布行为和回归说明，供 Apifox 导入或文档查阅；运行时仍以 `contract.json` 为准。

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

业务表按账号、实体 ID 和旅行 ID 索引，body 保存 JSON，version 为生成列，deleted 标记软删除。模板、协议和样式使用本地配置，协议链接为占位地址。游客只能访问明确允许游客的资源（如社区信息流、公开帖子详情），不能调用正式用户接口。B 组登录已以本地固定验证码替身接入 14.2 / 14.3；真实短信与发布审核未接入，公开发布当前直接进入 `published`；地图导航、AI 文本/生图与 OSS 文件存储已接入真实适配器（配置方法见各自环境变量与下方 OSS 说明）。

## 阿里云 OSS 存储

文件统一经 `common/MediaFiles` 访问，`common/OssStorage` 会在应用启动时接入：上传原件（8.1–8.3 合并后的文件）、AI 生图结果、路线预览、导出包（23.2 与相册导出）、公开作品媒体（`public/{postId}/...`）都先写本地镜像，再以 `OSS_PREFIX`（默认 `travel-journal/`）+ 业务相对路径（如 `private/{tripId}/{materialId}.png`、`exports/{taskId}/0.bin`）为 object key 写入 OSS。读取优先 OSS，对象不存在或 OSS 暂时不可用时自动回落本地镜像；删除同时清理两处（OSS 失败只记日志，不阻塞本地删除）。写入失败后进入默认 30 秒冷却，到期自动重试，无需重启。

配置在 `application.yml` 的 `app.storage` / `app.storage.oss`，支持同名环境变量覆盖：`OSS_ENABLED`、`OSS_BUCKET`（默认 `shouzhang1`）、`OSS_ENDPOINT`（默认 `https://oss-cn-hangzhou.aliyuncs.com`）、`OSS_REGION`（`cn-hangzhou`）、`OSS_PREFIX`、`OSS_KEY_FILE`、`OSS_ACCESS_KEY_ID`、`OSS_ACCESS_KEY_SECRET`、`APP_STORAGE_DIR`、`APP_MEDIA_BASE_URL`、`OSS_CONNECT_TIMEOUT_SEC`、`OSS_SOCKET_TIMEOUT_SEC`、`OSS_RETRY_COOLDOWN_SEC`。凭证优先取环境变量，缺失时从 `OSS_KEY_FILE` 读取 `AccessKey ID` / `AccessKey Secret` 标签的同一行或下一行，只保存在服务端，不写日志、不返回前端。返回给前端的素材/导出地址仍是本服务带短时令牌的 `/media/...` 受控代理地址；下载时服务端从 OSS 或本地镜像取字节。

RAM 子账号需要被授予该 Bucket 的对象读写删权限，例如自定义策略包含 `oss:PutObject`、`oss:GetObject`、`oss:DeleteObject`（以及后续若启用 `oss:AbortMultipartUpload` / `oss:ListParts`），资源为 `acs:oss:*:*:shouzhang1/travel-journal/*` 与所需的 Bucket 级读权限；同时确认 Bucket 属于凭证所在阿里云账号。权限不足时日志会出现 `OssStorage : OSS putObject failed (code=AccessDenied)... local storage fallback active`，业务接口仍由本地存储正常完成。

本版本供单机开发联调。列表在应用内分页，普通业务操作的幂等缓存仍保留响应内容，数据库应限制访问。生产前需完善敏感数据保护、任务失败恢复、压测及完整异常场景验收。

## 回归测试

服务启动在 `127.0.0.1:8091` 后，在项目根目录执行（使用 `http-client.private.env.json` 里的本地测试令牌，会新建测试旅行/账号并调用已配置的真实外部服务，可能消耗调用额度）：

```bash
node tools/test-b2.cjs   # 高德地图、异步规划/重排、推荐
node tools/test-b3.cjs   # 上传/续传/素材/实况照片、真实生图（默认 Seedream）
node tools/test-b4.cjs   # 助手指令、记账、整理、手帐生成
node tools/test-b5.cjs   # 导航、偏航与路线决策、透明路线图、导出包
node tools/test-b6.cjs   # 新增：相册导出 3 接口 + 社区发布/信息流/详情 3 接口
```

`tools/test-b6.cjs` 使用本地构造的 1×1 PNG 测试素材，会实际生成多页相册 PNG 并校验文件签名与尺寸、创建后快照隔离、取消幂等与终态错误码；社区部分覆盖游客访问、分页/排序、详情字段白名单、公开媒体访问控制、反应计数、编辑后旧快照不变、重发替换以及撤回后旧链接失效。全部脚本通过即表示本轮新老接口回归通过；`test-b2`～`test-b5` 依赖真实外部服务配置，首次生图若遇供应商限流（429）请等待后重试，不要连续刷请求。
