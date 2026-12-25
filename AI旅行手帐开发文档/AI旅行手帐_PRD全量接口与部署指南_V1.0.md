# AI 旅行手帐 · 部署接口设计文档

| 项目 | 内容 |
| --- | --- |
| 文档版本 | V1.0 评审稿 · 2026-12-21 |
| 需求基线 | AI旅行手帐 PRD V1.0（2026-12-20），覆盖第 2、5、6、8、9、11 章 |
| 读者 | 移动端、后端、测试、部署与运维 |
| 规模 | 91 个操作，137 个数据结构，含 3 个内部接口和 2 个探针 |
| 文件用途 | 本文件为独立建设规范。配套 OpenAPI 3.0.3 JSON 用于导入与联调。示例域名、费用、位置和令牌均为演示值。 |
| 状态 | 接口设计待评审。本交付不含可执行后端或数据库脚本，文中的部署次序与验收条件需在实现后执行。 |

**从空项目开始**　先读第 1 章部署依赖和数据初始化，再实现第 14 章身份与第 4 章旅行上下文。第 16～18 章构成从记录到成册的主流程。每个接口均列明访问方式和错误码，点响应类型可跳转到第 25 章。

## 目录

| 章节 | 内容 |
| --- | --- |
| 1 | [项目范围、部署准备与接口索引](#s1) |
| 2 | [通用请求与响应规范](#s2) |
| 3 | [错误码字典](#s3) |
| 4 | [旅行档案](#s4) |
| 5 | [高德地图服务](#s5) |
| 6 | [行程生成与重排](#s6) |
| 7 | [异步任务](#s7) |
| 8 | [文件直传与断点续传](#s8) |
| 9 | [按景点管理素材](#s9) |
| 10 | [AI 生图与风格](#s10) |
| 11 | [提示词测评（仅后端内部）](#s11) |
| 12 | [手帐模板与混合编辑](#s12) |
| 13 | [导出到系统相册](#s13) |
| 14 | [账号、协议与个人中心](#s14) |
| 15 | [工作台、当前旅行与目的地推荐](#s15) |
| 16 | [AI 助手、消息与原始记录](#s16) |
| 17 | [指令整理与五类结果](#s17) |
| 18 | [AI 手帐预览与生成](#s18) |
| 19 | [旅行账本与分摊](#s19) |
| 20 | [行程导航和偏航处理](#s20) |
| 21 | [实际轨迹、路线图与透明图片导入](#s21) |
| 22 | [完整手帐公开、浏览与互动](#s22) |
| 23 | [长图、PDF、小红书和档案包](#s23) |
| 24 | [服务健康与就绪探针](#s24) |
| 25 | [数据结构速查](#s25) |
| 26 | [联调、自测与互审](#s26) |

<a id="s1"></a>
# 1. 项目范围、部署准备与接口索引

## 1.1 范围与变更

本版面向新项目，覆盖 PRD 第一版 P0。此前 28 个操作只支撑规划、素材、手动编辑、生图和相册导出，无法独立完成 PRD。按本次全量目标纳入实况素材、PDF、小红书格式和原件档案包；保留团队已指定的三家生图服务与内部测评。多人实时协作、多设备自动同步、复杂推荐、评论关注及运营后台仍然延期。

登录方式、数据存储选型、金额精度、接口地址、服务限额与审批流程均为本稿设计建议。下表只表示设计覆盖，不表示功能已通过验收。

| PRD | 模块 | 原接口覆盖 | 本稿章节 | 验收观察点 |
| --- | --- | --- | --- | --- |
| FR-01 | 首页工作台 | 部分 | 4、15 | 选择当前旅行，显示历史卡片、素材总数及消费 |
| FR-02 | AI 助手 | 缺失 | 16、17 | 先存原始消息，指令分流，追问确认与三种回复风格 |
| FR-03 | 自选行程 | 部分 | 4～7、20、21 | 规划、修改、导航、透明路线图 |
| FR-04 | 指令整理 | 缺失 | 7、17 | 五分类、进度、部分失败与人工纠正 |
| FR-05 | 生成手帐 | 缺失 | 18、12 | 已整理输入、预览、生成、确认后保存 |
| FR-06 | 手帐编辑 | 部分 | 12、18、21 | 块编辑、模板、音视频与路线图变换 |
| FR-07 | 素材箱 | 部分 | 8、9、17 | 实况媒体、状态统计、删除影响与附件隔离 |
| FR-08 | 旅行账本 | 缺失 | 16、19 | 入账确认、流水增改删、预算和分类汇总 |
| FR-09 | 社区列表 | 缺失 | 22 | 公开完整手帐、审核与撤回 |
| FR-10 | 社区详情 | 缺失 | 22 | 富文本、互动、详情分享与举报 |
| FR-11 | 导出分享 | 部分 | 13、23 | 相册、长图、PDF、小红书、档案与摘要 |
| FR-12 | 计划路线导入 | 缺失 | 21、12 | 透明 PNG 预览与确认写入 |
| FR-13 | 描述推荐 | 缺失 | 15、4、6 | 解析偏好、至少两个候选、换一批 |
| FR-14 | 行程导航 | 缺失 | 20 | 四种方式、步骤、路况与下一站 |
| FR-15 | 偏航处理 | 缺失 | 20、6 | 修正、推荐、加入、忽略与继续导航 |
| FR-16 | 实际路线回顾 | 缺失 | 21 | 采样、重新生成、修正、导入 |
| FR-17 | 我的 | 缺失 | 14、15 | 资料、授权、协议、账号和个人数据管理 |

## 1.2 从零建设的服务边界

建议先采用一个业务 API 服务和一个独立后台任务进程，共用关系数据库及私有对象存储。可用数据库任务表配合事务消息表作为可靠队列，避免首版强制拆分微服务。限流与短期缓存可独立配置。

| 组件 | 建议职责 | 故障时如何处理 |
| --- | --- | --- |
| 移动端 | 录音、音频波形、文件切片、离线队列、缓存、系统权限、导航 SDK、拖拽和相册写入 | 断网保留原件、消息 ID 和操作键，按账号隔离，恢复后逐条补交 |
| 业务 API | 鉴权、归属校验、版本检查、持久化、签发地址、统一错误 | 数据库不可写时不返回保存成功 |
| 任务进程 | 整理、生成、路线、导出、媒体转码、清理及内容审核 | 租约到期可接管。同一 taskId 仅允许一次最终提交 |
| 私有对象存储 | 暂存、原件、缩略图、导出文件、公开衍生文件按用途分区 | 上传失败保留会话，写库失败可重做登记，不重复生成 |
| 第三方适配 | 短信、高德、语音转写、文本及多模态模型、生图和内容审核 | 依赖故障仅降级相关模块。未完成审核保持非公开 |

## 1.3 部署环境与配置

开发、测试、生产分别设置数据库、存储空间、队列和凭证。以下是建议配置名，须由后端实现读取。示例文件不含有效密钥。移动端只接收公开地址与对应平台受限的 SDK 配置。

| 环境项 | 用途与配置条件 |
| --- | --- |
| APP_ENV / API_BASE_URL / INTERNAL_BASE_URL / OPS_BASE_URL | 运行环境、业务 API、内部岗位接口与受限探针地址。生产对外使用 HTTPS。 |
| DATABASE_URL / QUEUE_URL / CACHE_URL | 数据库连接，队列和缓存按选型提供。数据库任务表模式不依赖外部队列。 |
| SESSION_SECRET / ACCESS_TTL_SEC / REFRESH_TTL_SEC | 服务端会话配置，登录凭证按角色和用途隔离。 |
| STORAGE_ENDPOINT / PRIVATE_BUCKET / STORAGE_CREDENTIAL_REF / URL_TTL_SEC | 私有对象存储、工作负载身份或密钥引用、临时地址时效。端侧需能获取分片 ETag。 |
| SMS_PROVIDER / SMS_CREDENTIAL_REF / SMS_TEMPLATE_ID | 验证码服务。测试号码隔离，生产禁用固定验证码。 |
| AMAP_WEB_KEY / AMAP_IOS_KEY / AMAP_ANDROID_KEY | 服务端检索与路线服务，移动端 SDK 使用各平台独立受限配置。 |
| LLM_MODEL / LLM_CREDENTIAL_REF / ASR_MODEL / VISION_MODEL | 意图识别、润色、语音转写、图片视频理解。按部署配置实际模型。 |
| IMAGE_PROVIDERS / DOUBAO_KEY_REF / GEMINI_KEY_REF / OPENAI_KEY_REF | 供应商别名到模型及密钥的映射。逐一确认文生图与参考图能力。 |
| MODERATION_PROVIDER / RENDER_FONT_DIR / EXPORT_BUCKET / SHARE_LAYOUT_VERSION | 发布前审核、中文字体和渲染依赖、临时导出空间、分享版式版本。 |
| TASK_TIMEOUT_SEC / RETRY_LIMIT / TEMP_RETENTION_HOURS / EVAL_RETENTION_DAYS | 分任务设置时限、重试与清理。上线前确认保留时间和异常预算。 |

## 1.4 数据库迁移与首批数据

建议采用 PostgreSQL。迁移按下表依赖顺序执行，迁移版本受版本库管理。表名是建议，实体字段类型按第 25 章映射。外键按所有者、旅行与资源联合校验；图片原件放私有存储，库中保存对象键、归属与状态。

| 顺序 | 核心表 | 约束与索引 |
| --- | --- | --- |
| 01 身份 | accounts、sessions、challenges、policies、consents、profiles | 手机号规范化后唯一。同意记录保留协议版本与确认时间，游客使用单独身份。 |
| 02 旅行 | trips、plans、plan_days、stops、segments、pois | 账号和更新时间索引。旅行与方案版本唯一，日序和节点顺序在所属范围唯一。current_trip_id 在建表后绑定。 |
| 03 文件 | uploads、upload_parts、materials、media_links、material_tags | 会话和分片号唯一，登记按 upload_id 去重。索引 trip_id、poi_id、created_at、material_id。 |
| 04 任务 | idempotency、tasks、outbox、image_runs、prompt_scores | 身份、路径、方法和操作键唯一。状态和下次可执行时间索引。按任务 ID 去重副作用。 |
| 05 助手 | messages、raw_records、commands、batches、findings | 账号和 client_message_id 唯一。保留原文、来源记录、处理状态和源版本。 |
| 06 账本 | budgets、expenses | 每旅行一份预算。助手按来源记录和消费条目编号去重，金额用整数。 |
| 07 手帐 | templates、journal_drafts、journals、journal_revisions、blocks、journal_materials | 手帐与版本唯一，块编号唯一；保存源版本、模板快照、顺序及关联。 |
| 08 导航 | nav_sessions、deviations、track_samples、tracks、route_previews | 每旅行与 sample_id 唯一。实际轨迹独立于计划，按采样时间索引。 |
| 09 公开与分享 | posts、post_snapshots、reactions、reports、exports、export_files | 公开查询限制 published；互动按账号和帖子唯一，导出绑定生成时的手帐版本。 |

**初始化**　创建有效协议及可访问正文、三种助手风格、五类整理标签和消费分类、至少一套带版本手帐模板、可用生图风格、供应商能力配置及独立内部岗位。业务库不预置用户旅行、消费或公开作品。创建新旅行同时初始化空预算和版本。

## 1.5 发布与回退顺序

1. 新建环境，配置入口、数据库、存储及必要的外部服务。新建私有读写策略，区分运维、审核与测评岗位。
2. 准备后端应用和后台任务进程的构建产物。先执行迁移和种子数据初始化，再启动 API 和任务进程。迁移失败停止放量。
3. 在受限网络检查 24.1 和 24.2。验证实际存储上传读取、任务入队出队和中文渲染。通过就绪探针不代表第三方账号已可用。
4. 将配套 JSON 导入接口工具，替换业务、内部和运维地址。先跑第 14 章，再按第 26 章完成双账号与真机验收。
5. 逐步开放流量。监控保存失败、排队时间、重复任务、供应商限流、超时、单用户成本和导出失败。异常时暂停受影响的任务消费者并回退应用版本，保留队列和原件。数据库优先使用兼容迁移，破坏性变更前先备份并演练恢复。

## 1.6 全部接口速查

| 编号 | 方法 | 路径 | 用途 |
| --- | --- | --- | --- |
| [4.1](#op-createtrip) | POST | `/trips` | 创建旅行 |
| [4.2](#op-listtrips) | GET | `/trips` | 查询我的旅行 |
| [4.3](#op-edittrip) | PUT | `/trips/{tripId}` | 修改未规划的旅行 |
| [5.1](#op-searchpois) | GET | `/map/pois` | 按关键词查景点位置 |
| [5.2](#op-nearbypois) | GET | `/map/pois/nearby` | 查找附近景点 |
| [5.3](#op-getroute) | POST | `/map/routes` | 计算两景点间的路线 |
| [6.1](#op-startplan) | POST | `/trips/{tripId}/plans/generate` | 生成首版行程 |
| [6.2](#op-gettrip) | GET | `/trips/{tripId}` | 读取旅行和完整行程 |
| [6.3](#op-replan) | POST | `/trips/{tripId}/plans/replan` | 修改行程并重算 |
| [7.1](#op-gettask) | GET | `/tasks/{id}` | 查询任务状态与结果 |
| [7.2](#op-canceltask) | POST | `/tasks/{id}/cancel` | 取消未完成任务 |
| [7.3](#op-recenttasks) | GET | `/trips/{tripId}/tasks` | 找回进行中或历史任务 |
| [8.1](#op-getuploadticket) | POST | `/material-uploads` | 申请直传或恢复上传 |
| [8.2](#op-confirmupload) | POST | `/material-uploads/complete` | 确认上传并写入素材库 |
| [8.3](#op-getuploadstate) | GET | `/material-uploads/{uploadId}` | 恢复上传进度 |
| [9.1](#op-materialgroups) | GET | `/trips/{tripId}/materials/groups` | 加载景点分组和数量 |
| [9.2](#op-listmaterials) | GET | `/trips/{tripId}/materials` | 分页加载景点素材 |
| [9.3](#op-getmaterial) | GET | `/materials/{id}` | 获取预览、播放或下载地址 |
| [9.4](#op-tagmaterial) | PATCH | `/materials/{id}` | 调整素材归类 |
| [9.5](#op-pairlive) | POST | `/trips/{tripId}/live-photos` | 合并实况照片 |
| [9.6](#op-getuses) | GET | `/materials/{id}/references` | 检查素材引用 |
| [9.7](#op-removematerial) | DELETE | `/materials/{id}` | 确认删除素材 |
| [10.1](#op-getimagestyles) | GET | `/ai/images/styles` | 查询生图风格 |
| [10.2](#op-generateimage) | POST | `/ai/images/generate` | 提交文生图或图生图 |
| [11.1](#op-compareprompts) | GET | `/internal/prompt-evaluations` | 按任务并排查看输入与结果（内部） |
| [11.2](#op-scoreprompt) | PUT | `/internal/prompt-evaluations/{taskId}` | 记录或更新人工评分（内部） |
| [12.1](#op-listtemplates) | GET | `/journal-templates` | 加载手帐模板 |
| [12.2](#op-createjournal) | POST | `/journals` | 新建混排手帐 |
| [12.3](#op-savejournal) | PUT | `/journals/{id}` | 保存整本手帐 |
| [12.4](#op-listjournals) | GET | `/trips/{tripId}/journals` | 查看旅行下的手帐 |
| [12.5](#op-getjournal) | GET | `/journals/{id}` | 恢复手帐编辑内容 |
| [12.6](#op-removejournal) | DELETE | `/journals/{id}` | 删除手帐 |
| [13.1](#op-startexport) | POST | `/album-exports` | 创建相册导出任务 |
| [13.2](#op-getexport) | GET | `/album-exports/{id}` | 查询导出并获取下载地址 |
| [13.3](#op-cancelexport) | POST | `/album-exports/{id}/cancel` | 取消未完成导出 |
| [14.1](#op-policies) | GET | `/policies` | 获取最新协议 |
| [14.2](#op-sendcode) | POST | `/auth/challenges` | 申请验证码 |
| [14.3](#op-verifylogin) | POST | `/auth/sessions` | 注册或登录 |
| [14.4](#op-guest) | POST | `/auth/guests` | 进入游客模式 |
| [14.5](#op-refresh) | POST | `/auth/refresh` | 刷新登录状态 |
| [14.6](#op-logout) | DELETE | `/auth/sessions/current` | 退出当前会话 |
| [14.7](#op-acceptpolicy) | POST | `/me/consents` | 更新协议同意记录 |
| [14.8](#op-me) | GET | `/me` | 读取当前账号 |
| [14.9](#op-updateme) | PUT | `/me` | 更新资料和授权 |
| [14.10](#op-eraseaccount) | POST | `/me/deletion` | 确认注销账号 |
| [14.11](#op-personaldownload) | POST | `/me/data-exports` | 导出个人数据 |
| [15.1](#op-dashboard) | GET | `/home` | 加载首页 |
| [15.2](#op-choosetrip) | PUT | `/me/current-trip` | 切换当前旅行 |
| [15.3](#op-changetripstate) | PATCH | `/trips/{tripId}/status` | 开始、结束或归档旅行 |
| [15.4](#op-erasetrip) | DELETE | `/trips/{tripId}` | 删除旅行数据 |
| [15.5](#op-recommend) | POST | `/destinations/recommendations` | 按描述推荐目的地 |
| [16.1](#op-sendmessage) | POST | `/assistant/messages` | 发送图文、语音、视频或指令 |
| [16.2](#op-history) | GET | `/trips/{tripId}/messages` | 分页读取聊天历史 |
| [16.3](#op-answercommand) | POST | `/assistant/commands/{commandId}/decision` | 补充信息或确认指令 |
| [16.4](#op-records) | GET | `/trips/{tripId}/records` | 查看待整理和已整理记录 |
| [16.5](#op-appendnote) | POST | `/records/{recordId}/notes` | 补充原始记录 |
| [16.6](#op-removerecord) | DELETE | `/records/{recordId}` | 删除原始记录 |
| [17.1](#op-organize) | POST | `/trips/{tripId}/organizations` | 按明确指令整理 |
| [17.2](#op-findings) | GET | `/organizations/{batchId}/items` | 查询分类详情 |
| [17.3](#op-correctitem) | PATCH | `/organization-items/{itemId}` | 手动修改分类与关联 |
| [17.4](#op-getbatch) | GET | `/organizations/{batchId}` | 刷新批次摘要 |
| [18.1](#op-previewdraft) | POST | `/trips/{tripId}/journal-previews` | 预览生成范围和内容块 |
| [18.2](#op-generatedraft) | POST | `/trips/{tripId}/journal-generations` | 以指令生成可编辑手帐 |
| [19.1](#op-ledger) | GET | `/trips/{tripId}/ledger` | 查询旅行统计与分类金额 |
| [19.2](#op-budget) | PUT | `/trips/{tripId}/budget` | 修改旅行预算 |
| [19.3](#op-expenses) | GET | `/trips/{tripId}/expenses` | 按类别查询流水 |
| [19.4](#op-createexpense) | POST | `/trips/{tripId}/expenses` | 手动补记 |
| [19.5](#op-editexpense) | PUT | `/expenses/{expenseId}` | 修改已确认流水 |
| [19.6](#op-deleteexpense) | DELETE | `/expenses/{expenseId}` | 删除流水 |
| [20.1](#op-previewnav) | POST | `/trips/{tripId}/navigation/preview` | 试算各方式并预览 |
| [20.2](#op-startnav) | POST | `/trips/{tripId}/navigation` | 开始导航 |
| [20.3](#op-readnav) | GET | `/navigation/{navId}` | 刷新导航、步骤和路况 |
| [20.4](#op-offroute) | POST | `/navigation/{navId}/deviations` | 报告偏航并获取顺路建议 |
| [20.5](#op-navdecision) | POST | `/navigation/{navId}/actions` | 处理偏航、切换方式或结束 |
| [21.1](#op-addsamples) | POST | `/trips/{tripId}/track-samples` | 追加定位或手动打卡 |
| [21.2](#op-buildtrack) | POST | `/trips/{tripId}/tracks` | 生成实际路线 |
| [21.3](#op-gettrack) | GET | `/trips/{tripId}/tracks/current` | 查看实际路线与统计 |
| [21.4](#op-edittrack) | PUT | `/trips/{tripId}/tracks/current` | 手动调整实际路线 |
| [21.5](#op-routepreview) | POST | `/trips/{tripId}/route-previews` | 预览计划或实际路线图 |
| [21.6](#op-importmap) | POST | `/trips/{tripId}/route-imports` | 确认导入透明路线图 |
| [22.1](#op-publish) | PUT | `/community/publication` | 公开手帐或撤回公开 |
| [22.2](#op-publication) | GET | `/journals/{id}/publication` | 查询作者发布状态 |
| [22.3](#op-feed) | GET | `/community/posts` | 查询完整手帐信息流 |
| [22.4](#op-postdetail) | GET | `/community/posts/{postId}` | 查看与分享完整手帐 |
| [22.5](#op-reaction) | PUT | `/community/posts/{postId}/reaction` | 点赞、收藏或取消 |
| [22.6](#op-flagpost) | POST | `/community/posts/{postId}/reports` | 举报公开内容 |
| [22.7](#op-reviewpost) | POST | `/internal/posts/{postId}/review` | 审核或下架作品（内部） |
| [23.1](#op-sharepreview) | POST | `/share-previews` | 预览导出并复制摘要 |
| [23.2](#op-makeshare) | POST | `/share-packages` | 生成导出文件 |
| [24.1](#op-live) | GET | `/health/live` | 存活检查 |
| [24.2](#op-ready) | GET | `/health/ready` | 就绪检查 |

## 1.7 联调前需要确认的设计值

| 项目 | 本稿采用的约定 | 确认方 |
| --- | --- | --- |
| 环境和身份 | 环境地址、可用用户令牌、内部服务凭证由团队提供。示例域名不可调用。 | 后端 |
| 规划 | 暂按 1～30 天、计划步行或驾车，实时导航另支持骑行和公交，重排成功直接替换当前方案，失败保留旧版。 | 产品 / 后端 |
| 生图 | 单任务输出 1 张，图生图使用 1 张参考图。模型和高德服务的密钥均由后端保管，实际模型 ID、授权、限额及超时按部署配置确定。 | 后端 |
| 文件 | 建议单文件图片 20 MiB、录音 50 MiB、视频 200 MiB，返回的 maxSize 为字节数。分片策略由服务端选择。 | 前后端 |
| 编辑和导出 | 按块顺序全量保存，版本冲突禁止自动覆盖。相册用 PNG，其他格式见 23 章，超长内容分图。 | 产品 / 前后端 |
| 测评 | 仅使用获授权样本。测试样本留存期限、查看范围及清理规则在接入前确认。 | 后端 / 项目负责人 |

以上为本稿为便于联调提出的设计约定。路径、枚举、数值上限和超时策略尚待团队评审，不代表已有线上能力。

<a id="s2"></a>
# 2. 通用请求与响应规范

## 2.1 基础信息与认证

请求使用 HTTPS 和 UTF-8。正文仅写相对路径，移动端以环境变量 baseUrl 拼接。内部测评与审核使用独立 internalBaseUrl，禁止在移动端打包内部凭证。OpenAPI 中的 .invalid 域名需替换。

| 请求头 | 必填 | 说明 |
| --- | --- | --- |
| Authorization | 按接口访问要求 | Bearer {token}。服务端解析账号，不接受客户端指定 userId。 |
| Content-Type | 有 JSON 请求体时 | application/json。对象存储直传另按凭证指定。 |
| X-Request-Id | 是 | 单次请求唯一标识，重试换新，例 `req_7b12` |
| X-Client | 是 | 客户端名称与版本，例 `ios-1.0.0` |
| X-Device-Id | 是 | 应用安装实例标识，内部服务用实例标识，例 `inst_01` |
| X-API-Version | 否 | 契约版本，默认 v1，例 `v1` |
| Idempotency-Key | 写操作 | 同一写操作网络重试不变，不同操作换新，例 `action_002` |

**完整请求示例**

```http
POST /trips HTTP/1.1
Host: api.example.invalid
Authorization: Bearer {userToken}
Content-Type: application/json
X-Request-Id: req_7b12
X-Client: ios-1.0.0
X-Device-Id: inst_01
X-API-Version: v1
Idempotency-Key: action_002

{
  "destination": "大理",
  "startDate": "2026-12-25",
  "days": 1,
  "preferences": [
    "人文",
    "慢游"
  ],
  "travelers": 2
}
```

## 2.2 统一响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_plan_01",
    "taskType": "plan",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

| 字段 | 类型 | 规则 |
| --- | --- | --- |
| code | Integer | 0 表示本次 HTTP 操作成功。非零查第 3 章。 |
| message | String | 面向用户的简短提示，不包含上游原始报文。 |
| data | Object / null | 业务成功时为具体对象，请求失败固定为 null。 |
| traceId | String | 回显 X-Request-Id。请求头缺失时由后端生成。 |
| timestamp | Long | 服务端 Unix 时间戳，单位秒。 |

服务端成功接收任务时使用 HTTP 200 和 code=0。查询成功仍需判断 status。下文各接口给出请求及完整响应示例，字段定义可点击类型名查看。

## 2.3 分页、标识与单位

| 约定 | 规则 |
| --- | --- |
| 分页请求 | pageNum 从 1 开始，默认 1。pageSize 默认 10，最大 50，超限返回 10001。 |
| 分页响应 | list、total、pageNum、pageSize、pages。pages 为总数除以每页数量后向上取整。空集合为 []，空库 pages=0。越界页返回空数组和真实总数。 |
| 稳定排序 | 旅行及手帐默认按更新时间降序，相同时间按资源 ID 降序。素材按创建时间及 ID 降序。 |
| 标识与空值 | ID 为不透明字符串，1～128 字符。所有 Path 参数必填。字段名用小驼峰。可省略字段只在标注可空时接受 null。 |
| 时间与地理 | 时间戳单位秒，日历日期 YYYY-MM-DD，按目的地当地日期计算。坐标用 GCJ02 的 lng 和 lat，距离米，交通时长秒，停留分钟，音视频时长毫秒。 |
| 请求示例 | Query 中文以可读文本展示，发送时做 URL 编码。ID、地址和媒体元信息为示例，请使用上一步实际返回值。 |

## 2.4 重试、并发与访问控制

1. 所有写操作都要带 Idempotency-Key。运维探针免公共请求头。GET 和声明为只读的 POST 无需此请求头。服务端按身份、方法、路径和幂等键关联请求，先判重再执行版本检查。建议保留 24 小时。同键同内容返回同一业务结果或原任务编号，不重复计费或入库。相同键不同内容返回 10004。
2. 网络中断时保留原操作键并换新的 X-Request-Id。明确失败后用户主动重试，用新操作键。限流优先读取 Retry-After。禁止自动连续重发生成请求。
3. 旅行、任务、素材、手帐和导出文件都按当前账号校验归属，关联的对象必须属于同一旅行。跨账号资源按不存在处理。内部测评另校验样本授权。
4. 文件私有保存，临时访问地址不作永久引用。客户端按账号隔离缓存，退出时清理。普通日志只留 traceId、任务编号、耗时、状态和脱敏原因，不记录密钥、完整链接、原始提示词或媒体内容。

<a id="s3"></a>
# 3. 错误码字典

业务错误码为五位整数。HTTP 列标记“—”时，错误仅出现在异步任务的 data.errorCode 中。地图、输入审核和版本冲突等同步错误若发生在任务已受理之后，也通过任务终态返回，轮询本身仍为 HTTP 200。

| code | HTTP | 含义 | 客户端处理 |
| --- | --- | --- | --- |
| 10001 | 400 | 参数格式、枚举或条件不合法 | 标出问题字段并修正 |
| 10002 | 400 | 缺少必填参数 | 补齐参数 |
| 10003 | 429 | 请求过于频繁 | 按 Retry-After 秒数等待 |
| 10004 | 409 | 幂等键已用于不同请求 | 核对本地操作记录 |
| 10401 | 401 | 登录缺失或失效 | 保留草稿，重新登录 |
| 10403 | 403 | 无权访问该接口 | 禁止自动重试 |
| 10404 | 404 | 资源或路由不存在 | 检查地址和归属 |
| 10500 | 500 | 服务内部异常 | 保留 traceId，稍后重试 |
| 10503 | 503 | 服务暂不可用 | 延迟重试 |
| 40001 | 400 | 验证码无效或已过期 | 重新获取验证码 |
| 40002 | 409 | 协议版本已更新 | 获取最新版本并再次同意 |
| 40003 | 401 | 刷新凭证失效 | 清理本地会话并重新登录 |
| 40004 | 403 | 敏感操作未确认 | 要求本人再次验证 |
| 40005 | 403 | 游客权限不足 | 引导登录 |
| 40006 | 409 | 资料版本已变更 | 重新读取个人资料 |
| 51001 | 404 | 景点不存在 | 重新搜索并选择 |
| 51002 | 429 | 高德请求限流 | 按建议时间等待 |
| 51003 | 502 | 高德请求失败或结果异常 | 保留现有路线，稍后重试 |
| 51004 | 504 | 高德调用超时 | 保留旧方案并重试 |
| 51005 | 422 | 当前交通方式无可用路线 | 更换方式或调整景点 |
| 52001 | 404 | 旅行不存在 | 刷新旅行列表 |
| 52002 | 409 | 旅行或行程版本过期 | 读回最新版本后确认改动 |
| 52003 | 409 | 该旅行已有规划任务运行 | 继续查询原任务 |
| 52004 | 422 | 行程节点、天数或约束不合法 | 检查日序、重复节点和停留时长 |
| 52005 | — | 规划流程失败 | 保留旧方案，调整需求后再试 |
| 52006 | 409 | 旅行状态不允许此操作 | 刷新当前旅行 |
| 53001 | 400 | 不支持的文件类型 | 更换文件格式 |
| 53002 | 413 | 文件过大 | 压缩后重新申请 |
| 53003 | 409 | 上传会话无效或文件不匹配 | 保留本地文件，重新申请 |
| 53004 | 409 | 分片缺失或校验失败 | 续签并补传缺片 |
| 53005 | 422 | 合并后文件校验失败 | 检查原件再上传 |
| 53006 | 503 | 素材登记失败 | 保留会话并重试确认 |
| 53007 | 404 | 素材不存在 | 保留占位，重新选择 |
| 53008 | 409 | 素材版本冲突 | 刷新详情后再修改 |
| 53009 | 409 | 媒体仍被引用 | 查询引用并处理关联 |
| 53010 | 422 | 实况媒体配对失败 | 检查静态图与视频 |
| 60001 | 400 | 生图参数组合无效 | 检查模式和输入 |
| 60002 | — | AI 任务超时 | 先查终态，用户确认后重试 |
| 60003 | — | 任务已取消 | 停止轮询 |
| 60004 | 409 | 任务已结束 | 读取最终结果 |
| 60005 | 400 | 原始提示词超出 300 字 | 缩短后提交 |
| 60007 | 404 | 任务不存在或不可访问 | 核对任务 ID |
| 60008 | 400 | 参考图不可用 | 选择本旅行已上传的图片 |
| 60009 | 422 | 风格或服务不支持当前模式 | 刷新风格或调整输入 |
| 60010 | 422 | 输入或结果未通过内容校验 | 调整提示词或参考图 |
| 60011 | — | 提示词润色或套用模板失败 | 保留原文，稍后重试 |
| 60012 | — | 生图服务限流 | 按 retryAfterSec 等待 |
| 60013 | — | 生图供应商调用失败 | 提示稍后重试 |
| 60014 | — | 生成图片存储失败 | 后端先补存，避免重复生成 |
| 60015 | 409 | 当前任务不可评分 | 只对成功样本评分 |
| 61001 | 422 | 缺少明确操作指令 | 仅保存记录，等待用户指令 |
| 61002 | 409 | 确认请求失效或已处理 | 刷新助手历史 |
| 61003 | 409 | 记录尚未整理或源版本过期 | 先整理或重新预览 |
| 61004 | 422 | 没有符合条件的记录 | 重新选择日期范围 |
| 61005 | — | 解析未完成 | 保留原始记录，重试失败项 |
| 61006 | — | 手帐生成失败 | 保留已编辑版本后重试 |
| 62001 | 422 | 金额、币种或分摊不明确 | 补充信息并确认 |
| 62002 | 409 | 账本版本过期 | 读取最新流水后再提交 |
| 62003 | 422 | 币种不一致 | 按本次旅行币种记账 |
| 63001 | 403 | 缺少定位授权 | 允许手动查看，不采集位置 |
| 63002 | 409 | 导航会话过期或方案已变化 | 按最新版重建会话 |
| 63003 | 422 | 轨迹不足 | 补充打卡点或手动绘制 |
| 63004 | — | 轨迹生成失败 | 保留采样并重试 |
| 63005 | 409 | 路线版本冲突 | 重新加载并确认 |
| 70001 | 400 | 手帐结构非法 | 检查块类型、顺序和内容 |
| 70002 | 409 | 手帐版本冲突 | 保留本地草稿，读回后确认 |
| 70003 | 400 | 导出参数有误 | 检查手帐是否为空 |
| 70004 | — | 导出渲染失败 | 保留手帐后重试 |
| 70005 | 422 | 模板版本不可用 | 重新选择模板 |
| 70006 | 422 | 素材引用无效或类型不符 | 重新绑定对应素材 |
| 70007 | 404 | 手帐不存在 | 刷新列表 |
| 70008 | 404 | 导出任务不存在 | 核对 exportId |
| 70009 | 410 | 导出文件已清理 | 重新创建导出 |
| 70010 | 409 | 导出已结束 | 读取最终结果 |
| 70011 | — | 导出已取消 | 停止轮询 |
| 70012 | — | 导出超时 | 允许重新导出 |
| 71001 | 409 | 公开状态或作品快照已变化 | 读取最新版 |
| 71002 | 422 | 内容未通过公开检查 | 修改后重新提交 |
| 71003 | 404 | 作品未公开或已撤回 | 退出详情并刷新列表 |
| 71004 | 410 | 预览或导出资源已过期 | 重新生成预览或导出文件 |
| 71005 | — | 导出包生成失败 | 重试任务，不重复发布 |

## 3.1 请求失败示例 · HTTP 409

```json
{
  "code": 70002,
  "message": "手帐版本已更新，请先读取最新版本",
  "data": null,
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

## 3.2 查询成功但生成失败 · HTTP 200

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_img_01",
    "tripId": "tr_01",
    "taskType": "image",
    "status": "failed",
    "progress": 65,
    "errorCode": 60012,
    "errorMessage": "生图服务暂时繁忙，请稍后重试",
    "retryAfterSec": 30,
    "result": null,
    "createdAt": 1797811140,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s4"></a>
# 4. 旅行档案

先建立旅行，再提交规划或上传素材。工作台用 15.2 切换默认旅行，服务端每次仍按显式 tripId 校验。

<a id="op-createtrip"></a>
## 4.1 创建旅行

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只保存表单信息。创建时 version=1、planVersion=0，首次规划见 6.1。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Trip](#model-trip) · 旅行档案 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**请求体**　[TripInput](#model-tripinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `destination` | String | 是 | 目的地城市或地区。1～80 字符 |
| `startDate` | Date / null | 否 | 当地出发日期，未定可省略或传 null |
| `days` | Integer | 是 | 行程天数。1～30 |
| `preferences` | Array&lt;String&gt; | 否 | 偏好标签，默认空数组。0～10 项，每项最多 30 字符 |
| `travelers` | Integer | 否 | 同行总人数，含本人。默认 `1`，1～99 |

**请求示例**

```http
POST /trips

{
  "destination": "大理",
  "startDate": "2026-12-25",
  "days": 1,
  "preferences": [
    "人文",
    "慢游"
  ],
  "travelers": 2
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tripId": "tr_01",
    "destination": "大理",
    "startDate": "2026-12-25",
    "days": 1,
    "preferences": [
      "人文",
      "慢游"
    ],
    "travelers": 2,
    "endDate": "2026-12-25",
    "version": 1,
    "planVersion": 0,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "status": "draft",
    "activeTaskId": null,
    "materialCount": 0,
    "journalCount": 0
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-listtrips"></a>
## 4.2 查询我的旅行

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按登录用户隔离。列表不含每日节点、折线及素材。 历史卡片另返回 materialCount、journalCount、status。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [TripPage](#model-trippage) · 旅行分页 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | String | 否 | 按更新时间排序。`update_desc` / `update_asc`，默认 `update_desc` |

**请求示例**

```http
GET /trips?pageNum=1&pageSize=10&sort=update_desc
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "tripId": "tr_01",
        "destination": "大理",
        "startDate": "2026-12-25",
        "days": 1,
        "preferences": [
          "人文",
          "慢游"
        ],
        "travelers": 2,
        "endDate": "2026-12-25",
        "version": 1,
        "planVersion": 0,
        "createdAt": 1797811140,
        "updatedAt": 1797811200,
        "status": "draft",
        "activeTaskId": null,
        "materialCount": 0,
        "journalCount": 0
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-edittrip"></a>
## 4.3 修改未规划的旅行

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只允许尚无方案且无运行中规划任务的旅行。已有方案须走 6.3。 修改与当前版本必须匹配。 |
| 请求方式 | `PUT` |
| 接口地址 | `/trips/{tripId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Trip](#model-trip) · 旅行档案 |
| 业务错误码 | 40005、52001、52002、52003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[EditTrip](#model-edittrip)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前旅行版本。≥ 1 |
| `requirements` | [TripInput](#model-tripinput) | 是 | 完整需求 |

**请求示例**

```http
PUT /trips/tr_01

{
  "version": 1,
  "requirements": {
    "destination": "大理",
    "startDate": "2026-12-25",
    "days": 1,
    "preferences": [
      "人文",
      "慢游"
    ],
    "travelers": 2
  }
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tripId": "tr_01",
    "destination": "大理",
    "startDate": "2026-12-25",
    "days": 1,
    "preferences": [
      "人文",
      "慢游"
    ],
    "travelers": 2,
    "endDate": "2026-12-25",
    "version": 2,
    "planVersion": 0,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "status": "draft",
    "activeTaskId": null
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s5"></a>
# 5. 高德地图服务

后端把高德返回值转换为统一景点和路线结构。坐标、距离和耗时样例仅用于联调，不代表实测路线。景点搜索无命中返回成功空页，路线不可达单独报错。地图服务配置与密钥由后端管理。

<a id="op-searchpois"></a>
## 5.1 按关键词查景点位置

| 项 | 内容 |
| --- | --- |
| 接口说明 | 用户选中候选项后保存 poiId，禁止把同名景点按名称合并。 |
| 请求方式 | `GET` |
| 接口地址 | `/map/pois` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [PoiPage](#model-poipage) · 景点分页 |
| 业务错误码 | 40005、51001、51002、51003、51004，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `keyword` | query | String | 是 | 景点名称或关键词。1～60 字符 |
| `city` | query | String | 是 | 限定城市。1～80 字符 |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |

**请求示例**

```http
GET /map/pois?keyword=古城南门&city=大理&pageNum=1&pageSize=10
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "poiId": "poi_01",
        "name": "大理古城南门",
        "city": "大理",
        "address": "大理古城南侧",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.164,
          "lat": 25.694
        }
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-nearbypois"></a>
## 5.2 查找附近景点

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按 distanceM 升序，距离相同按 poiId 排序。未授予定位权限时允许使用用户选定的地图中心。 |
| 请求方式 | `GET` |
| 接口地址 | `/map/pois/nearby` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [PoiPage](#model-poipage) · 景点分页 |
| 业务错误码 | 40005、51001、51002、51003、51004，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `lng` | query | Number | 是 | 经度。-180～180 |
| `lat` | query | Number | 是 | 纬度。-90～90 |
| `radiusM` | query | Integer | 否 | 半径，米。默认 `1000`，1～5000 |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |

**请求示例**

```http
GET /map/pois/nearby?lng=100.164&lat=25.694&radiusM=1000&pageNum=1&pageSize=10
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "poiId": "poi_02",
        "name": "五华楼",
        "city": "大理",
        "address": "大理古城内",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.166,
          "lat": 25.689
        },
        "distanceM": 591
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getroute"></a>
## 5.3 计算两景点间的路线

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只做预览，不覆盖已保存的行程。重排后的持久化路线以规划任务成功结果为准。 |
| 请求方式 | `POST` |
| 接口地址 | `/map/routes` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Segment](#model-segment) · 两点间路线 |
| 业务错误码 | 40005、51001、51002、51003、51004、51005，另见[通用错误码](#s3) |

**请求体**　[RouteInput](#model-routeinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `fromPoiId` | String | 是 | 起点 |
| `toPoiId` | String | 是 | 终点，与起点不同 |
| `mode` | String | 是 | 交通方式。`walk` / `drive` |

**请求示例**

```http
POST /map/routes

{
  "fromPoiId": "poi_01",
  "toPoiId": "poi_02",
  "mode": "walk"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "fromPoiId": "poi_01",
    "toPoiId": "poi_02",
    "mode": "walk",
    "distanceM": 750,
    "durationSec": 600,
    "coordinateSystem": "GCJ02",
    "polyline": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s6"></a>
# 6. 行程生成与重排

固定流程为校验旅行需求 → 匹配景点 → 按天分组 → 计算相邻节点间的高德路线 → 校验整份结果 → 按版本一次性保存。输入只接受结构化表单。每趟旅行同一时刻仅允许一个规划任务。地图按日绘制，相邻两天不连线。

**版本示例**　创建旅行得到 (version=1, planVersion=0)。首次生成成功变为 (2,1)，按 6.3 示例重排成功变为 (3,2)。需求、节点、路线和版本在同一事务提交。调整失败时恢复上次成功版，未提交的用户改动保留在客户端。

<a id="op-startplan"></a>
## 6.1 生成首版行程

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只允许 planVersion=0，已有方案时返回 52002。收到任务回执后按 7.1 查询。任务成功返回完整旅行和方案。失败时保留旅行表单。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/plans/generate` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、52001、52002、52003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[PlanInput](#model-planinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `mode` | String | 是 | 交通方式。`walk` / `drive` |

**请求示例**

```http
POST /trips/tr_01/plans/generate

{
  "version": 1,
  "mode": "walk"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_plan_01",
    "taskType": "plan",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-gettrip"></a>
## 6.2 读取旅行和完整行程

| 项 | 内容 |
| --- | --- |
| 接口说明 | 包括原始需求、日期、偏好、每日节点及折线。规划中仍返回上一份已提交方案，首次规划中只返回 trip。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [TripDetail](#model-tripdetail) · 旅行和当前方案 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求示例**

```http
GET /trips/tr_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "trip": {
      "tripId": "tr_01",
      "destination": "大理",
      "startDate": "2026-12-25",
      "days": 1,
      "preferences": [
        "人文",
        "慢游"
      ],
      "travelers": 2,
      "endDate": "2026-12-25",
      "version": 2,
      "planVersion": 1,
      "createdAt": 1797811140,
      "updatedAt": 1797811200,
      "status": "active",
      "materialCount": 0,
      "journalCount": 0
    },
    "plan": {
      "planId": "pl_01",
      "planVersion": 1,
      "mode": "walk",
      "days": [
        {
          "day": 1,
          "date": "2026-12-25",
          "theme": "古城漫步",
          "stops": [
            {
              "stopId": "st_01",
              "poi": {
                "poiId": "poi_01",
                "name": "大理古城南门",
                "city": "大理",
                "address": "大理古城南侧",
                "coordinateSystem": "GCJ02",
                "location": {
                  "lng": 100.164,
                  "lat": 25.694
                }
              },
              "activity": "游览古城南门",
              "stayMin": 30
            },
            {
              "stopId": "st_02",
              "poi": {
                "poiId": "poi_02",
                "name": "五华楼",
                "city": "大理",
                "address": "大理古城内",
                "coordinateSystem": "GCJ02",
                "location": {
                  "lng": 100.166,
                  "lat": 25.689
                }
              },
              "activity": "登楼观景",
              "stayMin": 30
            }
          ],
          "segments": [
            {
              "fromPoiId": "poi_01",
              "toPoiId": "poi_02",
              "mode": "walk",
              "distanceM": 750,
              "durationSec": 600,
              "coordinateSystem": "GCJ02",
              "polyline": [
                {
                  "lng": 100.164,
                  "lat": 25.694
                },
                {
                  "lng": 100.166,
                  "lat": 25.689
                }
              ]
            }
          ]
        }
      ],
      "updatedAt": 1797811200
    }
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-replan"></a>
## 6.3 修改行程并重算

| 项 | 内容 |
| --- | --- |
| 接口说明 | 传 schedule 时必须包含全部日序且至少有一个节点，严格保留用户顺序，允许增删、跨日拖拽和修改停留时间，重算受影响的路段。仅传 requirements 时按新需求重生成，二者都省略时沿用原节点重算交通方式。提交前与落库时均校验双版本，过期任务不得回写。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/plans/replan` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、51001、52001、52002、52003、52004，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[ReplanInput](#model-replaninput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前旅行 version。≥ 1 |
| `planVersion` | Integer | 是 | 当前方案版本。≥ 1 |
| `mode` | String | 是 | 新的交通方式。`walk` / `drive` |
| `requirements` | [TripInput](#model-tripinput) | 否 | 改变偏好、日期、人数或天数时传整份需求，目的地不可改 |
| `schedule` | Array&lt;[DayEdit](#model-dayedit)&gt; | 否 | 手动调整时传全部天，遗漏节点即删除。1～30 项 |

**请求示例**

```http
POST /trips/tr_01/plans/replan

{
  "version": 2,
  "planVersion": 1,
  "mode": "walk",
  "schedule": [
    {
      "day": 1,
      "theme": "古城慢游",
      "stops": [
        {
          "stopId": "st_02",
          "poiId": "poi_02",
          "activity": "登楼观景",
          "stayMin": 40
        },
        {
          "stopId": "st_01",
          "poiId": "poi_01",
          "activity": "游览南门",
          "stayMin": 30
        }
      ]
    }
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_replan_01",
    "taskType": "replan",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s7"></a>
# 7. 异步任务

规划、生图、整理、AI 手帐、轨迹和分享包统一按 taskId 轮询，前 3 次每 2 秒查询，后续每 5 秒。仅系统相册使用独立 exportId。断网保留任务编号，恢复后先查询。

| 任务类型 | result 中的分支 | 成功结构 | 常见失败码 |
| --- | --- | --- | --- |
| plan / replan | planResult | [TripDetail](#model-tripdetail) | 51001～51005、52002、52004、52005、60002 |
| image | imageResult | [ImageResult](#model-imageresult) | 60002、60008～60014 |
| organize | organizeResult | [Organized](#model-organized) | 61005 |
| journal | journalResult | [DraftResult](#model-draftresult) | 61006 |
| track | trackResult | [Track](#model-track) | 63004 |
| package | packageResult | [PackageResult](#model-packageresult) | 71005 |
| account_export | account_exportResult | [PackageResult](#model-packageresult) | 71005 |

queued 排队，running 处理中，succeeded 成功，failed 失败，timeout 超时，cancelled 取消。仅成功有结果，其他状态 result=null。取消后丢弃迟到结果。查询成功不代表生成成功。失败后确认是否重试，重新提交来源操作并使用新键。

<a id="op-gettask"></a>
## 7.1 查询任务状态与结果

| 项 | 内容 |
| --- | --- |
| 接口说明 | 查询成功时 code=0，须继续判断 status 和 taskType。成功返回一个结果分支，映射见本章首表。终态停止轮询。新任务类型的处理沿用相同结构。 下载地址过期但文件存在时重新签发。导出文件已清理返回 71004，重新提交导出。 |
| 请求方式 | `GET` |
| 接口地址 | `/tasks/{id}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Task](#model-task) · 异步任务详情 |
| 业务错误码 | 40005、60007、71004、10404，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 任务 ID |

**请求示例**

```http
GET /tasks/task_img_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_img_01",
    "tripId": "tr_01",
    "taskType": "image",
    "status": "succeeded",
    "progress": 100,
    "errorCode": null,
    "errorMessage": null,
    "retryAfterSec": null,
    "result": {
      "imageResult": {
        "materialId": "m_ai_01",
        "url": "https://media.example.invalid/m_ai_01.png",
        "expireAt": 1797812100,
        "provider": "gemini",
        "styleId": "watercolor"
      }
    },
    "createdAt": 1797811140,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

行程任务成功时将 taskType 换为 plan 或 replan，result 只包含 planResult。该对象与 6.2 的完整 data 相同。配套 OpenAPI 已提供各类任务的成功样例及生图失败样例。

<a id="op-canceltask"></a>
## 7.2 取消未完成任务

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅排队或执行中可取消。已取消时重复请求返回同一终态。若成功提交抢先完成，返回 60004，再查详情。取消成功后丢弃迟到结果。 |
| 请求方式 | `POST` |
| 接口地址 | `/tasks/{id}/cancel` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Task](#model-task) · 异步任务详情 |
| 业务错误码 | 40005、60004、60007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 任务 ID |

**请求示例**

```http
POST /tasks/task_img_01/cancel
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_img_01",
    "tripId": "tr_01",
    "taskType": "image",
    "status": "cancelled",
    "progress": 25,
    "errorCode": 60003,
    "errorMessage": "任务已取消",
    "retryAfterSec": null,
    "result": null,
    "createdAt": 1797811140,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-recenttasks"></a>
## 7.3 找回进行中或历史任务

| 项 | 内容 |
| --- | --- |
| 接口说明 | 客户端丢失回执时先查本旅行最近任务，按更新时间降序。任务详情通过 7.1 获取。 账号数据导出任务按 14.11 回执单独保存在当前设备。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/tasks` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [TaskShortPage](#model-taskshortpage) · 任务分页 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `status` | query | String | 否 | 按状态过滤。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `taskType` | query | String | 否 | 按类型过滤。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |

**请求示例**

```http
GET /trips/tr_01/tasks?pageNum=1&pageSize=10&status=succeeded&taskType=image
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "taskId": "task_img_01",
        "taskType": "image",
        "status": "succeeded",
        "updatedAt": 1797811200
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s8"></a>
# 8. 文件直传与断点续传

上传分为申请会话、对象存储直传、完成登记三个步骤。这里采用后端签发临时 PUT 地址的方案，应用端不拼接签名。大文件按分片上传，可续签未完成分片。只有经过服务端核验并建立素材记录后才能删除本地待传副本。

**类型约定**　image 接受 jpg、jpeg、png、webp、heic，video 接受 mp4、mov，audio 接受 m4a、mp3、wav。对应示例 MIME 为 image/jpeg、video/mp4、audio/mp4。服务端以真实内容复核。分片上传请求不经过业务 API，不使用统一 JSON 响应。

<a id="op-getuploadticket"></a>
## 8.1 申请直传或恢复上传

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按返回的 offset 和 size 切片，以二进制 PUT 到 putUrl。每片成功后保存 ETag。续签时使用新幂等键和原 uploadId，文件属性保持不变。所有分片已上传时 parts=[]，直接确认。 头像用途传 tripId=null，其余必须有旅行 ID。语音、视频和照片都可作为暂存附件。 附件未整理前只可由原消息预览。 |
| 请求方式 | `POST` |
| 接口地址 | `/material-uploads` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Ticket](#model-ticket) · 直传凭证 |
| 业务错误码 | 40005、52001、53001、53002、53003，另见[通用错误码](#s3) |

**请求体**　[UploadInput](#model-uploadinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 所属旅行 ID |
| `type` | String | 是 | 媒体类型。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `ext` | String | 是 | 小写后缀，不带点。`jpg` / `jpeg` / `png` / `webp` / `mp4` / `mov` / `m4a` / `mp3` / `wav` / `heic` |
| `mimeType` | String | 是 | 应与文件实际类型匹配 |
| `size` | Long | 是 | 原始文件总字节数。≥ 1 |
| `uploadId` | String | 否 | 续传或续签时带原会话 ID，首次省略 |
| `purpose` | String | 否 | 主动存素材、助手附件或头像。附件先进入暂存区。。`library` / `attachment` / `avatar`，默认 `library` |

**请求示例**

```http
POST /material-uploads

{
  "tripId": "tr_01",
  "type": "image",
  "ext": "jpg",
  "mimeType": "image/jpeg",
  "size": 1048576
}
```

**单片直传示例**　按 parts 中指定的地址、头和字节范围发送，成功后保留响应头 ETag。

```http
PUT /put/part1 HTTP/1.1
Host: media.example.invalid
Content-Type: image/jpeg

<文件二进制内容>
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadId": "up_01",
    "key": "private/tr_01/up_01.jpg",
    "mode": "single",
    "expire": 1797812100,
    "maxSize": 20971520,
    "parts": [
      {
        "partNumber": 1,
        "offset": 0,
        "size": 1048576,
        "putUrl": "https://media.example.invalid/put/part1",
        "headers": {
          "Content-Type": "image/jpeg"
        }
      }
    ],
    "completed": []
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-confirmupload"></a>
## 8.2 确认上传并写入素材库

| 项 | 内容 |
| --- | --- |
| 接口说明 | 由 App 调用，必调。后端核对会话归属、分片、字节数、文件类型和对象存在性，必要时合并分片，再写元数据。uploadId 唯一，成功重放复用原 materialId。上传成功而登记失败时，仅重试确认。 purpose 从会话读取。avatar 返回 tripId=null。attachment 只登记私有临时引用，整理前不得按景点归类。 |
| 请求方式 | `POST` |
| 接口地址 | `/material-uploads/complete` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [MaterialDetail](#model-materialdetail) · 素材及原件地址 |
| 业务错误码 | 40005、51001、53001、53002、53003、53004、53005、53006，另见[通用错误码](#s3) |

**请求体**　[UploadDone](#model-uploaddone)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 所属旅行 ID |
| `uploadId` | String | 是 | 上传会话，绑定当前账号和旅行 |
| `key` | String | 是 | 服务端生成的对象键 |
| `type` | String | 是 | 与申请一致。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `size` | Long | 是 | 总字节数。≥ 1 |
| `parts` | Array&lt;[PartReceipt](#model-partreceipt)&gt; | 是 | 按编号升序回传全部分片回执。至少 1 项 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `tags` | Array&lt;String&gt; | 否 | 打卡标签，默认 []。0～10 项，每项最多 30 字符 |
| `capturedAt` | Long / null | 否 | 拍摄或录音时间，未知留空 |

**请求示例**

```http
POST /material-uploads/complete

{
  "tripId": "tr_01",
  "uploadId": "up_01",
  "key": "private/tr_01/up_01.jpg",
  "type": "image",
  "size": 1048576,
  "parts": [
    {
      "partNumber": 1,
      "etag": "etag-demo-01"
    }
  ],
  "poiId": "poi_01",
  "tags": [
    "古城打卡"
  ],
  "capturedAt": 1797809400
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "materialId": "m_01",
    "tripId": "tr_01",
    "poiId": "poi_01",
    "poiName": "大理古城南门",
    "tags": [
      "古城打卡"
    ],
    "type": "image",
    "source": "upload",
    "size": 1048576,
    "mimeType": "image/jpeg",
    "width": 1920,
    "height": 1080,
    "durationMs": null,
    "thumbnailUrl": "https://media.example.invalid/thumb/m_01.jpg",
    "thumbnailExpireAt": 1797812100,
    "capturedAt": 1797809400,
    "version": 1,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "url": "https://media.example.invalid/m_01.jpg",
    "expireAt": 1797812100,
    "processing": "pending",
    "usedInJournal": false
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getuploadstate"></a>
## 8.3 恢复上传进度

| 项 | 内容 |
| --- | --- |
| 接口说明 | 已登记直接读取素材。其余状态按 8.1 续传或 8.2 确认，过期会话需重新申请。 |
| 请求方式 | `GET` |
| 接口地址 | `/material-uploads/{uploadId}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [UploadState](#model-uploadstate) · 上传会话状态 |
| 业务错误码 | 40005、53003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `uploadId` | path | String | 是 | uploadId 路径标识 |

**请求示例**

```http
GET /material-uploads/up_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadId": "up_01",
    "status": "registered",
    "completed": [
      {
        "partNumber": 1,
        "etag": "etag-demo-01"
      }
    ],
    "materialId": "m_01"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s9"></a>
# 9. 按景点管理素材

以 tripId 隔离、poiId 分组，tags 保存打卡点位文字。未选景点的媒体进入未归类分组。行程移除某站时保留已有素材及景点快照。只在用户主动选取或上传时关联，后台不自动整理、插入手帐或公开。

**加载策略**　先查分组及第一页，只加载可见缩略图。接近列表末尾再取下一页。不预下载原视频，离屏暂停播放。以账号、materialId、version 和资源规格为缓存键。地址失效时重新获取一次，失败后保留占位与重试入口。

<a id="op-materialgroups"></a>
## 9.1 加载景点分组和数量

| 项 | 内容 |
| --- | --- |
| 接口说明 | “全部”使用 total，不重复计入 groups。总数与各组之和相等。空库返回 total=0、groups=[]。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/materials/groups` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Groups](#model-groups) · 素材分组统计 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `type` | query | String | 否 | 省略表示全部媒体。`image` / `video` / `audio` / `live_photo` |

**请求示例**

```http
GET /trips/tr_01/materials/groups?type=image
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "total": 1,
    "groups": [
      {
        "poiId": "poi_01",
        "poiName": "大理古城南门",
        "count": 1
      }
    ],
    "pendingCount": 1,
    "usedCount": 0
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-listmaterials"></a>
## 9.2 分页加载景点素材

| 项 | 内容 |
| --- | --- |
| 接口说明 | 不返回原图或播放地址。按 createdAt、materialId 双降序排列。翻页时按 materialId 去重，上传或改标签后刷新首屏和分组。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/materials` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [MaterialPage](#model-materialpage) · 素材分页 |
| 业务错误码 | 40005、51001、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `poiId` | query | String | 否 | 与 unassigned=true 互斥，均省略时查全部 |
| `unassigned` | query | Boolean | 否 | 仅查未归类。默认 `false` |
| `type` | query | String | 否 | 省略表示全部媒体。`image` / `video` / `audio` / `live_photo` |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |

**请求示例**

```http
GET /trips/tr_01/materials?poiId=poi_01&unassigned=false&type=image&pageNum=1&pageSize=10
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "materialId": "m_01",
        "tripId": "tr_01",
        "poiId": "poi_01",
        "poiName": "大理古城南门",
        "tags": [
          "古城打卡"
        ],
        "type": "image",
        "source": "upload",
        "size": 1048576,
        "mimeType": "image/jpeg",
        "width": 1920,
        "height": 1080,
        "durationMs": null,
        "thumbnailUrl": "https://media.example.invalid/thumb/m_01.jpg",
        "thumbnailExpireAt": 1797812100,
        "capturedAt": 1797809400,
        "version": 1,
        "createdAt": 1797811140,
        "updatedAt": 1797811200,
        "processing": "pending",
        "usedInJournal": false
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getmaterial"></a>
## 9.3 获取预览、播放或下载地址

| 项 | 内容 |
| --- | --- |
| 接口说明 | 点开素材、手帐可视区加载或临时地址过期时调用。录音与视频使用 url 播放，缩略图为空时先显示媒体占位。 |
| 请求方式 | `GET` |
| 接口地址 | `/materials/{id}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [MaterialDetail](#model-materialdetail) · 素材及原件地址 |
| 业务错误码 | 40005、53007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 素材 ID |

**请求示例**

```http
GET /materials/m_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "materialId": "m_01",
    "tripId": "tr_01",
    "poiId": "poi_01",
    "poiName": "大理古城南门",
    "tags": [
      "古城打卡"
    ],
    "type": "image",
    "source": "upload",
    "size": 1048576,
    "mimeType": "image/jpeg",
    "width": 1920,
    "height": 1080,
    "durationMs": null,
    "thumbnailUrl": "https://media.example.invalid/thumb/m_01.jpg",
    "thumbnailExpireAt": 1797812100,
    "capturedAt": 1797809400,
    "version": 1,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "url": "https://media.example.invalid/m_01.jpg",
    "expireAt": 1797812100,
    "processing": "pending",
    "usedInJournal": false
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-tagmaterial"></a>
## 9.4 调整素材归类

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只修改归类和标签，不替换文件。poiId=null 移到未归类，原手帐引用继续有效。 |
| 请求方式 | `PATCH` |
| 接口地址 | `/materials/{id}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Material](#model-material) · 素材摘要 |
| 业务错误码 | 40005、51001、53007、53008，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 素材 ID |

**请求体**　[MaterialUpdate](#model-materialupdate)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `poiId` | String / null | 是 | 景点 ID，null 代表未归类 |
| `tags` | Array&lt;String&gt; | 是 | 全量覆盖标签，[] 清空。0～10 项，每项最多 30 字符 |

**请求示例**

```http
PATCH /materials/m_01

{
  "version": 1,
  "poiId": "poi_01",
  "tags": [
    "古城南门",
    "日落"
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "materialId": "m_01",
    "tripId": "tr_01",
    "poiId": "poi_01",
    "poiName": "大理古城南门",
    "tags": [
      "古城南门",
      "日落"
    ],
    "type": "image",
    "source": "upload",
    "size": 1048576,
    "mimeType": "image/jpeg",
    "width": 1920,
    "height": 1080,
    "durationMs": null,
    "thumbnailUrl": "https://media.example.invalid/thumb/m_01.jpg",
    "thumbnailExpireAt": 1797812100,
    "capturedAt": 1797809400,
    "version": 2,
    "createdAt": 1797811140,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-pairlive"></a>
## 9.5 合并实况照片

| 项 | 内容 |
| --- | --- |
| 接口说明 | 核验配对后生成一个逻辑素材，源图和短视频不重复计数。详情 url 为静态图，使用 motionMaterialId 加载短片；不支持时退化为静态图。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/live-photos` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Material](#model-material) · 素材摘要 |
| 业务错误码 | 40005、53007、53010，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[LiveInput](#model-liveinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `stillId` | String | 是 | 已上传的静态照片 ID |
| `motionId` | String | 是 | 已上传的配对视频 ID |
| `pairKey` | String | 是 | 同一设备素材配对标识 |

**请求示例**

```http
POST /trips/tr_01/live-photos

{
  "stillId": "m_01",
  "motionId": "m_vid_01",
  "pairKey": "pair_01"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "materialId": "m_live_01",
    "tripId": "tr_01",
    "poiId": "poi_01",
    "poiName": "大理古城南门",
    "tags": [
      "古城打卡"
    ],
    "type": "live_photo",
    "source": "upload",
    "size": 1048576,
    "mimeType": "image/jpeg",
    "width": 1920,
    "height": 1080,
    "durationMs": null,
    "thumbnailUrl": "https://media.example.invalid/thumb/m_01.jpg",
    "thumbnailExpireAt": 1797812100,
    "capturedAt": 1797809400,
    "version": 1,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "processing": "pending",
    "usedInJournal": false,
    "motionMaterialId": "m_vid_01"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getuses"></a>
## 9.6 检查素材引用

| 项 | 内容 |
| --- | --- |
| 接口说明 | 删除前展示受影响的作品和记录，隐藏他人信息。 |
| 请求方式 | `GET` |
| 接口地址 | `/materials/{id}/references` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [References](#model-references) · 素材删除影响 |
| 业务错误码 | 40005、53007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 素材 ID |

**请求示例**

```http
GET /materials/m_01/references
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "journalIds": [
      "j_01"
    ],
    "recordIds": [
      "rec_01"
    ],
    "postIds": [],
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-removematerial"></a>
## 9.7 确认删除素材

| 项 | 内容 |
| --- | --- |
| 接口说明 | 先撤回公开引用并解除手帐绑定。未解除返回 53009。原始记录保留已删除占位，撤销后续访问并清理无引用文件。生成图按单个版本删除，不级联到原图。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/materials/{id}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、53007、53008、53009，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 素材 ID |
| `version` | query | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
DELETE /materials/m_01?version=1&decision=confirmed
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s10"></a>
# 10. AI 生图与风格

客户端只提交原始提示词、风格和可选参考图。服务端执行输入检查 → 大模型润色 → 套用指定版本的模板 → 调用供应商 → 保存图片文件和素材记录 → 回填任务。项目别名 doubao、gemini、openai_image2 分别指豆包、Gemini、OpenAI Image2。真实模型 ID、凭证及供应商参数均由部署配置决定。

**提示词处理**　润色时补足场景、光线、色调、构图和风格，保留用户明确给出的限制。模板只接受受控变量。图生图仅取当前用户明确选中的参考素材。输出写入对象存储后，将素材元信息、任务关联和资源键写入数据库，二者均成功再标记 succeeded。

<a id="op-getimagestyles"></a>
## 10.1 查询生图风格

| 项 | 内容 |
| --- | --- |
| 接口说明 | 列表为空时保留输入并提示暂不可用。styleId 与手帐排版模板 templateId 相互独立。 |
| 请求方式 | `GET` |
| 接口地址 | `/ai/images/styles` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Styles](#model-styles) · 风格列表 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /ai/images/styles
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "styleId": "watercolor",
        "name": "淡彩水彩",
        "examplePrompt": "傍晚的大理古城南门，暖色侧光，横向构图。",
        "modes": [
          "text_to_image",
          "image_to_image"
        ]
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-generateimage"></a>
## 10.2 提交文生图或图生图

| 项 | 内容 |
| --- | --- |
| 接口说明 | 图生图先按第 8 章登记参考图。每次生成一张，新建素材，永不覆盖原图。成功后可预览 url，用户点击插入才把 materialId 写入手帐。网络重试复用同一幂等键，主动再生成用新键。 |
| 请求方式 | `POST` |
| 接口地址 | `/ai/images/generate` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、51001、52001、53007、60001、60005、60008、60009、60010，另见[通用错误码](#s3) |

**请求体**　[GenerateImage](#model-generateimage)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `mode` | String | 是 | 文生图或图生图。`text_to_image` / `image_to_image` |
| `prompt` | String | 是 | 原始提示词，去掉首尾空白后不能为空。1～300 字符 |
| `styleId` | String | 是 | 来自风格列表 |
| `referenceMaterialId` | String | 条件 | 图生图必填一张本旅行图片，文生图必须省略 |
| `provider` | String | 否 | 可选服务别名，不指定由后端路由。`doubao` / `gemini` / `openai_image2` |
| `parentMaterialId` | String | 否 | 重新生成时传原生成图 ID，形成版本链 |

**请求示例**

```http
POST /ai/images/generate

{
  "tripId": "tr_01",
  "poiId": "poi_01",
  "mode": "image_to_image",
  "prompt": "保留古城门构图，把夕阳画成柔和的暖黄色。",
  "styleId": "watercolor",
  "referenceMaterialId": "m_01",
  "provider": "gemini"
}
```

**文生图请求体示例**

```json
{
  "tripId": "tr_01",
  "mode": "text_to_image",
  "styleId": "watercolor",
  "prompt": "傍晚的大理古城南门，暖色侧光，横向构图。"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_img_01",
    "taskType": "image",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s11"></a>
# 11. 提示词测评（仅后端内部）

使用独立内部凭证和授权测试样本，不在 App 暴露测评接口。每次运行保留原始输入、润色稿、最终提示词、模板和模型版本、参考素材、结果或错误、耗时。可按同一组任务 ID 并排比较，无需搭建运营后台。

<a id="op-compareprompts"></a>
## 11.1 按任务并排查看输入与结果

| 项 | 内容 |
| --- | --- |
| 接口说明 | 同一原图、原文和风格，固定其他条件，只改变待测的模板版本或供应商。失败样本也保留，用于对比失败率。 |
| 请求方式 | `GET` |
| 接口地址 | `/internal/prompt-evaluations` |
| 访问要求 | 内部岗位凭证 |
| 响应 data | [EvalList](#model-evallist) · 测评对照 |
| 业务错误码 | 60007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `taskIds` | query | String | 是 | 1～10 个不同的生图任务 ID，英文逗号分隔。1～1500 字符 |

**请求示例**

```http
GET /internal/prompt-evaluations?taskIds=task_img_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "taskId": "task_img_01",
        "mode": "image_to_image",
        "originalPrompt": "保留古城门构图，把夕阳画成柔和的暖黄色。",
        "polishedPrompt": "古城门居中，保留参考图透视，夕阳柔和，暖黄主调。",
        "finalPrompt": "淡彩水彩，古城门居中，保留参考图透视，夕阳柔和，暖黄主调。",
        "styleId": "watercolor",
        "templateVersion": "wc-v1",
        "provider": "gemini",
        "modelVersion": "demo-model-v1",
        "referenceMaterialId": "m_01",
        "status": "succeeded",
        "errorCode": null,
        "latencyMs": 8300,
        "materialId": "m_ai_01",
        "previewUrl": "https://media.example.invalid/m_ai_01.png",
        "expireAt": 1797812100,
        "score": {
          "relevance": 5,
          "styleMatch": 4,
          "quality": 4,
          "comment": "城门轮廓保留，天空颜色略深。"
        },
        "createdAt": 1797811140
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-scoreprompt"></a>
## 11.2 记录或更新人工评分

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅允许对成功的授权样本评分。1 分为明显不符，3 分为可用但需修改，5 分为可直接采用。每个任务保留一份当前评分，记录修改人和时间。 |
| 请求方式 | `PUT` |
| 接口地址 | `/internal/prompt-evaluations/{taskId}` |
| 访问要求 | 内部岗位凭证，必传 Idempotency-Key |
| 响应 data | [Score](#model-score) · 人工测评 |
| 业务错误码 | 60007、60015，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `taskId` | path | String | 是 | 任务 ID |

**请求体**　[Score](#model-score)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `relevance` | Integer | 是 | 画面与原意一致度。1～5 |
| `styleMatch` | Integer | 是 | 风格符合度。1～5 |
| `quality` | Integer | 是 | 清晰度和细节完整性。1～5 |
| `comment` | String | 否 | 可选评语。1～300 字符 |

**请求示例**

```http
PUT /internal/prompt-evaluations/task_img_01

{
  "relevance": 5,
  "styleMatch": 4,
  "quality": 4,
  "comment": "城门轮廓保留，天空颜色略深。"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "relevance": 5,
    "styleMatch": 4,
    "quality": 4,
    "comment": "城门轮廓保留，天空颜色略深。"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s12"></a>
# 12. 手帐模板与混合编辑

手帐是按顺序排列的内容块。客户端负责套用模板、录音、插入、删除与拖拽。服务端保存内容块和模板快照，导出时使用同一份排版规则。录音先按音频上传，AI 配图和普通照片都使用 image 块。

**块校验**　title、text、itinerary、observation、expense 使用 runs 表示正文，不能传 materialId。image、video、audio、route、live_photo 必须传对应类型的 materialId，可选 caption，不传 runs。换模板只改变默认样式，显式行内样式优先。提交版本冲突时保留本地草稿，读取最新版并让用户决定如何处理。

<a id="op-listtemplates"></a>
## 12.1 加载手帐模板

| 项 | 内容 |
| --- | --- |
| 接口说明 | 点击模板后用新默认样式重排，内容、素材引用和块顺序不变。预览不写库，确认后调用新建或全量保存。历史版本用于恢复已有作品。 |
| 请求方式 | `GET` |
| 接口地址 | `/journal-templates` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [TemplateList](#model-templatelist) · 可用模板 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /journal-templates
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "templateId": "tpl_clean",
        "templateVersion": 1,
        "name": "清简旅行志",
        "background": "#FFFFFF",
        "titleSize": 32,
        "textSize": 18,
        "textColor": "#213547",
        "gap": 16,
        "padding": 32
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-createjournal"></a>
## 12.2 新建混排手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 空白手帐传 blocks=[]。示例假设图片、录音和视频均已登记。新建后保存 journalId，后续编辑使用 PUT。 AI 生成草稿传 draftId。 |
| 请求方式 | `POST` |
| 接口地址 | `/journals` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [JournalAck](#model-journalack) · 手帐保存回执 |
| 业务错误码 | 40005、52001、61003、70001、70005、70006，另见[通用错误码](#s3) |

**请求体**　[JournalInput](#model-journalinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | Array&lt;[Block](#model-block)&gt; | 是 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `draftId` | String | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | Boolean | 否 | 以 AI 结果覆盖已有作品时必须为 true |

**请求示例**

```http
POST /journals

{
  "tripId": "tr_01",
  "title": "大理一日",
  "templateId": "tpl_clean",
  "templateVersion": 1,
  "blocks": [
    {
      "blockId": "b_00",
      "type": "title",
      "runs": [
        {
          "text": "大理的傍晚"
        }
      ]
    },
    {
      "blockId": "b_01",
      "type": "text",
      "runs": [
        {
          "text": "古城门前，夕阳刚好。",
          "bold": true,
          "color": "#305F63"
        }
      ]
    },
    {
      "blockId": "b_02",
      "type": "image",
      "materialId": "m_ai_01",
      "caption": "古城南门"
    },
    {
      "blockId": "b_03",
      "type": "video",
      "materialId": "m_vid_01",
      "caption": "城墙上的风"
    },
    {
      "blockId": "b_04",
      "type": "audio",
      "materialId": "m_aud_01",
      "caption": "街巷里的歌声"
    }
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "journalId": "j_01",
    "version": 1,
    "blockCount": 5,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-savejournal"></a>
## 12.3 保存整本手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 支持拖拽、插入、删除和换模板。提交完整 blocks 和当前 version，成功后版本加一。删除块不删除素材。只允许原 tripId，同一手帐串行提交。 覆盖已有作品时若带 draftId，必须另传 confirmOverwrite=true。 |
| 请求方式 | `PUT` |
| 接口地址 | `/journals/{id}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [JournalAck](#model-journalack) · 手帐保存回执 |
| 业务错误码 | 40005、61003、70001、70002、70005、70006、70007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 手帐 ID |

**请求体**　[JournalSave](#model-journalsave)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | Array&lt;[Block](#model-block)&gt; | 是 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `draftId` | String | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | Boolean | 条件 | 以 AI 结果覆盖已有作品时必须为 true |

**请求示例**

```http
PUT /journals/j_01

{
  "tripId": "tr_01",
  "title": "大理一日",
  "templateId": "tpl_clean",
  "templateVersion": 1,
  "blocks": [
    {
      "blockId": "b_00",
      "type": "title",
      "runs": [
        {
          "text": "大理的傍晚"
        }
      ]
    },
    {
      "blockId": "b_01",
      "type": "text",
      "runs": [
        {
          "text": "古城门前，夕阳刚好。",
          "bold": true,
          "color": "#305F63"
        }
      ]
    },
    {
      "blockId": "b_02",
      "type": "image",
      "materialId": "m_ai_01",
      "caption": "古城南门"
    },
    {
      "blockId": "b_03",
      "type": "video",
      "materialId": "m_vid_01",
      "caption": "城墙上的风"
    },
    {
      "blockId": "b_04",
      "type": "audio",
      "materialId": "m_aud_01",
      "caption": "街巷里的歌声"
    }
  ],
  "version": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "journalId": "j_01",
    "version": 2,
    "blockCount": 5,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-listjournals"></a>
## 12.4 查看旅行下的手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅列摘要，打开作品后再获取正文和媒体。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/journals` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [JournalSummaryPage](#model-journalsummarypage) · 手帐分页 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | String | 否 | 按更新时间排序。`update_desc` / `update_asc`，默认 `update_desc` |

**请求示例**

```http
GET /trips/tr_01/journals?pageNum=1&pageSize=10&sort=update_desc
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "journalId": "j_01",
        "version": 1,
        "blockCount": 5,
        "updatedAt": 1797811200,
        "tripId": "tr_01",
        "title": "大理一日"
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getjournal"></a>
## 12.5 恢复手帐编辑内容

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按模板快照和块顺序恢复。可视区按 materialId 调用 9.3，媒体加载失败保留块和重试按钮。 暂存附件未整理前禁止作为作品素材写入，生成路线块使用独立透明图片。 |
| 请求方式 | `GET` |
| 接口地址 | `/journals/{id}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Journal](#model-journal) · 可恢复的作品 |
| 业务错误码 | 40005、70007，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 手帐 ID |

**请求示例**

```http
GET /journals/j_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "journalId": "j_01",
    "version": 1,
    "blockCount": 5,
    "updatedAt": 1797811200,
    "tripId": "tr_01",
    "title": "大理一日",
    "templateId": "tpl_clean",
    "templateVersion": 1,
    "blocks": [
      {
        "blockId": "b_00",
        "type": "title",
        "runs": [
          {
            "text": "大理的傍晚"
          }
        ]
      },
      {
        "blockId": "b_01",
        "type": "text",
        "runs": [
          {
            "text": "古城门前，夕阳刚好。",
            "bold": true,
            "color": "#305F63"
          }
        ]
      },
      {
        "blockId": "b_02",
        "type": "image",
        "materialId": "m_ai_01",
        "caption": "古城南门"
      },
      {
        "blockId": "b_03",
        "type": "video",
        "materialId": "m_vid_01",
        "caption": "城墙上的风"
      },
      {
        "blockId": "b_04",
        "type": "audio",
        "materialId": "m_aud_01",
        "caption": "街巷里的歌声"
      }
    ],
    "template": {
      "templateId": "tpl_clean",
      "templateVersion": 1,
      "name": "清简旅行志",
      "background": "#FFFFFF",
      "titleSize": 32,
      "textSize": 18,
      "textColor": "#213547",
      "gap": 16,
      "padding": 32
    },
    "createdAt": 1797811140
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-removejournal"></a>
## 12.6 删除手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 先撤回公开版本，核对版本后解除媒体引用，保留原素材。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/journals/{id}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、70002、70007、71001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 手帐 ID |
| `version` | query | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
DELETE /journals/j_01?version=1&decision=confirmed
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s13"></a>
# 13. 导出到系统相册

系统相册按静态 PNG 图片交付，其他分享格式见第 23 章。服务端读取指定手帐版本，渲染并生成私有文件。移动端负责下载、请求系统相册写入权限并逐张保存。视频显示首帧和时长，录音显示标题和时长。原始音视频仍保留在素材库。

**完成判定**　只有系统相册写入回调成功才能提示“已保存到相册”。权限被拒时允许重新授权。多图部分失败时记录 exportId 和成功的 index，仅补存失败项，避免重复写入。失败、超时、取消分别检查 70004、70012、70011。

<a id="op-startexport"></a>
## 13.1 创建相册导出任务

| 项 | 内容 |
| --- | --- |
| 接口说明 | 先保存手帐，再按对应版本生成。空手帐不可导出。普通手帐返回一张图片，过长时按内容块边界分图。创建后继续编辑不影响本次快照。 |
| 请求方式 | `POST` |
| 接口地址 | `/album-exports` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [ExportAck](#model-exportack) · 导出受理回执 |
| 业务错误码 | 40005、70002、70003、70007，另见[通用错误码](#s3) |

**请求体**　[ExportInput](#model-exportinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

**请求示例**

```http
POST /album-exports

{
  "journalId": "j_01",
  "version": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "exportId": "exp_01",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getexport"></a>
## 13.2 查询导出并获取下载地址

| 项 | 内容 |
| --- | --- |
| 接口说明 | 轮询节奏同第 7 章。成功时按 files 顺序下载。地址过期后重新查询签发新地址，文件已清理则重新导出。 |
| 请求方式 | `GET` |
| 接口地址 | `/album-exports/{id}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Export](#model-export) · 导出任务详情 |
| 业务错误码 | 40005、70008、70009，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 导出 ID |

**请求示例**

```http
GET /album-exports/exp_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "exportId": "exp_01",
    "journalId": "j_01",
    "version": 1,
    "mimeType": "image/png",
    "status": "succeeded",
    "progress": 100,
    "errorCode": null,
    "errorMessage": null,
    "retryAfterSec": null,
    "files": [
      {
        "index": 1,
        "fileName": "大理一日-01.png",
        "downloadUrl": "https://media.example.invalid/exp_01/01.png",
        "expireAt": 1797812100,
        "fileSize": 842612
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-cancelexport"></a>
## 13.3 取消未完成导出

| 项 | 内容 |
| --- | --- |
| 接口说明 | 已取消可重复调用，其他终态返回 70010。取消不改变手帐或设备相册。 |
| 请求方式 | `POST` |
| 接口地址 | `/album-exports/{id}/cancel` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Export](#model-export) · 导出任务详情 |
| 业务错误码 | 40005、70008、70010，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 导出 ID |

**请求示例**

```http
POST /album-exports/exp_01/cancel
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "exportId": "exp_01",
    "journalId": "j_01",
    "version": 1,
    "mimeType": "image/png",
    "status": "cancelled",
    "progress": 25,
    "errorCode": 70011,
    "errorMessage": "任务已取消",
    "retryAfterSec": null,
    "files": []
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s14"></a>
# 14. 账号、协议与个人中心

从空环境开始，先获取有效协议，再创建游客会话或用手机号验证码登录。首次验证通过时创建账号。游客只读公开社区及协议，草稿仅在设备独立保存，正式登录后不自动合并。系统权限由手机端申请，服务端记录授权范围，不能代替系统授权。

<a id="op-policies"></a>
## 14.1 获取最新协议

| 项 | 内容 |
| --- | --- |
| 接口说明 | 应用首次启动及每次发现 40002 时调用。 |
| 请求方式 | `GET` |
| 接口地址 | `/policies` |
| 访问要求 | 免登录 |
| 响应 data | [Policies](#model-policies) · 生效协议 |
| 业务错误码 | 见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /policies
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "termsVersion": "terms-v1",
    "privacyVersion": "privacy-v1",
    "termsUrl": "https://media.example.invalid/terms",
    "privacyUrl": "https://media.example.invalid/privacy"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-sendcode"></a>
## 14.2 申请验证码

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按手机号、设备和来源限流，验证码不写入响应或日志。删除用途在最终提交时必须与当前账号手机号匹配。 |
| 请求方式 | `POST` |
| 接口地址 | `/auth/challenges` |
| 访问要求 | 免登录，必传 Idempotency-Key |
| 响应 data | [Challenge](#model-challenge) · 验证请求 |
| 业务错误码 | 见[通用错误码](#s3) |

**请求体**　[SendCode](#model-sendcode)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `phone` | String | 是 | 带国家码的手机号，示例不可用。1～20 字符 |
| `purpose` | String | 是 | 使用目的。`login` / `delete_account` |

**请求示例**

```http
POST /auth/challenges

{
  "phone": "+8600000000000",
  "purpose": "login"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "challengeId": "ch_01",
    "expireAt": 1797812100,
    "retryAfterSec": 60
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-verifylogin"></a>
## 14.3 注册或登录

| 项 | 内容 |
| --- | --- |
| 接口说明 | 同一手机号只对应一个账号。一次性验证成功后记录服务端同意时间与版本。 |
| 请求方式 | `POST` |
| 接口地址 | `/auth/sessions` |
| 访问要求 | 免登录，必传 Idempotency-Key |
| 响应 data | [Session](#model-session) · 会话 |
| 业务错误码 | 40001、40002，另见[通用错误码](#s3) |

**请求体**　[Login](#model-login)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `challengeId` | String | 是 | 登录验证流水 ID |
| `code` | String | 是 | 短信验证码，示例无效。1～10 字符 |
| `consent` | [Accept](#model-accept) | 是 | 同意当前协议 |

**请求示例**

```http
POST /auth/sessions

{
  "challengeId": "ch_01",
  "code": "000000",
  "consent": {
    "termsVersion": "terms-v1",
    "privacyVersion": "privacy-v1",
    "decision": "confirmed"
  }
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accountId": "a_01",
    "role": "user",
    "accessToken": "demo_access",
    "expireAt": 1797812100,
    "refreshToken": "demo_refresh",
    "isNew": true,
    "refreshExpireAt": 1800403200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-guest"></a>
## 14.4 进入游客模式

| 项 | 内容 |
| --- | --- |
| 接口说明 | 以设备为边界建立隔离的只读身份。 |
| 请求方式 | `POST` |
| 接口地址 | `/auth/guests` |
| 访问要求 | 免登录，必传 Idempotency-Key |
| 响应 data | [Session](#model-session) · 会话 |
| 业务错误码 | 40002，另见[通用错误码](#s3) |

**请求体**　[Accept](#model-accept)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `termsVersion` | String | 是 | 用户协议版本 |
| `privacyVersion` | String | 是 | 隐私政策版本 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /auth/guests

{
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accountId": "guest_01",
    "role": "guest",
    "accessToken": "demo_access",
    "expireAt": 1797812100,
    "refreshToken": null,
    "isNew": true,
    "refreshExpireAt": null
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-refresh"></a>
## 14.5 刷新登录状态

| 项 | 内容 |
| --- | --- |
| 接口说明 | 刷新令牌单次使用，返回新的凭证对。重复网络请求复用原操作键。 |
| 请求方式 | `POST` |
| 接口地址 | `/auth/refresh` |
| 访问要求 | 免登录，必传 Idempotency-Key |
| 响应 data | [Session](#model-session) · 会话 |
| 业务错误码 | 40003，另见[通用错误码](#s3) |

**请求体**　[Refresh](#model-refresh)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `refreshToken` | String | 是 | 当前刷新令牌 |

**请求示例**

```http
POST /auth/refresh

{
  "refreshToken": "demo_refresh"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accountId": "a_01",
    "role": "user",
    "accessToken": "demo_access",
    "expireAt": 1797812100,
    "refreshToken": "demo_refresh",
    "isNew": false,
    "refreshExpireAt": 1800403200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-logout"></a>
## 14.6 退出当前会话

| 项 | 内容 |
| --- | --- |
| 接口说明 | 撤销当前会话及其续期凭证，同时清理设备缓存。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/auth/sessions/current` |
| 访问要求 | 用户或游客令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
DELETE /auth/sessions/current
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-acceptpolicy"></a>
## 14.7 更新协议同意记录

| 项 | 内容 |
| --- | --- |
| 接口说明 | 保存账号、协议版本与服务端确认时间。用户拒绝时不默认为同意。 |
| 请求方式 | `POST` |
| 接口地址 | `/me/consents` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40002、40005，另见[通用错误码](#s3) |

**请求体**　[Accept](#model-accept)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `termsVersion` | String | 是 | 用户协议版本 |
| `privacyVersion` | String | 是 | 隐私政策版本 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/consents

{
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-me"></a>
## 14.8 读取当前账号

| 项 | 内容 |
| --- | --- |
| 接口说明 | 历史旅行读取 4.2。回复风格通过对话指令修改，设置页只读。 |
| 请求方式 | `GET` |
| 接口地址 | `/me` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Profile](#model-profile) · 个人中心 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /me
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accountId": "a_01",
    "profile": {
      "nickname": "小旅人",
      "avatarMaterialId": null,
      "cloudSync": false,
      "trackConsent": false
    },
    "replyStyle": "warm",
    "currentTripId": "tr_01",
    "acceptedAt": 1797811140,
    "termsVersion": "terms-v1",
    "privacyVersion": "privacy-v1",
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-updateme"></a>
## 14.9 更新资料和授权

| 项 | 内容 |
| --- | --- |
| 接口说明 | 关闭轨迹授权后立即停止接收新定位，手动打卡仍可用。关闭草稿同步不删除已上传内容。 |
| 请求方式 | `PUT` |
| 接口地址 | `/me` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Profile](#model-profile) · 个人中心 |
| 业务错误码 | 40005、40006、53007，另见[通用错误码](#s3) |

**请求体**　[PrefsWrite](#model-prefswrite)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `profile` | [Prefs](#model-prefs) | 是 | 整份资料，无需提交系统权限状态 |

**请求示例**

```http
PUT /me

{
  "version": 1,
  "profile": {
    "nickname": "小旅人",
    "avatarMaterialId": null,
    "cloudSync": false,
    "trackConsent": false
  }
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accountId": "a_01",
    "profile": {
      "nickname": "小旅人",
      "avatarMaterialId": null,
      "cloudSync": false,
      "trackConsent": false
    },
    "replyStyle": "warm",
    "currentTripId": "tr_01",
    "acceptedAt": 1797811140,
    "termsVersion": "terms-v1",
    "privacyVersion": "privacy-v1",
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-eraseaccount"></a>
## 14.10 确认注销账号

| 项 | 内容 |
| --- | --- |
| 接口说明 | 验证本人后冻结访问、撤回公开资源、撤销会话并提交关联数据清理作业。done 仅代表已受理。 |
| 请求方式 | `POST` |
| 接口地址 | `/me/deletion` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40004、40005，另见[通用错误码](#s3) |

**请求体**　[Erase](#model-erase)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `challengeId` | String | 是 | 注销专用验证流水 |
| `code` | String | 是 | 注销验证码。1～10 字符 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/deletion

{
  "challengeId": "ch_del",
  "code": "000000",
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-personaldownload"></a>
## 14.11 导出个人数据

| 项 | 内容 |
| --- | --- |
| 接口说明 | 导出本人资料、旅行、记录、账目、手帐及授权媒体清单，使用私有下载地址，账号导出任务无需 tripId。返回任务后按 7.1 查询，成功读取 result.account_exportResult。 |
| 请求方式 | `POST` |
| 接口地址 | `/me/data-exports` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**请求体**　[Confirm](#model-confirm)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/data-exports

{
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_account_export_01",
    "taskType": "account_export",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s15"></a>
# 15. 工作台、当前旅行与目的地推荐

旅行 ID 始终显式传递。切换当前旅行只改变默认上下文，不迁移数据；聊天、素材、账本、任务和路线全部按旅行隔离。无当前旅行时使用创建入口。

<a id="op-dashboard"></a>
## 15.1 加载首页

| 项 | 内容 |
| --- | --- |
| 接口说明 | 无数据时 recent=[]，省略 current。首页首屏只加载摘要。 |
| 请求方式 | `GET` |
| 接口地址 | `/home` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Home](#model-home) · 工作台 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /home
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "currentTripId": "tr_01",
    "current": {
      "trip": {
        "tripId": "tr_01",
        "destination": "大理",
        "startDate": "2026-12-25",
        "days": 1,
        "preferences": [
          "人文",
          "慢游"
        ],
        "travelers": 2,
        "endDate": "2026-12-25",
        "version": 1,
        "planVersion": 0,
        "createdAt": 1797811140,
        "updatedAt": 1797811200,
        "status": "draft",
        "activeTaskId": null,
        "materialCount": 0,
        "journalCount": 0
      },
      "materialCount": 3,
      "journalCount": 1,
      "spentMinor": 3800,
      "currency": "CNY"
    },
    "recent": []
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-choosetrip"></a>
## 15.2 切换当前旅行

| 项 | 内容 |
| --- | --- |
| 接口说明 | 切换后使旧的页面加载请求失效，后续请求显式使用新版 tripId。 |
| 请求方式 | `PUT` |
| 接口地址 | `/me/current-trip` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Home](#model-home) · 工作台 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**请求体**　[ChooseTrip](#model-choosetrip)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |

**请求示例**

```http
PUT /me/current-trip

{
  "tripId": "tr_01"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "currentTripId": "tr_01",
    "current": {
      "trip": {
        "tripId": "tr_01",
        "destination": "大理",
        "startDate": "2026-12-25",
        "days": 1,
        "preferences": [
          "人文",
          "慢游"
        ],
        "travelers": 2,
        "endDate": "2026-12-25",
        "version": 1,
        "planVersion": 0,
        "createdAt": 1797811140,
        "updatedAt": 1797811200,
        "status": "draft",
        "activeTaskId": null,
        "materialCount": 0,
        "journalCount": 0
      },
      "materialCount": 3,
      "journalCount": 1,
      "spentMinor": 3800,
      "currency": "CNY"
    },
    "recent": []
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-changetripstate"></a>
## 15.3 开始、结束或归档旅行

| 项 | 内容 |
| --- | --- |
| 接口说明 | 草稿可开始，进行中可结束，结束后存入生成作品可标记 journaled，结束或成册后可归档。仅归档不删除。 状态变更后旅行 version 加一，planVersion 不变。 |
| 请求方式 | `PATCH` |
| 接口地址 | `/trips/{tripId}/status` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Trip](#model-trip) · 旅行档案 |
| 业务错误码 | 40005、52002、52006，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[TripStatus](#model-tripstatus)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `status` | String | 是 | 目标状态。`draft` / `active` / `ended` / `journaled` / `archived` |

**请求示例**

```http
PATCH /trips/tr_01/status

{
  "version": 1,
  "status": "active"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tripId": "tr_01",
    "destination": "大理",
    "startDate": "2026-12-25",
    "days": 1,
    "preferences": [
      "人文",
      "慢游"
    ],
    "travelers": 2,
    "endDate": "2026-12-25",
    "version": 2,
    "planVersion": 0,
    "createdAt": 1797811140,
    "updatedAt": 1797811200,
    "status": "active",
    "activeTaskId": null
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-erasetrip"></a>
## 15.4 删除旅行数据

| 项 | 内容 |
| --- | --- |
| 接口说明 | 展示受影响作品数量并再次确认。撤销分享、停止任务、清空当前指针，异步清理仅本旅行引用的记录和文件。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/trips/{tripId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、52002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `version` | query | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
DELETE /trips/tr_01?version=1&decision=confirmed
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-recommend"></a>
## 15.5 按描述推荐目的地

| 项 | 内容 |
| --- | --- |
| 接口说明 | 修正标签或换一批时重新提交。选择后将结果填入 4.1，随后调用 6.1，不自动创建旅行。 推荐结果是估算。信息不足先补充输入；没有两个合适候选时返回 10503，不伪造评分。 |
| 请求方式 | `POST` |
| 接口地址 | `/destinations/recommendations` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Choices](#model-choices) · 推荐结果 |
| 业务错误码 | 10001、10503、40005，另见[通用错误码](#s3) |

**请求体**　[Ideas](#model-ideas)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `description` | String | 是 | 至少含时长、预算、偏好之一。1～500 字符 |
| `days` | Integer | 否 | 用户修正的天数。1～30 |
| `budgetMinor` | Integer | 否 | 用户预算，单位分。≥ 0 |
| `preferences` | Array&lt;String&gt; | 否 | 用户修正后优先采用的标签 |
| `exclude` | Array&lt;String&gt; | 否 | 换一批时排除已展示目的地 |

**请求示例**

```http
POST /destinations/recommendations

{
  "description": "5天，预算3000元，喜欢慢游和古城",
  "days": 5,
  "budgetMinor": 300000,
  "preferences": [
    "慢游",
    "古城"
  ],
  "exclude": []
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "parsed": {
      "description": "5天，预算3000元，喜欢慢游和古城",
      "days": 5,
      "budgetMinor": 300000,
      "preferences": [
        "慢游",
        "古城"
      ],
      "exclude": []
    },
    "list": [
      {
        "destination": "大理",
        "match": 90,
        "days": 5,
        "perPersonMinor": 250000,
        "tags": [
          "慢游",
          "古城"
        ],
        "reason": "古城和湖边可分日慢游"
      },
      {
        "destination": "丽江",
        "match": 85,
        "days": 5,
        "perPersonMinor": 270000,
        "tags": [
          "慢游",
          "古城"
        ],
        "reason": "古城街巷适合步行"
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s16"></a>
# 16. AI 助手、消息与原始记录

用户输入先持久化。记录“打车38元”只保存，明确说“记到账本”才走记账流程。上传成功只代表对象已保存，助手附件使用 attachment 用途，在明确整理前不进入正式素材分类。进入旅行前可发送创建旅行或推荐目的地指令。

**助手路由与写入规则**

| 意图 | 处理条件 | 客户端下一步 |
| --- | --- | --- |
| save | 先保存文字或附件，返回 pending 状态，不发起整理 | 保留 inputMessageId，展示回执 |
| style | 用户在对话内明确指定 warm、frugal 或 concise 的对应语气 | 展示确认；不提供独立切换按钮 |
| organize | 用户明确指示整理范围后提交同一指令对应的任务 | 有 task 时只查 7.1，无 task 时可在确认范围后调用 17.1 |
| expense | 明确要求入账且金额、时间、币种和分摊均明确才写入 | 有 pending 时走 16.3，完成后刷新 19.1 和 19.3 |
| create_trip / recommend | 无旅行时允许创建或按偏好推荐。建成返回 targetId | 回读工作台，推荐候选由用户选择 |
| replan / navigate | 只改用户明确指定的行程。涉及预订时返回待确认指令 | 重排成功后刷新 6.2；导航仍需授权 |
| generate | 仅引用已整理数据。无有效记录时返回整理引导 | 先预览，存在 task 时不重复发起，生成后确认再保存 |
| query / clarify | 查询不改变业务数据，信息不足先问缺失项 | 展示答案或使用 replyTo 继续补充 |

语音转写用于识别当前指令。未获明确指令不得在后台自动分类、自动记账、生成作品或公开。媒体预览按授权读取，未整理的 attachment 不计入正式素材分组。

<a id="op-sendmessage"></a>
## 16.1 发送图文、语音、视频或指令

| 项 | 内容 |
| --- | --- |
| 接口说明 | text 和非空 mediaIds 至少一项。按账号和 clientMessageId 去重。风格切换仅影响后续回复。收到明确指令才调用对应业务服务，返回已有任务 ID 时禁止客户端重复创建。 回执 inputMessageId 用于后续关联原指令。若有待确认信息，只返回 pending，不创建有副作用的任务。 |
| 请求方式 | `POST` |
| 接口地址 | `/assistant/messages` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Reply](#model-reply) · 助手处理结果 |
| 业务错误码 | 40005、52001、53007、61001，另见[通用错误码](#s3) |

**请求体**　[MessageInput](#model-messageinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 开启旅行前传 null，仅限创建或推荐 |
| `clientMessageId` | String | 是 | 客户端稳定消息 ID |
| `text` | String | 二选一 | 文字或指令。1～4000 字符 |
| `mediaIds` | Array&lt;String&gt; | 二选一 | 同旅行的媒体 ID 数组。0～20 项，每项最多 128 字符 |
| `recordedAt` | Long | 否 | 事件发生时间，Unix 秒 |
| `location` | [Point](#model-point) | 否 | 仅限已授权坐标 |
| `replyTo` | String | 否 | 补充信息时指向被追问的消息 |

**请求示例**

```http
POST /assistant/messages

{
  "tripId": "tr_01",
  "clientMessageId": "client_01",
  "text": "傍晚在古城门前听到一首歌。",
  "mediaIds": [
    "m_01"
  ],
  "recordedAt": 1797811140
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "intent": "save",
    "message": {
      "messageId": "msg_02",
      "role": "assistant",
      "text": "已保存到本次旅行，尚未整理。",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    },
    "replyStyle": "warm",
    "inputMessageId": "msg_01",
    "recordState": "pending"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

**另一种回执 · 用户明确要求整理后**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "intent": "organize",
    "message": {
      "messageId": "msg_02",
      "role": "assistant",
      "text": "正在按你的指令整理记录。",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    },
    "replyStyle": "warm",
    "inputMessageId": "msg_sort",
    "recordState": "processing",
    "task": {
      "taskId": "task_organize_01",
      "taskType": "organize",
      "status": "queued"
    },
    "target": "organization"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

**另一种回执 · 需要确认费用分摊**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "intent": "expense",
    "message": {
      "messageId": "msg_02",
      "role": "assistant",
      "text": "这笔 38 元的打车费由几人分摊？",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    },
    "replyStyle": "warm",
    "inputMessageId": "msg_bill",
    "recordState": "pending",
    "pending": {
      "commandId": "cmd_01",
      "summary": "将本次打车费用按两人均摊",
      "missingFields": [
        "splitCount"
      ],
      "expireAt": 1797812100
    }
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-history"></a>
## 16.2 分页读取聊天历史

| 项 | 内容 |
| --- | --- |
| 接口说明 | 默认按最新消息取页，单页内按时间正序展示。切换旅行只加载目标会话。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/messages` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [MessagePage](#model-messagepage) · 会话消息分页 |
| 业务错误码 | 40005、52001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |

**请求示例**

```http
GET /trips/tr_01/messages?pageNum=1&pageSize=10
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "messageId": "msg_01",
        "role": "user",
        "text": "傍晚在古城门前听到一首歌。",
        "mediaIds": [
          "m_01"
        ],
        "recordId": "rec_01",
        "createdAt": 1797811140
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-answercommand"></a>
## 16.3 补充信息或确认指令

| 项 | 内容 |
| --- | --- |
| 接口说明 | 绑定用户、原文、旅行和目标版本。取消无副作用，重复确认不得重复入账。确认涉及预订的行程改动后才允许重排。 |
| 请求方式 | `POST` |
| 接口地址 | `/assistant/commands/{commandId}/decision` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Reply](#model-reply) · 助手处理结果 |
| 业务错误码 | 40005、52002、61002、62001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `commandId` | path | String | 是 | commandId 路径标识 |

**请求体**　[CommandDecision](#model-commanddecision)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `decision` | String | 是 | 用户选择。`confirm` / `cancel` |
| `supplement` | String | 否 | 只补充所缺字段，仍不明确时继续追问。1～500 字符 |

**请求示例**

```http
POST /assistant/commands/cmd_01/decision

{
  "decision": "confirm",
  "supplement": "两人均摊"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "intent": "expense",
    "message": {
      "messageId": "msg_02",
      "role": "assistant",
      "text": "已将38元打车费记入账本。",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    },
    "replyStyle": "warm",
    "target": "ledger",
    "targetId": "expense_01",
    "inputMessageId": "msg_confirm_01",
    "recordState": "booked"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-records"></a>
## 16.4 查看待整理和已整理记录

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按记录时间倒序，只读取当前旅行。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/records` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [RecordPage](#model-recordpage) · 记录分页 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `status` | query | String | 否 | 按整理状态筛选。`pending` / `processing` / `organized` / `partial` / `booked` |

**请求示例**

```http
GET /trips/tr_01/records?pageNum=1&pageSize=10&status=pending
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "recordId": "rec_01",
        "tripId": "tr_01",
        "text": "傍晚在古城门前听到一首歌。",
        "mediaIds": [
          "m_01"
        ],
        "recordedAt": 1797811140,
        "status": "pending",
        "notes": [],
        "version": 1,
        "messageId": "msg_01"
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-appendnote"></a>
## 16.5 补充原始记录

| 项 | 内容 |
| --- | --- |
| 接口说明 | 处理中只追加说明，不覆盖任务快照。旧版本整理结果不得覆盖新补充。 |
| 请求方式 | `POST` |
| 接口地址 | `/records/{recordId}/notes` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Record](#model-record) · 原始记录 |
| 业务错误码 | 40005、61003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `recordId` | path | String | 是 | recordId 路径标识 |

**请求体**　[Note](#model-note)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `note` | String | 是 | 补充原始信息。1～500 字符 |

**请求示例**

```http
POST /records/rec_01/notes

{
  "version": 1,
  "note": "拍摄于古城南门"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "recordId": "rec_01",
    "tripId": "tr_01",
    "text": "傍晚在古城门前听到一首歌。",
    "mediaIds": [
      "m_01"
    ],
    "recordedAt": 1797811140,
    "status": "pending",
    "notes": [
      "拍摄于古城南门"
    ],
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-removerecord"></a>
## 16.6 删除原始记录

| 项 | 内容 |
| --- | --- |
| 接口说明 | 对话显示已删除占位，解除未确认的解析候选；已确认账目和已保存的手帐独立保留。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/records/{recordId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、61003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `recordId` | path | String | 是 | recordId 路径标识 |
| `version` | query | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
DELETE /records/rec_01?version=1&decision=confirmed
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s17"></a>
# 17. 指令整理与五类结果

普通消息和附件上传不会自动触发整理。按指令选择整趟旅行、指定日期或记录集合。原始记录不可被解析结果替换。部分失败时保留成功项和错误项，重试只携带失败的记录 ID。

**一致性规则**　已接受的指令绑定记录集合与源版本。分项成功后再按记录更新状态。消费只是候选，只有经明确指示且通过校验的账目才能返回 expenseId。取消不删除原始记录。

<a id="op-organize"></a>
## 17.1 按明确指令整理

| 项 | 内容 |
| --- | --- |
| 接口说明 | 与助手自动路由共用 commandMessageId 去重。更新已整理状态及分组，单纯整理不会自动确认消费。全部失败返回 61005；部分完成按成功结果中的 partial 提示。返回任务后按 7.1 查询，成功读取 result.organizeResult。 只接受可追溯的用户指令，助手已触发时按同一消息返回原任务。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/organizations` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、61001、61004，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[OrganizeInput](#model-organizeinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `commandMessageId` | String | 是 | 包含用户明确整理要求的消息 ID |
| `scope` | String | 是 | 处理范围。`trip` / `date` / `records` |
| `recordIds` | Array&lt;String&gt; | 条件 | records 时必填。至少 1 项，每项最多 128 字符 |
| `date` | Date | 条件 | date 时必填，按旅行当地时间解释 |
| `retryBatchId` | String | 否 | 部分失败重试时带入旧批次，必须重新明确指令，只选失败记录 |

**请求示例**

```http
POST /trips/tr_01/organizations

{
  "commandMessageId": "msg_sort",
  "scope": "records",
  "recordIds": [
    "rec_01"
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_organize_01",
    "taskType": "organize",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-findings"></a>
## 17.2 查询分类详情

| 项 | 内容 |
| --- | --- |
| 接口说明 | 通过 mediaIds 取得录音波形、缩略图和视频。类别修改同步刷新摘要。 |
| 请求方式 | `GET` |
| 接口地址 | `/organizations/{batchId}/items` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [FindingPage](#model-findingpage) · 分类条目分页 |
| 业务错误码 | 40005、61003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `batchId` | path | String | 是 | batchId 路径标识 |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `category` | query | String | 否 | 选择五类之一。`places` / `observations` / `audio` / `visual` / `expenses` |

**请求示例**

```http
GET /organizations/batch_01/items?pageNum=1&pageSize=10&category=observations
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "itemId": "item_01",
        "recordId": "rec_01",
        "category": "observations",
        "text": "傍晚在古城门前听到一首歌。",
        "mediaIds": [
          "m_01"
        ],
        "poiId": "poi_01",
        "version": 1
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-correctitem"></a>
## 17.3 手动修改分类与关联

| 项 | 内容 |
| --- | --- |
| 接口说明 | 不得借分类操作修改流水。批次版本同步递增，旧生成预览失效。 |
| 请求方式 | `PATCH` |
| 接口地址 | `/organization-items/{itemId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Finding](#model-finding) · 整理条目 |
| 业务错误码 | 40005、61003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `itemId` | path | String | 是 | itemId 路径标识 |

**请求体**　[CorrectItem](#model-correctitem)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `category` | String | 是 | 修改后的分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | String | 是 | 文字或指令。1～4000 字符 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |

**请求示例**

```http
PATCH /organization-items/item_01

{
  "version": 1,
  "category": "observations",
  "text": "傍晚在古城门前听到一首歌。",
  "poiId": "poi_01"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "itemId": "item_01",
    "recordId": "rec_01",
    "category": "observations",
    "text": "傍晚在古城门前听到一首歌。",
    "mediaIds": [
      "m_01"
    ],
    "poiId": "poi_01",
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-getbatch"></a>
## 17.4 刷新批次摘要

| 项 | 内容 |
| --- | --- |
| 接口说明 | 用于编辑分类后获取最新计数和批次版本。 |
| 请求方式 | `GET` |
| 接口地址 | `/organizations/{batchId}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Organized](#model-organized) · 五类整理摘要 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `batchId` | path | String | 是 | batchId 路径标识 |

**请求示例**

```http
GET /organizations/batch_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "batchId": "batch_01",
    "status": "complete",
    "groups": [
      {
        "category": "places",
        "count": 0
      },
      {
        "category": "observations",
        "count": 1
      },
      {
        "category": "audio",
        "count": 0
      },
      {
        "category": "visual",
        "count": 0
      },
      {
        "category": "expenses",
        "count": 0
      }
    ],
    "failures": [],
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s18"></a>
# 18. AI 手帐预览与生成

输入仅引用已整理的同旅行记录，可按需带入已经确认并且仍有效的流水。预览不写入用户作品。生成任务返回可编辑草稿，用户确认后新建或带版本覆盖手帐。指令示例可由前端内置“简洁旅行档案”“保留声音和花费”“按景点整理见闻”。

**从预览到保存**　先调用 18.1，以 draftId 调用 18.2；待 7.1 返回 journalResult 后，用最终 content 加最终 draftId 新建手帐。覆盖时带当前作品 version 和 confirmOverwrite=true。批次、账目或模板在预览后被修改应重新预览。

<a id="op-previewdraft"></a>
## 18.1 预览生成范围和内容块

| 项 | 内容 |
| --- | --- |
| 接口说明 | 没有已整理内容时返回 61003 并引导先整理。预览仅展示现有素材和段落结构。 可合并多个有效批次。按记录去重，以生成时冻结的源版本为准。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/journal-previews` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [DraftResult](#model-draftresult) · 待确认手帐草稿 |
| 业务错误码 | 40005、61003、61004、70005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[PreviewRequest](#model-previewrequest)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `batchId` | String | 是 | 成功整理批次 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `instruction` | String | 否 | 0～300 字，可留空。0～300 字符 |
| `includeExpenses` | Boolean | 是 | 仅纳入已确认的有效账目 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `otherBatchIds` | Array&lt;String&gt; | 否 | 合并多次整理的更多同旅行批次，预览时冻结各自版本。每项最多 128 字符 |

**请求示例**

```http
POST /trips/tr_01/journal-previews

{
  "batchId": "batch_01",
  "version": 1,
  "instruction": "保留古城里的声音",
  "includeExpenses": false,
  "templateId": "tpl_clean",
  "templateVersion": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "draftId": "draft_01",
    "content": {
      "tripId": "tr_01",
      "title": "大理一日",
      "templateId": "tpl_clean",
      "templateVersion": 1,
      "blocks": [
        {
          "blockId": "b_note",
          "type": "observation",
          "runs": [
            {
              "text": "傍晚在古城门前听到一首歌。"
            }
          ],
          "sourceId": "item_01"
        },
        {
          "blockId": "b_image",
          "type": "image",
          "materialId": "m_01"
        }
      ]
    },
    "expireAt": 1797812100,
    "sourceBatchIds": [
      "batch_01"
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-generatedraft"></a>
## 18.2 以指令生成可编辑手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 校验批次、模板和账目版本。再次生成创建新草稿，绝不修改已有手帐。返回任务后按 7.1 查询，成功读取 result.journalResult。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/journal-generations` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、61003、70005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[GenerateDraft](#model-generatedraft)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `draftId` | String | 是 | 预览草稿 ID |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /trips/tr_01/journal-generations

{
  "draftId": "draft_01",
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_journal_01",
    "taskType": "journal",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s19"></a>
# 19. 旅行账本与分摊

本版建议每趟旅行使用一个记账币种，所有金额使用最小货币单位整数。默认人民币分。助手入账信息不明确时先追问，只有已明确要求并确认的金额、类别、时间、币种和分摊才能写入。手动补记复用同一校验。

<a id="op-ledger"></a>
## 19.1 查询旅行统计与分类金额

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅汇总该旅行未删除的已确认流水。人均为全团平均值，单笔实际分摊按 splitCount 独立计算。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/ledger` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Ledger](#model-ledger) · 实时统计 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求示例**

```http
GET /trips/tr_01/ledger
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tripId": "tr_01",
    "totalMinor": 3800,
    "perPersonMinor": 1900,
    "travelers": 2,
    "budget": {
      "currency": "CNY",
      "budgetMinor": 300000,
      "version": 1
    },
    "budgetStatus": "within",
    "categories": [
      {
        "category": "transport",
        "amountMinor": 3800
      },
      {
        "category": "lodging",
        "amountMinor": 0
      },
      {
        "category": "food",
        "amountMinor": 0
      },
      {
        "category": "ticket",
        "amountMinor": 0
      },
      {
        "category": "other",
        "amountMinor": 0
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-budget"></a>
## 19.2 修改旅行预算

| 项 | 内容 |
| --- | --- |
| 接口说明 | 已有流水时禁止更改币种。预算初始化为 null、version=1。 |
| 请求方式 | `PUT` |
| 接口地址 | `/trips/{tripId}/budget` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Budget](#model-budget) · 旅行预算 |
| 业务错误码 | 40005、62002、62003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[Budget](#model-budget)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `budgetMinor` | Integer / null | 是 | null 表示未设置预算。≥ 0 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
PUT /trips/tr_01/budget

{
  "currency": "CNY",
  "budgetMinor": 300000,
  "version": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "currency": "CNY",
    "budgetMinor": 300000,
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-expenses"></a>
## 19.3 按类别查询流水

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按消费时间降序，筛选不改变全旅行统计。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/expenses` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [ExpensePage](#model-expensepage) · 消费流水分页 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `category` | query | String | 否 | 类别。`transport` / `lodging` / `food` / `ticket` / `other` |

**请求示例**

```http
GET /trips/tr_01/expenses?pageNum=1&pageSize=10&category=transport
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "expenseId": "expense_01",
        "tripId": "tr_01",
        "amountMinor": 3800,
        "currency": "CNY",
        "category": "transport",
        "occurredAt": 1797811140,
        "note": "打车",
        "splitMode": "equal",
        "splitCount": 2,
        "source": "manual",
        "recordId": "rec_01",
        "updatedAt": 1797811200,
        "version": 1
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-createexpense"></a>
## 19.4 手动补记

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅作为人工入口。助手入账必须复用原始记录唯一键，不能再调用人工入口补写。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/expenses` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Expense](#model-expense) · 已确认流水 |
| 业务错误码 | 40005、62001、62003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[ExpenseInput](#model-expenseinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `amountMinor` | Integer | 是 | 消费金额，必须大于零。≥ 1 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `category` | String | 是 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `note` | String | 是 | 备注，可空字符串。0～300 字符 |
| `splitMode` | String | 是 | 个人或均摊。`personal` / `equal` |
| `splitCount` | Integer | 是 | 个人填 1，均摊不超过同行人数。≥ 1 |

**请求示例**

```http
POST /trips/tr_01/expenses

{
  "amountMinor": 3800,
  "currency": "CNY",
  "category": "transport",
  "occurredAt": 1797811140,
  "note": "打车",
  "splitMode": "equal",
  "splitCount": 2
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "expenseId": "expense_01",
    "tripId": "tr_01",
    "amountMinor": 3800,
    "currency": "CNY",
    "category": "transport",
    "occurredAt": 1797811140,
    "note": "打车",
    "splitMode": "equal",
    "splitCount": 2,
    "source": "manual",
    "recordId": "rec_01",
    "updatedAt": 1797811200,
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-editexpense"></a>
## 19.5 修改已确认流水

| 项 | 内容 |
| --- | --- |
| 接口说明 | 保留来源和初始关联，重新计算总额、分类金额与人均。 |
| 请求方式 | `PUT` |
| 接口地址 | `/expenses/{expenseId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Expense](#model-expense) · 已确认流水 |
| 业务错误码 | 40005、62001、62002、62003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `expenseId` | path | String | 是 | expenseId 路径标识 |

**请求体**　[ExpenseEdit](#model-expenseedit)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `amountMinor` | Integer | 是 | 消费金额，必须大于零。≥ 1 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `category` | String | 是 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `note` | String | 是 | 备注，可空字符串。0～300 字符 |
| `splitMode` | String | 是 | 个人或均摊。`personal` / `equal` |
| `splitCount` | Integer | 是 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
PUT /expenses/expense_01

{
  "amountMinor": 3800,
  "currency": "CNY",
  "category": "transport",
  "occurredAt": 1797811140,
  "note": "打车",
  "splitMode": "equal",
  "splitCount": 2,
  "version": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "expenseId": "expense_01",
    "tripId": "tr_01",
    "amountMinor": 3800,
    "currency": "CNY",
    "category": "transport",
    "occurredAt": 1797811140,
    "note": "打车",
    "splitMode": "equal",
    "splitCount": 2,
    "source": "manual",
    "recordId": "rec_01",
    "updatedAt": 1797811200,
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-deleteexpense"></a>
## 19.6 删除流水

| 项 | 内容 |
| --- | --- |
| 接口说明 | 软删除并重算统计。后续生成排除该流水，旧预览须重新生成。 |
| 请求方式 | `DELETE` |
| 接口地址 | `/expenses/{expenseId}` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、62002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `expenseId` | path | String | 是 | expenseId 路径标识 |
| `version` | query | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
DELETE /expenses/expense_01?version=1&decision=confirmed
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s20"></a>
# 20. 行程导航和偏航处理

地图 SDK 负责设备定位、语音提示和即时偏航检测。服务端负责路线试算、导航会话、偏航建议及确认后的行程更新。路况和步骤来自高德服务，缺失字段展示暂无数据，不填假数字。跟随导航与保存历史轨迹独立授权。

**即时控制**　设备端持续判断位置与线路偏移，只有授权且旅行需要时才上报。20.4 返回 deviationId，20.5 提交选择；沿用 20.3 返回的当前 version，冲突时先刷新。实时交通不可用时明确说明，不用示例值代替。

<a id="op-previewnav"></a>
## 20.1 试算各方式并预览

| 项 | 内容 |
| --- | --- |
| 接口说明 | 无定位权限时允许手动起点。试算不记录轨迹。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/navigation/preview` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [NavPreview](#model-navpreview) · 导航预览 |
| 业务错误码 | 40005、51002、51003、51004、51005、63002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[Navigate](#model-navigate)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `from` | [Point](#model-point) | 是 | 当前位置或手动选定的起点 |
| `nextStopId` | String | 是 | 下一站节点 ID |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

**请求示例**

```http
POST /trips/tr_01/navigation/preview

{
  "planVersion": 1,
  "from": {
    "lng": 100.164,
    "lat": 25.694
  },
  "nextStopId": "st_02",
  "mode": "walk"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "nextStop": {
      "stopId": "st_02",
      "poi": {
        "poiId": "poi_02",
        "name": "五华楼",
        "city": "大理",
        "address": "大理古城内",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.166,
          "lat": 25.689
        }
      },
      "activity": "登楼观景",
      "stayMin": 30
    },
    "mode": "walk",
    "polyline": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "distanceM": 750,
    "durationSec": 600,
    "trafficLights": null,
    "traffic": null,
    "steps": [
      {
        "instruction": "沿步行道前往下一站",
        "distanceM": 750,
        "durationSec": 600
      }
    ],
    "alternatives": [
      {
        "mode": "walk",
        "durationSec": 600
      },
      {
        "mode": "drive",
        "durationSec": 300
      },
      {
        "mode": "transit",
        "durationSec": null
      },
      {
        "mode": "cycle",
        "durationSec": 220
      }
    ],
    "provider": "amap"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-startnav"></a>
## 20.2 开始导航

| 项 | 内容 |
| --- | --- |
| 接口说明 | 用户主动开始，校验计划版本和定位授权。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/navigation` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Navigation](#model-navigation) · 导航状态 |
| 业务错误码 | 40005、51002、51003、51004、51005、63001、63002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[Navigate](#model-navigate)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `from` | [Point](#model-point) | 是 | 当前位置或手动选定的起点 |
| `nextStopId` | String | 是 | 下一站节点 ID |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

**请求示例**

```http
POST /trips/tr_01/navigation

{
  "planVersion": 1,
  "from": {
    "lng": 100.164,
    "lat": 25.694
  },
  "nextStopId": "st_02",
  "mode": "walk"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "navId": "nav_01",
    "tripId": "tr_01",
    "planVersion": 1,
    "status": "active",
    "nextStop": {
      "stopId": "st_02",
      "poi": {
        "poiId": "poi_02",
        "name": "五华楼",
        "city": "大理",
        "address": "大理古城内",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.166,
          "lat": 25.689
        }
      },
      "activity": "登楼观景",
      "stayMin": 30
    },
    "mode": "walk",
    "polyline": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "distanceM": 750,
    "durationSec": 600,
    "trafficLights": null,
    "traffic": null,
    "steps": [
      {
        "instruction": "沿步行道前往下一站",
        "distanceM": 750,
        "durationSec": 600
      }
    ],
    "alternatives": [
      {
        "mode": "walk",
        "durationSec": 600
      },
      {
        "mode": "drive",
        "durationSec": 300
      },
      {
        "mode": "transit",
        "durationSec": null
      },
      {
        "mode": "cycle",
        "durationSec": 220
      }
    ],
    "provider": "amap",
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-readnav"></a>
## 20.3 刷新导航、步骤和路况

| 项 | 内容 |
| --- | --- |
| 接口说明 | 恢复会话或切换网络后重新读取。 |
| 请求方式 | `GET` |
| 接口地址 | `/navigation/{navId}` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Navigation](#model-navigation) · 导航状态 |
| 业务错误码 | 40005、51002、51003、51004、51005、63002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | String | 是 | navId 路径标识 |

**请求示例**

```http
GET /navigation/nav_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "navId": "nav_01",
    "tripId": "tr_01",
    "planVersion": 1,
    "status": "active",
    "nextStop": {
      "stopId": "st_02",
      "poi": {
        "poiId": "poi_02",
        "name": "五华楼",
        "city": "大理",
        "address": "大理古城内",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.166,
          "lat": 25.689
        }
      },
      "activity": "登楼观景",
      "stayMin": 30
    },
    "mode": "walk",
    "polyline": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "distanceM": 750,
    "durationSec": 600,
    "trafficLights": null,
    "traffic": null,
    "steps": [
      {
        "instruction": "沿步行道前往下一站",
        "distanceM": 750,
        "durationSec": 600
      }
    ],
    "alternatives": [
      {
        "mode": "walk",
        "durationSec": 600
      },
      {
        "mode": "drive",
        "durationSec": 300
      },
      {
        "mode": "transit",
        "durationSec": null
      },
      {
        "mode": "cycle",
        "durationSec": 220
      }
    ],
    "provider": "amap",
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-offroute"></a>
## 20.4 报告偏航并获取顺路建议

| 项 | 内容 |
| --- | --- |
| 接口说明 | 同一偏航事件只提示一次。返回建议后等待用户选择，不自动重排。 |
| 请求方式 | `POST` |
| 接口地址 | `/navigation/{navId}/deviations` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Detour](#model-detour) · 偏航详情 |
| 业务错误码 | 40005、51002、51003、51004、51005、63001、63002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | String | 是 | navId 路径标识 |

**请求体**　[FixPoint](#model-fixpoint)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `point` | [Point](#model-point) | 是 | 已授权的当前坐标 |
| `sampledAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `accuracyM` | Number | 是 | 定位精度，米 |

**请求示例**

```http
POST /navigation/nav_01/deviations

{
  "point": {
    "lng": 100.164,
    "lat": 25.694
  },
  "sampledAt": 1797811140,
  "accuracyM": 15
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "deviationId": "dev_01",
    "distanceM": 120,
    "nearest": {
      "lng": 100.164,
      "lat": 25.694
    },
    "lateSec": 180,
    "choices": [
      {
        "poi": {
          "poiId": "poi_01",
          "name": "大理古城南门",
          "city": "大理",
          "address": "大理古城南侧",
          "coordinateSystem": "GCJ02",
          "location": {
            "lng": 100.164,
            "lat": 25.694
          }
        },
        "distanceM": 400,
        "etaSec": 360,
        "rating": null,
        "stayMin": 20
      }
    ]
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-navdecision"></a>
## 20.5 处理偏航、切换方式或结束

| 项 | 内容 |
| --- | --- |
| 接口说明 | correct 仅重算至下一站。ignore 保留当前修正路线。add 在双版本校验后同步写入新路线与当日行程，客户端重读 6.2。结束后停止采集。 |
| 请求方式 | `POST` |
| 接口地址 | `/navigation/{navId}/actions` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Navigation](#model-navigation) · 导航状态 |
| 业务错误码 | 40005、51002、51003、51004、51005、52002、63002，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | String | 是 | navId 路径标识 |

**请求体**　[DecideRoute](#model-decideroute)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `action` | String | 是 | 修正、加点、忽略、切换交通、进入下一站、结束。`correct` / `add` / `ignore` / `switch` / `next` / `end` |
| `deviationId` | String | 条件 | correct、add、ignore 必传 |
| `poiId` | String | 条件 | add 必传 |
| `mode` | String | 条件 | switch 必传。`walk` / `drive` / `transit` / `cycle` |
| `decision` | String | 条件 | add 或涉及预订变动时必传。`confirmed` |
| `from` | [Point](#model-point) | 条件 | 重新算路时必传 |

**请求示例**

```http
POST /navigation/nav_01/actions

{
  "version": 1,
  "planVersion": 1,
  "action": "correct",
  "deviationId": "dev_01",
  "from": {
    "lng": 100.164,
    "lat": 25.694
  }
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "navId": "nav_01",
    "tripId": "tr_01",
    "planVersion": 1,
    "status": "active",
    "nextStop": {
      "stopId": "st_02",
      "poi": {
        "poiId": "poi_02",
        "name": "五华楼",
        "city": "大理",
        "address": "大理古城内",
        "coordinateSystem": "GCJ02",
        "location": {
          "lng": 100.166,
          "lat": 25.689
        }
      },
      "activity": "登楼观景",
      "stayMin": 30
    },
    "mode": "walk",
    "polyline": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "distanceM": 750,
    "durationSec": 600,
    "trafficLights": null,
    "traffic": null,
    "steps": [
      {
        "instruction": "沿步行道前往下一站",
        "distanceM": 750,
        "durationSec": 600
      }
    ],
    "alternatives": [
      {
        "mode": "walk",
        "durationSec": 600
      },
      {
        "mode": "drive",
        "durationSec": 300
      },
      {
        "mode": "transit",
        "durationSec": null
      },
      {
        "mode": "cycle",
        "durationSec": 220
      }
    ],
    "provider": "amap",
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s21"></a>
# 21. 实际轨迹、路线图与透明图片导入

计划图只取 plan 的折线，实际图只用已授权的定位、停留、偏航和打卡记录。没有实测数据时提示手动补点。渲染输出透明 PNG，仅保留线条和节点，不带地图底图、文字、天数、偏好或消费信息。

<a id="op-addsamples"></a>
## 21.1 追加定位或手动打卡

| 项 | 内容 |
| --- | --- |
| 接口说明 | 未授权只接受主动手动输入，不接受 GPS 和导航采样。断网后按原 sampleId 补传。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/track-samples` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、63001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[Samples](#model-samples)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `samples` | Array&lt;[Sample](#model-sample)&gt; | 是 | 按时间升序，按账号、旅行与 sampleId 去重。1～500 项 |

**请求示例**

```http
POST /trips/tr_01/track-samples

{
  "samples": [
    {
      "sampleId": "s_01",
      "point": {
        "lng": 100.164,
        "lat": 25.694
      },
      "sampledAt": 1797811140,
      "source": "checkin",
      "staySec": 120,
      "poiId": "poi_01",
      "added": false
    }
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-buildtrack"></a>
## 21.2 生成实际路线

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按时间合并去重并保留实际绕行，缺少两个有效点时不能用计划路线代替。重新生成仅更新轨迹版本。返回任务后按 7.1 查询，成功读取 result.trackResult。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/tracks` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、63003、63005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[TrackBuild](#model-trackbuild)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `baseVersion` | Integer | 是 | 首次为 0，重新生成必须提供当前版本。≥ 0 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /trips/tr_01/tracks

{
  "baseVersion": 0,
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_track_01",
    "taskType": "track",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-gettrack"></a>
## 21.3 查看实际路线与统计

| 项 | 内容 |
| --- | --- |
| 接口说明 | 用于编辑器回顾和手动调整。尚无结果时返回 63003。 |
| 请求方式 | `GET` |
| 接口地址 | `/trips/{tripId}/tracks/current` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Track](#model-track) · 实际路线 |
| 业务错误码 | 40005、63003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求示例**

```http
GET /trips/tr_01/tracks/current
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "trackId": "track_01",
    "distanceM": 820,
    "stopCount": 2,
    "addedCount": 1,
    "points": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.167,
        "lat": 25.691
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "version": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-edittrack"></a>
## 21.4 手动调整实际路线

| 项 | 内容 |
| --- | --- |
| 接口说明 | 重新计算里程及统计，已经插入手帐的图片保持原样。 |
| 请求方式 | `PUT` |
| 接口地址 | `/trips/{tripId}/tracks/current` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Track](#model-track) · 实际路线 |
| 业务错误码 | 40005、63003、63005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[TrackEdit](#model-trackedit)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `points` | Array&lt;[Point](#model-point)&gt; | 是 | 按移动顺序提交，保留未经修改的原始采样。至少 2 项 |

**请求示例**

```http
PUT /trips/tr_01/tracks/current

{
  "version": 1,
  "points": [
    {
      "lng": 100.164,
      "lat": 25.694
    },
    {
      "lng": 100.167,
      "lat": 25.691
    },
    {
      "lng": 100.166,
      "lat": 25.689
    }
  ]
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "trackId": "track_01",
    "distanceM": 820,
    "stopCount": 2,
    "addedCount": 1,
    "points": [
      {
        "lng": 100.164,
        "lat": 25.694
      },
      {
        "lng": 100.167,
        "lat": 25.691
      },
      {
        "lng": 100.166,
        "lat": 25.689
      }
    ],
    "version": 2
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-routepreview"></a>
## 21.5 预览计划或实际路线图

| 项 | 内容 |
| --- | --- |
| 接口说明 | 此步不改变素材箱和手帐。预览过期重新请求。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/route-previews` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [MapPreview](#model-mappreview) · 透明路线预览 |
| 业务错误码 | 40005、63003、63005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[MapRender](#model-maprender)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `source` | String | 是 | 来源。`planned` / `actual` |
| `sourceVersion` | Integer | 是 | 计划或实际路线版本。≥ 1 |

**请求示例**

```http
POST /trips/tr_01/route-previews

{
  "source": "actual",
  "sourceVersion": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "previewId": "prev_01",
    "url": "https://media.example.invalid/route.png",
    "expireAt": 1797812100
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-importmap"></a>
## 21.6 确认导入透明路线图

| 项 | 内容 |
| --- | --- |
| 接口说明 | journal 必传 journalId 和 version，原子追加独立 route 块并刷新版本；library 只登记素材。移动、缩放、旋转走 12.3。 |
| 请求方式 | `POST` |
| 接口地址 | `/trips/{tripId}/route-imports` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [MapSaved](#model-mapsaved) · 导入回执 |
| 业务错误码 | 40005、63005、70002、71004，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | String | 是 | 旅行 ID |

**请求体**　[MapSave](#model-mapsave)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `previewId` | String | 是 | 预览 ID |
| `target` | String | 是 | 存入素材箱或插入手帐。`library` / `journal` |
| `journalId` | String | 条件 | 手帐 ID |
| `version` | Integer | 条件 | 待修改资源的当前版本。≥ 1 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /trips/tr_01/route-imports

{
  "previewId": "prev_01",
  "target": "journal",
  "journalId": "j_01",
  "version": 1,
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "materialId": "m_route",
    "journal": {
      "journalId": "j_01",
      "version": 2,
      "blockCount": 6,
      "updatedAt": 1797811200
    },
    "blockId": "b_route"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s22"></a>
# 22. 完整手帐公开、浏览与互动

私有为默认。明确同意后创建去除精确坐标、私有标识和源文件链接的独立公开快照，仅使用用户授权的内容。公开副本的媒体由详情返回短期预览，不能调用作者私有素材接口。已公开后继续编辑原件不自动重发，撤回即停止分发。

**审核处理**　公开申请与举报通过事务消息表交给审核岗位。消息包含 postId、journalVersion、事件类型和受限快照引用。审核结果由 22.7 提交；只允许操作匹配的快照。审核服务不可用时保持 reviewing。禁止直接复用作者源文件的访问地址。

<a id="op-publish"></a>
## 22.1 公开手帐或撤回公开

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅作者可提交。公开需验证作品完整且素材获授权。撤回 private 即时生效，进行中的审核不得再次发布。 公开状态变更绑定 journalId 与当次手帐版本，审核岗位只处理对应快照。 |
| 请求方式 | `PUT` |
| 接口地址 | `/community/publication` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Publication](#model-publication) · 作品发布状态 |
| 业务错误码 | 40005、70002、71001、71002，另见[通用错误码](#s3) |

**请求体**　[Publish](#model-publish)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `visibility` | String | 是 | 公开或转私密。`public` / `private` |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

**请求示例**

```http
PUT /community/publication

{
  "journalId": "j_01",
  "version": 1,
  "visibility": "public",
  "decision": "confirmed"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "postId": "post_01",
    "status": "reviewing"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-publication"></a>
## 22.2 查询作者发布状态

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅作者查看，包括审核中及驳回原因。 |
| 请求方式 | `GET` |
| 接口地址 | `/journals/{id}/publication` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Publication](#model-publication) · 作品发布状态 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | String | 是 | 手帐 ID |

**请求示例**

```http
GET /journals/j_01/publication
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "postId": "post_01",
    "status": "reviewing"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-feed"></a>
## 22.3 查询完整手帐信息流

| 项 | 内容 |
| --- | --- |
| 接口说明 | 只返回已公开且通过审核的快照。游客不能请求收藏筛选。 |
| 请求方式 | `GET` |
| 接口地址 | `/community/posts` |
| 访问要求 | 用户或游客令牌 |
| 响应 data | [PostCardPage](#model-postcardpage) · 社区作品分页 |
| 业务错误码 | 40005，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `pageNum` | query | Integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | Integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | String | 否 | 默认推荐。`recommended` / `latest` / `favorites` |

**请求示例**

```http
GET /community/posts?pageNum=1&pageSize=10&sort=latest
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "postId": "post_01",
        "title": "大理一日",
        "cover": "https://media.example.invalid/cover.jpg",
        "author": "小旅人",
        "pageCount": 1,
        "publishedAt": 1797811140,
        "visibility": "public",
        "likes": 6,
        "favorites": 2,
        "liked": false,
        "favorited": false
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-postdetail"></a>
## 22.4 查看与分享完整手帐

| 项 | 内容 |
| --- | --- |
| 接口说明 | 撤回后分享地址同步失效。返回列表时由前端保留滚动位置。 |
| 请求方式 | `GET` |
| 接口地址 | `/community/posts/{postId}` |
| 访问要求 | 用户或游客令牌 |
| 响应 data | [PublicPost](#model-publicpost) · 完整公开手帐 |
| 业务错误码 | 71003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | String | 是 | postId 路径标识 |

**请求示例**

```http
GET /community/posts/post_01
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "postId": "post_01",
    "title": "大理一日",
    "cover": "https://media.example.invalid/cover.jpg",
    "author": "小旅人",
    "pageCount": 1,
    "publishedAt": 1797811140,
    "visibility": "public",
    "likes": 6,
    "favorites": 2,
    "liked": false,
    "favorited": false,
    "template": {
      "templateId": "tpl_clean",
      "templateVersion": 1,
      "name": "清简旅行志",
      "background": "#FFFFFF",
      "titleSize": 32,
      "textSize": 18,
      "textColor": "#213547",
      "gap": 16,
      "padding": 32
    },
    "blocks": [
      {
        "type": "text",
        "runs": [
          {
            "text": "古城门前，夕阳刚好。",
            "bold": true,
            "color": "#305F63"
          }
        ]
      }
    ],
    "shareUrl": "https://media.example.invalid/posts/post_01",
    "expireAt": 1797812100
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-reaction"></a>
## 22.5 点赞、收藏或取消

| 项 | 内容 |
| --- | --- |
| 接口说明 | 按用户、作品唯一写入目标状态，不以点击次数累计。 |
| 请求方式 | `PUT` |
| 接口地址 | `/community/posts/{postId}/reaction` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [PostCard](#model-postcard) · 公开手帐卡片 |
| 业务错误码 | 40005、71003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | String | 是 | postId 路径标识 |

**请求体**　[React](#model-react)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `liked` | Boolean | 是 | 目标点赞状态 |
| `favorited` | Boolean | 是 | 目标收藏状态 |

**请求示例**

```http
PUT /community/posts/post_01/reaction

{
  "liked": true,
  "favorited": true
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "postId": "post_01",
    "title": "大理一日",
    "cover": "https://media.example.invalid/cover.jpg",
    "author": "小旅人",
    "pageCount": 1,
    "publishedAt": 1797811140,
    "visibility": "public",
    "likes": 7,
    "favorites": 3,
    "liked": true,
    "favorited": true
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-flagpost"></a>
## 22.6 举报公开内容

| 项 | 内容 |
| --- | --- |
| 接口说明 | 记录原因进入受限处理队列，结果不得泄露举报人。 |
| 请求方式 | `POST` |
| 接口地址 | `/community/posts/{postId}/reports` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [Done](#model-done) · 操作回执 |
| 业务错误码 | 40005、71003，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | String | 是 | postId 路径标识 |

**请求体**　[Report](#model-report)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `reason` | String | 是 | 具体原因。1～300 字符 |

**请求示例**

```http
POST /community/posts/post_01/reports

{
  "reason": "图片未经授权"
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "done": true,
    "updatedAt": 1797811200
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-reviewpost"></a>
## 22.7 审核或下架作品

| 项 | 内容 |
| --- | --- |
| 接口说明 | 仅审核岗位。已撤回或版本过期拒绝发布，下架后同步清理公开访问。 |
| 请求方式 | `POST` |
| 接口地址 | `/internal/posts/{postId}/review` |
| 访问要求 | 内部岗位凭证，必传 Idempotency-Key |
| 响应 data | [Publication](#model-publication) · 作品发布状态 |
| 业务错误码 | 71001，另见[通用错误码](#s3) |

**路径与查询参数**

| 参数名 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | String | 是 | postId 路径标识 |

**请求体**　[Review](#model-review)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `result` | String | 是 | 通过、拒绝、下架。`approve` / `reject` / `hide` |
| `reason` | String | 条件 | 拒绝或下架时必填。1～300 字符 |
| `journalVersion` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
POST /internal/posts/post_01/review

{
  "result": "approve",
  "journalVersion": 1
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "postId": "post_01",
    "status": "published"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s23"></a>
# 23. 长图、PDF、小红书和档案包

与相册保存及社区发布相互独立。小红书选项生成适合分享的图片序列及文字摘要，不登录外部平台、不自动发帖。PDF 与长图只渲染视频首帧和音频占位，档案包按选项保留音视频原件。

<a id="op-sharepreview"></a>
## 23.1 预览导出并复制摘要

| 项 | 内容 |
| --- | --- |
| 接口说明 | 检查版本和范围。仅返回摘要，不生成公开链接。 |
| 请求方式 | `POST` |
| 接口地址 | `/share-previews` |
| 访问要求 | 正式用户令牌 |
| 响应 data | [Summary](#model-summary) · 分享预览 |
| 业务错误码 | 40005、70002、70003、70007，另见[通用错误码](#s3) |

**请求体**　[ShareInput](#model-shareinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `format` | String | 是 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | Boolean | 是 | 是否另附音视频档案包 |

**请求示例**

```http
POST /share-previews

{
  "journalId": "j_01",
  "version": 1,
  "format": "pdf",
  "includeArchive": true
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "title": "大理一日",
    "summary": "傍晚在大理古城听街巷里的歌声。",
    "imageCount": 1,
    "videoCount": 1,
    "audioCount": 1,
    "warning": "静态图片和 PDF 不播放音视频。"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-makeshare"></a>
## 23.2 生成导出文件

| 项 | 内容 |
| --- | --- |
| 接口说明 | 小红书版按部署配置分图并返回摘要；档案 ZIP 含媒体与块索引。文件尚在时重查任务刷新下载地址，已清理则重新发起。返回任务后按 7.1 查询，成功读取 result.packageResult。 |
| 请求方式 | `POST` |
| 接口地址 | `/share-packages` |
| 访问要求 | 正式用户令牌，必传 Idempotency-Key |
| 响应 data | [TaskAck](#model-taskack) · 任务受理回执 |
| 业务错误码 | 40005、70002、70003、70007，另见[通用错误码](#s3) |

**请求体**　[ShareInput](#model-shareinput)

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `format` | String | 是 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | Boolean | 是 | 是否另附音视频档案包 |

**请求示例**

```http
POST /share-packages

{
  "journalId": "j_01",
  "version": 1,
  "format": "pdf",
  "includeArchive": true
}
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": "task_package_01",
    "taskType": "package",
    "status": "queued"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s24"></a>
# 24. 服务健康与就绪探针

仅监听受限运维网络，探针不暴露主机名、凭证和数据库细节。外部服务故障按模块降级，避免因生图不可用阻断原始记录保存。

<a id="op-live"></a>
## 24.1 存活检查

| 项 | 内容 |
| --- | --- |
| 接口说明 | 进程可响应即成功，无需连接外部系统。 |
| 请求方式 | `GET` |
| 接口地址 | `/health/live` |
| 访问要求 | 运维内网探针 |
| 响应 data | [Health](#model-health) · 探针结果 |
| 业务错误码 | 见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /health/live
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "status": "ok"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="op-ready"></a>
## 24.2 就绪检查

| 项 | 内容 |
| --- | --- |
| 接口说明 | 检查数据库连接、迁移版本、队列和私有存储配置。依赖未就绪返回 HTTP 503 和 10503。 |
| 请求方式 | `GET` |
| 接口地址 | `/health/ready` |
| 访问要求 | 运维内网探针 |
| 响应 data | [Health](#model-health) · 探针结果 |
| 业务错误码 | 10503，另见[通用错误码](#s3) |

无业务参数。

**请求示例**

```http
GET /health/ready
```

**响应示例**

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "status": "ok"
  },
  "traceId": "req_7b12",
  "timestamp": 1797811200
}
```

<a id="s25"></a>
# 25. 数据结构速查

以下是请求体、响应 data 与嵌套结构的字段字典。“必填”用于请求时表示调用方必须提供，用于响应时表示服务端必须返回。标有 null 的字段允许无值。

<a id="model-tripinput"></a>
### TripInput · 旅行需求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `destination` | String | 是 | 目的地城市或地区。1～80 字符 |
| `startDate` | Date / null | 否 | 当地出发日期，未定可省略或传 null |
| `days` | Integer | 是 | 行程天数。1～30 |
| `preferences` | Array&lt;String&gt; | 否 | 偏好标签，默认空数组。0～10 项，每项最多 30 字符 |
| `travelers` | Integer | 否 | 同行总人数，含本人。默认 `1`，1～99 |

<a id="model-trip"></a>
### Trip · 旅行档案

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `destination` | String | 是 | 目的地城市或地区。1～80 字符 |
| `startDate` | Date / null | 是 | 当地出发日期，未定可省略或传 null |
| `days` | Integer | 是 | 行程天数。1～30 |
| `preferences` | Array&lt;String&gt; | 是 | 偏好标签，默认空数组。0～10 项，每项最多 30 字符 |
| `travelers` | Integer | 是 | 同行总人数，含本人。默认 `1`，1～99 |
| `endDate` | Date / null | 是 | 出发日加天数减一，日期未定时为 null |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `planVersion` | Integer | 是 | 尚无方案为 0。≥ 0 |
| `createdAt` | Long | 是 | 创建时间 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `status` | String | 否 | 草稿、进行中、已结束、已成册或已归档。创建时 draft。。`draft` / `active` / `ended` / `journaled` / `archived` |
| `activeTaskId` | String / null | 否 | 正在运行的规划任务 ID，无则 null |
| `materialCount` | Integer | 否 | 历史卡片素材数量。≥ 0 |
| `journalCount` | Integer | 否 | 历史卡片手帐数量。≥ 0 |

<a id="model-trippage"></a>
### TripPage · 旅行分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Trip](#model-trip)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-point"></a>
### Point · 地图坐标

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `lng` | Number | 是 | 经度。-180～180 |
| `lat` | Number | 是 | 纬度。-90～90 |

<a id="model-poi"></a>
### Poi · 景点

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `poiId` | String | 是 | 项目内稳定 ID，非行程节点 ID |
| `name` | String | 是 | 展示名称 |
| `city` | String | 是 | 城市 |
| `address` | String / null | 是 | 详细地址，可空 |
| `coordinateSystem` | String | 是 | 所有地图点均用此坐标系。`GCJ02` |
| `location` | [Point](#model-point) | 是 | 地图定位 |
| `distanceM` | Integer | 否 | 仅周边查询返回，到中心的直线距离，米。≥ 0 |

<a id="model-segment"></a>
### Segment · 两点间路线

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `fromPoiId` | String | 是 | 起点景点 ID |
| `toPoiId` | String | 是 | 终点景点 ID |
| `mode` | String | 是 | 步行或驾车。`walk` / `drive` |
| `distanceM` | Integer | 是 | 路线长度，米。≥ 0 |
| `durationSec` | Integer | 是 | 预计通行时长，秒。≥ 0 |
| `coordinateSystem` | String | 是 | 折线坐标系。`GCJ02` |
| `polyline` | Array&lt;[Point](#model-point)&gt; | 是 | 从起点到终点依序绘制。至少 2 项 |

<a id="model-poipage"></a>
### PoiPage · 景点分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Poi](#model-poi)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-routeinput"></a>
### RouteInput · 分段路线请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `fromPoiId` | String | 是 | 起点 |
| `toPoiId` | String | 是 | 终点，与起点不同 |
| `mode` | String | 是 | 交通方式。`walk` / `drive` |

<a id="model-stop"></a>
### Stop · 行程节点

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `stopId` | String | 是 | 单次到访 ID，重复到访同一景点也须不同 |
| `poi` | [Poi](#model-poi) | 是 | 景点快照 |
| `activity` | String | 是 | 活动说明 |
| `stayMin` | Integer | 是 | 建议停留分钟数。≥ 1 |

<a id="model-day"></a>
### Day · 每日行程

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `day` | Integer | 是 | 从 1 开始的连续日序。≥ 1 |
| `date` | Date / null | 是 | 未定日期为 null |
| `theme` | String | 是 | 当日主题 |
| `stops` | Array&lt;[Stop](#model-stop)&gt; | 是 | 按到访顺序排列 |
| `segments` | Array&lt;[Segment](#model-segment)&gt; | 是 | 第 i 段连接第 i 和 i+1 个节点，零或一个节点时传 [] |

<a id="model-plan"></a>
### Plan · 当前完整方案

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `planId` | String | 是 | 同一旅行的方案 ID，重排后沿用 |
| `planVersion` | Integer | 是 | 每次成功生成或重排加 1。≥ 1 |
| `mode` | String | 是 | 本次规划使用的交通方式。`walk` / `drive` |
| `days` | Array&lt;[Day](#model-day)&gt; | 是 | 长度等于旅行天数。1～30 项 |
| `updatedAt` | Long | 是 | 最后更新时间 |

<a id="model-tripdetail"></a>
### TripDetail · 旅行和当前方案

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `trip` | [Trip](#model-trip) | 是 | 成功写入方案后旅行版本同步加 1 |
| `plan` | [Plan](#model-plan) | 否 | 尚未生成时省略，有方案时必返 |

<a id="model-taskack"></a>
### TaskAck · 任务受理回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `taskId` | String | 是 | 用于查询或取消 |
| `taskType` | String | 是 | 标记结果类型。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | String | 是 | 首次受理为 queued。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |

<a id="model-planinput"></a>
### PlanInput · 首次规划请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `mode` | String | 是 | 交通方式。`walk` / `drive` |

<a id="model-stopedit"></a>
### StopEdit · 调整后的节点

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `stopId` | String | 否 | 原节点保留 ID，新增节点省略 |
| `poiId` | String | 是 | 已选景点，替换景点时按新增处理 |
| `activity` | String | 是 | 活动说明。1～120 字符 |
| `stayMin` | Integer | 是 | 停留分钟数。1～1440 |

<a id="model-dayedit"></a>
### DayEdit · 调整后的日程

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `day` | Integer | 是 | 连续日序。≥ 1 |
| `theme` | String | 是 | 当日主题。1～80 字符 |
| `stops` | Array&lt;[StopEdit](#model-stopedit)&gt; | 是 | 按目标顺序，允许某天为空 |

<a id="model-replaninput"></a>
### ReplanInput · 重排请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前旅行 version。≥ 1 |
| `planVersion` | Integer | 是 | 当前方案版本。≥ 1 |
| `mode` | String | 是 | 新的交通方式。`walk` / `drive` |
| `requirements` | [TripInput](#model-tripinput) | 否 | 改变偏好、日期、人数或天数时传整份需求，目的地不可改 |
| `schedule` | Array&lt;[DayEdit](#model-dayedit)&gt; | 否 | 手动调整时传全部天，遗漏节点即删除。1～30 项 |

<a id="model-imageresult"></a>
### ImageResult · 生图结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `materialId` | String | 是 | 已持久化的图片素材 ID |
| `url` | URL | 是 | 短期可访问的生成图片地址 |
| `expireAt` | Long | 是 | 地址过期时间 |
| `provider` | String | 是 | 实际使用的服务别名。`doubao` / `gemini` / `openai_image2` |
| `styleId` | String | 是 | 生成时选用的风格 |

<a id="model-task"></a>
### Task · 异步任务详情

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `taskId` | String | 是 | 任务 ID |
| `tripId` | String / null | 是 | 个人数据导出时为 null，其余任务必为当前旅行 |
| `taskType` | String | 是 | 结果分支。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | String | 是 | queued 排队、running 处理中、succeeded 成功、failed 失败、timeout 超时、cancelled 已取消。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `progress` | Integer | 是 | 百分比，只有成功为 100。0～100 |
| `errorCode` | Integer / null | 是 | 失败、超时或取消时为对应业务码，其他为 null |
| `errorMessage` | String / null | 是 | 可展示的错误提示，正常为 null |
| `retryAfterSec` | Integer / null | 是 | 限流后的建议等待秒数，否则为 null。≥ 0 |
| `result` | Object / null | 是 | 非成功一律 null，成功只含下方对应分支 |
| `createdAt` | Long | 是 | 创建时间 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `processed` | Integer | 否 | 已处理条数。≥ 0 |
| `total` | Integer | 否 | 待处理总条数。≥ 0 |
| `etaSec` | Integer / null | 否 | 预计剩余秒数，无法估算为 null。≥ 0 |
| `retryOf` | String | 否 | 如由重试产生则关联原任务 |

result.planResult 对应 [TripDetail](#model-tripdetail)，result.imageResult 对应 [ImageResult](#model-imageresult)。其余分支参阅第 7 章，仅成功时返回其中一个。

<a id="model-uploadinput"></a>
### UploadInput · 申请或续传

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 所属旅行 ID |
| `type` | String | 是 | 媒体类型。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `ext` | String | 是 | 小写后缀，不带点。`jpg` / `jpeg` / `png` / `webp` / `mp4` / `mov` / `m4a` / `mp3` / `wav` / `heic` |
| `mimeType` | String | 是 | 应与文件实际类型匹配 |
| `size` | Long | 是 | 原始文件总字节数。≥ 1 |
| `uploadId` | String | 否 | 续传或续签时带原会话 ID，首次省略 |
| `purpose` | String | 否 | 主动存素材、助手附件或头像。附件先进入暂存区。。`library` / `attachment` / `avatar`，默认 `library` |

<a id="model-part"></a>
### Part · 待传分片

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `partNumber` | Integer | 是 | 从 1 开始。≥ 1 |
| `offset` | Integer | 是 | 文件起始偏移，字节。≥ 0 |
| `size` | Long | 是 | 本片长度，字节。≥ 1 |
| `putUrl` | URL | 是 | 仅允许向该地址 PUT 本片二进制 |
| `headers` | Object | 是 | 只附带签名指定的头，不附应用 Token |

<a id="model-partreceipt"></a>
### PartReceipt · 分片回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `partNumber` | Integer | 是 | 已上传分片编号。≥ 1 |
| `etag` | String | 是 | 上传响应的 ETag，按原值回传 |

<a id="model-ticket"></a>
### Ticket · 直传凭证

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `uploadId` | String | 是 | 上传会话，绑定当前账号和旅行 |
| `key` | String | 是 | 服务端生成的对象键 |
| `mode` | String | 是 | 单文件也统一表示为一片。`single` / `multipart` |
| `expire` | Long | 是 | 上传地址失效时间 |
| `maxSize` | Long | 是 | 本类型允许的最大总字节数。≥ 1 |
| `parts` | Array&lt;[Part](#model-part)&gt; | 是 | 仅含未上传的分片 |
| `completed` | Array&lt;[PartReceipt](#model-partreceipt)&gt; | 是 | 服务端确认的已上传分片 |

<a id="model-uploaddone"></a>
### UploadDone · 完成上传并登记素材

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 所属旅行 ID |
| `uploadId` | String | 是 | 上传会话，绑定当前账号和旅行 |
| `key` | String | 是 | 服务端生成的对象键 |
| `type` | String | 是 | 与申请一致。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `size` | Long | 是 | 总字节数。≥ 1 |
| `parts` | Array&lt;[PartReceipt](#model-partreceipt)&gt; | 是 | 按编号升序回传全部分片回执。至少 1 项 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `tags` | Array&lt;String&gt; | 否 | 打卡标签，默认 []。0～10 项，每项最多 30 字符 |
| `capturedAt` | Long / null | 否 | 拍摄或录音时间，未知留空 |

<a id="model-material"></a>
### Material · 素材摘要

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `materialId` | String | 是 | 永久引用 ID |
| `tripId` | String | 是 | 所属旅行 ID |
| `poiId` | String / null | 是 | 景点 ID，null 代表未归类 |
| `poiName` | String / null | 是 | 景点快照，未归类为 null |
| `tags` | Array&lt;String&gt; | 是 | 用户打卡标签 |
| `type` | String | 是 | 素材种类。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `source` | String | 是 | 上传或生成。`upload` / `ai` / `route` |
| `size` | Long | 是 | 文件字节数。≥ 1 |
| `mimeType` | String | 是 | 核验后的 MIME 类型 |
| `width` | Integer / null | 是 | 宽度 px，音频为 null。≥ 1 |
| `height` | Integer / null | 是 | 高度 px，音频为 null。≥ 1 |
| `durationMs` | Integer / null | 是 | 音视频时长毫秒，图片为 null。≥ 0 |
| `thumbnailUrl` | URL / null | 是 | 图片缩略图或视频首帧，缺失时为 null |
| `thumbnailExpireAt` | Long / null | 是 | 无缩略图为 null |
| `capturedAt` | Long / null | 是 | 拍摄或录音时间 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `createdAt` | Long | 是 | 创建时间 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `processing` | String | 否 | 素材整理状态。`pending` / `processing` / `organized` / `partial` |
| `usedInJournal` | Boolean | 否 | 已被手帐引用 |
| `motionMaterialId` | String | 否 | 实况照片配套视频 ID |
| `originTaskId` | String | 否 | 生成来源任务 |
| `parentMaterialId` | String | 否 | 再生成时的上一版 ID |

<a id="model-materialdetail"></a>
### MaterialDetail · 素材及原件地址

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `materialId` | String | 是 | 永久引用 ID |
| `tripId` | String / null | 是 | 所属旅行 ID |
| `poiId` | String / null | 是 | 景点 ID，null 代表未归类 |
| `poiName` | String / null | 是 | 景点快照，未归类为 null |
| `tags` | Array&lt;String&gt; | 是 | 用户打卡标签 |
| `type` | String | 是 | 素材种类。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `source` | String | 是 | 上传或生成。`upload` / `ai` / `route` |
| `size` | Long | 是 | 文件字节数。≥ 1 |
| `mimeType` | String | 是 | 核验后的 MIME 类型 |
| `width` | Integer / null | 是 | 宽度 px，音频为 null。≥ 1 |
| `height` | Integer / null | 是 | 高度 px，音频为 null。≥ 1 |
| `durationMs` | Integer / null | 是 | 音视频时长毫秒，图片为 null。≥ 0 |
| `thumbnailUrl` | URL / null | 是 | 图片缩略图或视频首帧，缺失时为 null |
| `thumbnailExpireAt` | Long / null | 是 | 无缩略图为 null |
| `capturedAt` | Long / null | 是 | 拍摄或录音时间 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `createdAt` | Long | 是 | 创建时间 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `url` | URL | 是 | 私有原件短期地址；实况照片为静态图 |
| `expireAt` | Long | 是 | 原件地址过期时间 |
| `waveform` | Array&lt;Number&gt; | 否 | 仅音频可选，归一化振幅序列 |
| `processing` | String | 否 | 素材整理状态。`pending` / `processing` / `organized` / `partial` |
| `usedInJournal` | Boolean | 否 | 已被手帐引用 |
| `motionMaterialId` | String | 否 | 实况照片配套视频 ID |
| `originTaskId` | String | 否 | 生成来源任务 |
| `parentMaterialId` | String | 否 | 再生成时的上一版 ID |

<a id="model-group"></a>
### Group · 景点分组

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `poiId` | String / null | 是 | 景点 ID，null 代表未归类 |
| `poiName` | String | 是 | 空 ID 显示未归类 |
| `count` | Integer | 是 | 本组素材数。≥ 0 |

<a id="model-groups"></a>
### Groups · 素材分组统计

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `total` | Integer | 是 | 全部匹配素材数。≥ 0 |
| `groups` | Array&lt;[Group](#model-group)&gt; | 是 | 只返回非空组，未归类排末尾 |
| `pendingCount` | Integer | 否 | 待整理数量。≥ 0 |
| `usedCount` | Integer | 否 | 已用于手帐数量，可与其他状态重合。≥ 0 |

<a id="model-materialpage"></a>
### MaterialPage · 素材分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Material](#model-material)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-materialupdate"></a>
### MaterialUpdate · 纠正景点与打卡标签

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `poiId` | String / null | 是 | 景点 ID，null 代表未归类 |
| `tags` | Array&lt;String&gt; | 是 | 全量覆盖标签，[] 清空。0～10 项，每项最多 30 字符 |

<a id="model-style"></a>
### Style · 可选风格

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `styleId` | String | 是 | 样式标识 |
| `name` | String | 是 | 样式名称 |
| `examplePrompt` | String | 是 | 给用户的可修改示例 |
| `modes` | Array&lt;String&gt; | 是 | 该风格允许的输入模式。至少 1 项，text_to_image / image_to_image |

<a id="model-styles"></a>
### Styles · 风格列表

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Style](#model-style)&gt; | 是 | 只列出当前可用项 |

<a id="model-generateimage"></a>
### GenerateImage · 生图请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `mode` | String | 是 | 文生图或图生图。`text_to_image` / `image_to_image` |
| `prompt` | String | 是 | 原始提示词，去掉首尾空白后不能为空。1～300 字符 |
| `styleId` | String | 是 | 来自风格列表 |
| `referenceMaterialId` | String | 条件 | 图生图必填一张本旅行图片，文生图必须省略 |
| `provider` | String | 否 | 可选服务别名，不指定由后端路由。`doubao` / `gemini` / `openai_image2` |
| `parentMaterialId` | String | 否 | 重新生成时传原生成图 ID，形成版本链 |

<a id="model-score"></a>
### Score · 人工测评

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `relevance` | Integer | 是 | 画面与原意一致度。1～5 |
| `styleMatch` | Integer | 是 | 风格符合度。1～5 |
| `quality` | Integer | 是 | 清晰度和细节完整性。1～5 |
| `comment` | String | 否 | 可选评语。1～300 字符 |

<a id="model-evalrun"></a>
### EvalRun · 单次生图记录

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `taskId` | String | 是 | 生图任务 ID |
| `mode` | String | 是 | 输入模式。`text_to_image` / `image_to_image` |
| `originalPrompt` | String | 是 | 用户原文 |
| `polishedPrompt` | String / null | 是 | 润色成功后有值 |
| `finalPrompt` | String / null | 是 | 套用模板后送入生图服务的文本 |
| `styleId` | String | 是 | 风格 |
| `templateVersion` | String | 是 | 提示词模板版本 |
| `provider` | String | 是 | 实际选用的服务。`doubao` / `gemini` / `openai_image2` |
| `modelVersion` | String / null | 是 | 内部模型版本快照，示例为占位符 |
| `referenceMaterialId` | String / null | 是 | 文生图为 null |
| `status` | String | 是 | 生成状态。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `errorCode` | Integer / null | 是 | 失败原因，正常为 null |
| `latencyMs` | Integer / null | 是 | 从开始处理至终态，毫秒。≥ 0 |
| `materialId` | String / null | 是 | 结果素材，未成功时为 null |
| `previewUrl` | URL / null | 是 | 短期预览地址 |
| `expireAt` | Long / null | 是 | 预览地址到期时间 |
| `score` | [Score](#model-score) | 否 | 未评分时省略 |
| `createdAt` | Long | 是 | 创建时间 |

<a id="model-evallist"></a>
### EvalList · 测评对照

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[EvalRun](#model-evalrun)&gt; | 是 | 按传入任务编号顺序返回 |

<a id="model-template"></a>
### Template · 手帐排版模板

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `name` | String | 是 | 展示名称 |
| `background` | String | 是 | 背景色。#RRGGBB |
| `titleSize` | Integer | 是 | 标题字号，逻辑 px。≥ 1 |
| `textSize` | Integer | 是 | 正文字号，逻辑 px。≥ 1 |
| `textColor` | String | 是 | 默认文字色。#RRGGBB |
| `gap` | Integer | 是 | 块间距，逻辑 px。≥ 0 |
| `padding` | Integer | 是 | 内容边距，逻辑 px。≥ 0 |

<a id="model-templatelist"></a>
### TemplateList · 可用模板

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Template](#model-template)&gt; | 是 | 当前可用模板版本 |

<a id="model-run"></a>
### Run · 行内富文本片段

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `text` | String | 是 | 纯文本，不接受 HTML。1～2000 字符 |
| `bold` | Boolean | 否 | 加粗。默认 `false` |
| `italic` | Boolean | 否 | 斜体。默认 `false` |
| `color` | String | 否 | 覆盖模板文字色。#RRGGBB |

<a id="model-block"></a>
### Block · 手帐内容块

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `blockId` | String | 是 | 客户端生成，整本唯一，重排时保持 |
| `type` | String | 是 | 标题、正文、图片、视频、录音、行程、见闻、路线、消费、实况。`title` / `text` / `image` / `video` / `audio` / `itinerary` / `observation` / `route` / `expense` / `live_photo` |
| `runs` | Array&lt;[Run](#model-run)&gt; | 条件 | title、text、itinerary、observation、expense 必填。至少 1 项 |
| `materialId` | String | 条件 | image、video、audio、route、live_photo 必填 |
| `caption` | String | 否 | 媒体说明或录音标题。1～120 字符 |
| `transform` | [Transform](#model-transform) | 否 | 路线图块专用，缺省原尺寸 |
| `sourceId` | String | 否 | 行程节点、已整理项或已确认账目 ID |
| `routeSource` | String | 条件 | route 必填，计划路线与实际轨迹分离。`planned` / `actual` |

<a id="model-journalinput"></a>
### JournalInput · 新建手帐

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | Array&lt;[Block](#model-block)&gt; | 是 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `draftId` | String | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | Boolean | 否 | 以 AI 结果覆盖已有作品时必须为 true |

<a id="model-journalsave"></a>
### JournalSave · 全量保存手帐

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | Array&lt;[Block](#model-block)&gt; | 是 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `draftId` | String | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | Boolean | 条件 | 以 AI 结果覆盖已有作品时必须为 true |

<a id="model-journalack"></a>
### JournalAck · 手帐保存回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | Integer | 是 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 最后更新时间 |

<a id="model-journalsummary"></a>
### JournalSummary · 手帐摘要

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | Integer | 是 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |

<a id="model-journal"></a>
### Journal · 可恢复的作品

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | Integer | 是 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `tripId` | String | 是 | 所属旅行 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | Array&lt;[Block](#model-block)&gt; | 是 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `template` | [Template](#model-template) | 是 | 已保存的排版模板快照 |
| `createdAt` | Long | 是 | 创建时间 |

<a id="model-journalsummarypage"></a>
### JournalSummaryPage · 手帐分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[JournalSummary](#model-journalsummary)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-exportinput"></a>
### ExportInput · 相册导出请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-exportack"></a>
### ExportAck · 导出受理回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `exportId` | String | 是 | 导出任务 ID |
| `status` | String | 是 | 受理时为 queued。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |

<a id="model-exportfile"></a>
### ExportFile · 相册图片

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `index` | Integer | 是 | 按内容顺序编号，从 1 起。≥ 1 |
| `fileName` | String | 是 | 含序号和扩展名 |
| `downloadUrl` | URL | 是 | 临时下载地址 |
| `expireAt` | Long | 是 | 链接过期时间 |
| `fileSize` | Long | 是 | 文件字节数。≥ 1 |

<a id="model-export"></a>
### Export · 导出任务详情

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `exportId` | String | 是 | 导出任务 ID |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `mimeType` | String | 是 | 静态图。`image/png` |
| `status` | String | 是 | queued 排队、running 处理中、succeeded 成功、failed 失败、timeout 超时、cancelled 已取消。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `progress` | Integer | 是 | 百分比，只有成功为 100。0～100 |
| `errorCode` | Integer / null | 是 | 失败、超时或取消时为对应业务码，其他为 null |
| `errorMessage` | String / null | 是 | 可展示的错误提示，正常为 null |
| `retryAfterSec` | Integer / null | 是 | 限流后的建议等待秒数，否则为 null。≥ 0 |
| `files` | Array&lt;[ExportFile](#model-exportfile)&gt; | 是 | 成功时按内容顺序排列，其他状态为 [] |

<a id="model-error"></a>
### Error · 错误响应

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `code` | Integer | 是 | 业务错误码。≥ 1 |
| `message` | String | 是 | 可展示文案 |
| `data` | Object / null | 是 | 固定 null |
| `traceId` | String | 是 | 排查编号 |
| `timestamp` | Long | 是 | 服务端时间 |

<a id="model-done"></a>
### Done · 操作回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `done` | Boolean | 是 | 业务操作已提交 |
| `updatedAt` | Long | 是 | 最后更新时间 |

<a id="model-confirm"></a>
### Confirm · 确认操作

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-versionconfirm"></a>
### VersionConfirm · 确认特定版本

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-taskshort"></a>
### TaskShort · 任务索引

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `taskId` | String | 是 | 任务 ID |
| `taskType` | String | 是 | 任务类型。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | String | 是 | 当前状态。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `sourceId` | String | 否 | 来源消息或草稿 ID |

<a id="model-taskshortpage"></a>
### TaskShortPage · 任务分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[TaskShort](#model-taskshort)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-edittrip"></a>
### EditTrip · 编辑规划前信息

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 当前旅行版本。≥ 1 |
| `requirements` | [TripInput](#model-tripinput) | 是 | 完整需求 |

<a id="model-uploadstate"></a>
### UploadState · 上传会话状态

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `uploadId` | String | 是 | 上传会话，绑定当前账号和旅行 |
| `status` | String | 是 | 上传中、待登记、已登记、已到期。`uploading` / `uploaded` / `registered` / `expired` |
| `completed` | Array&lt;[PartReceipt](#model-partreceipt)&gt; | 是 | 已完成分片 |
| `materialId` | String / null | 是 | 登记完成后可用 |

<a id="model-liveinput"></a>
### LiveInput · 实况媒体配对

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `stillId` | String | 是 | 已上传的静态照片 ID |
| `motionId` | String | 是 | 已上传的配对视频 ID |
| `pairKey` | String | 是 | 同一设备素材配对标识 |

<a id="model-references"></a>
### References · 素材删除影响

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalIds` | Array&lt;String&gt; | 是 | 引用作品。每项最多 128 字符 |
| `recordIds` | Array&lt;String&gt; | 是 | 引用消息。每项最多 128 字符 |
| `postIds` | Array&lt;String&gt; | 是 | 涉及公开快照。每项最多 128 字符 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-transform"></a>
### Transform · 路线图片变换

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `x` | Number | 是 | 相对块左上角水平位移，逻辑 px |
| `y` | Number | 是 | 垂直位移，逻辑 px |
| `scale` | Number | 是 | 等比缩放。0.1～10 |
| `rotation` | Number | 是 | 顺时针角度。-360～360 |

<a id="model-policies"></a>
### Policies · 生效协议

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `termsVersion` | String | 是 | 用户协议版本 |
| `privacyVersion` | String | 是 | 隐私政策版本 |
| `termsUrl` | URL | 是 | 协议正文 |
| `privacyUrl` | URL | 是 | 隐私政策正文 |

<a id="model-accept"></a>
### Accept · 同意协议

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `termsVersion` | String | 是 | 用户协议版本 |
| `privacyVersion` | String | 是 | 隐私政策版本 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-sendcode"></a>
### SendCode · 验证码请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `phone` | String | 是 | 带国家码的手机号，示例不可用。1～20 字符 |
| `purpose` | String | 是 | 使用目的。`login` / `delete_account` |

<a id="model-challenge"></a>
### Challenge · 验证请求

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `challengeId` | String | 是 | 验证流水 ID |
| `expireAt` | Long | 是 | 到期时间 |
| `retryAfterSec` | Integer | 是 | 允许再次申请前的等待秒数。≥ 1 |

<a id="model-login"></a>
### Login · 验证并登录

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `challengeId` | String | 是 | 登录验证流水 ID |
| `code` | String | 是 | 短信验证码，示例无效。1～10 字符 |
| `consent` | [Accept](#model-accept) | 是 | 同意当前协议 |

<a id="model-session"></a>
### Session · 会话

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `accountId` | String | 是 | 账号 ID |
| `role` | String | 是 | 账号类型。`user` / `guest` |
| `accessToken` | String | 是 | 业务访问令牌，仅示例 |
| `expireAt` | Long | 是 | 到期时间 |
| `refreshToken` | String / null | 是 | 正式用户续期凭证，游客为 null |
| `isNew` | Boolean | 是 | 是否首次注册 |
| `refreshExpireAt` | Long / null | 否 | 正式账号刷新令牌过期时间，游客可省略 |

<a id="model-refresh"></a>
### Refresh · 续期凭证

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `refreshToken` | String | 是 | 当前刷新令牌 |

<a id="model-prefs"></a>
### Prefs · 可修改的个人资料

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `nickname` | String | 是 | 昵称。1～40 字符 |
| `avatarMaterialId` | String / null | 是 | 本人授权图片，null 为默认头像 |
| `cloudSync` | Boolean | 是 | 是否允许主动同步本地草稿 |
| `trackConsent` | Boolean | 是 | 是否允许本次授权范围内采集位置 |
| `cameraConsent` | Boolean | 否 | 相机授权记录，实际以设备为准 |
| `microphoneConsent` | Boolean | 否 | 麦克风授权记录 |
| `albumConsent` | Boolean | 否 | 系统相册授权记录 |

<a id="model-profile"></a>
### Profile · 个人中心

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `accountId` | String | 是 | 账号 ID |
| `profile` | [Prefs](#model-prefs) | 是 | 资料和授权偏好 |
| `replyStyle` | String | 是 | 暖心陪伴、理性节约、简洁客观。`warm` / `frugal` / `concise` |
| `currentTripId` | String / null | 是 | 当前旅行，可空 |
| `acceptedAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `termsVersion` | String | 是 | 用户协议版本 |
| `privacyVersion` | String | 是 | 隐私政策版本 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-prefswrite"></a>
### PrefsWrite · 修改资料和授权

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `profile` | [Prefs](#model-prefs) | 是 | 整份资料，无需提交系统权限状态 |

<a id="model-erase"></a>
### Erase · 账号注销确认

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `challengeId` | String | 是 | 注销专用验证流水 |
| `code` | String | 是 | 注销验证码。1～10 字符 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-tripcard"></a>
### TripCard · 工作台卡片

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `trip` | [Trip](#model-trip) | 是 | 旅行概要 |
| `materialCount` | Integer | 是 | 素材总量。≥ 0 |
| `journalCount` | Integer | 是 | 手帐数。≥ 0 |
| `spentMinor` | Integer | 是 | 金额，币种最小单位，CNY 为分。≥ 0 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |

<a id="model-home"></a>
### Home · 工作台

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `currentTripId` | String / null | 是 | 无旅行时为 null |
| `current` | [TripCard](#model-tripcard) | 否 | 存在当前旅行时返回 |
| `recent` | Array&lt;[TripCard](#model-tripcard)&gt; | 是 | 最近访问的历史旅行，完整列表走 4.2 |

<a id="model-choosetrip"></a>
### ChooseTrip · 切换当前旅行

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |

<a id="model-tripstatus"></a>
### TripStatus · 旅行状态变更

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `status` | String | 是 | 目标状态。`draft` / `active` / `ended` / `journaled` / `archived` |

<a id="model-ideas"></a>
### Ideas · 推荐输入

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `description` | String | 是 | 至少含时长、预算、偏好之一。1～500 字符 |
| `days` | Integer | 否 | 用户修正的天数。1～30 |
| `budgetMinor` | Integer | 否 | 用户预算，单位分。≥ 0 |
| `preferences` | Array&lt;String&gt; | 否 | 用户修正后优先采用的标签 |
| `exclude` | Array&lt;String&gt; | 否 | 换一批时排除已展示目的地 |

<a id="model-idea"></a>
### Idea · 候选目的地

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `destination` | String | 是 | 目的地 |
| `match` | Integer | 是 | 相对匹配参考分，不是概率。0～100 |
| `days` | Integer | 是 | 建议天数。≥ 1 |
| `perPersonMinor` | Integer | 是 | 预估人均预算，分。≥ 0 |
| `tags` | Array&lt;String&gt; | 是 | 匹配标签 |
| `reason` | String | 是 | 推荐依据 |

<a id="model-choices"></a>
### Choices · 推荐结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `parsed` | [Ideas](#model-ideas) | 是 | 可修改的偏好 |
| `list` | Array&lt;[Idea](#model-idea)&gt; | 是 | 至少两个候选。至少 2 项 |

<a id="model-messageinput"></a>
### MessageInput · 统一输入

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String / null | 是 | 开启旅行前传 null，仅限创建或推荐 |
| `clientMessageId` | String | 是 | 客户端稳定消息 ID |
| `text` | String | 二选一 | 文字或指令。1～4000 字符 |
| `mediaIds` | Array&lt;String&gt; | 二选一 | 同旅行的媒体 ID 数组。0～20 项，每项最多 128 字符 |
| `recordedAt` | Long | 否 | 事件发生时间，Unix 秒 |
| `location` | [Point](#model-point) | 否 | 仅限已授权坐标 |
| `replyTo` | String | 否 | 补充信息时指向被追问的消息 |

<a id="model-message"></a>
### Message · 会话消息

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `messageId` | String | 是 | 消息 ID |
| `role` | String | 是 | 发送者。`user` / `assistant` |
| `text` | String | 是 | 正文或助手回执 |
| `mediaIds` | Array&lt;String&gt; | 是 | 同旅行的媒体 ID 数组。0～20 项，每项最多 128 字符 |
| `recordId` | String / null | 是 | 关联原始记录，非记录类消息可空 |
| `createdAt` | Long | 是 | 创建时间 |
| `intent` | String | 否 | 助手消息回放时保留意图。`save` / `organize` / `expense` / `replan` / `navigate` / `generate` / `style` / `query` / `create_trip` / `recommend` / `clarify` |
| `taskId` | String | 否 | 从聊天历史恢复异步进度 |
| `targetId` | String | 否 | 结果资源 ID |
| `pending` | [Pending](#model-pending) | 否 | 仍有效的待确认请求 |

<a id="model-pending"></a>
### Pending · 待确认操作

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `commandId` | String | 是 | 待确认操作 ID |
| `summary` | String | 是 | 展示具体影响 |
| `missingFields` | Array&lt;String&gt; | 是 | 只追问缺失项 |
| `expireAt` | Long | 是 | 到期时间 |

<a id="model-reply"></a>
### Reply · 助手处理结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `intent` | String | 是 | 识别的意图。`save` / `organize` / `expense` / `replan` / `navigate` / `generate` / `style` / `query` / `create_trip` / `recommend` / `clarify` |
| `message` | [Message](#model-message) | 是 | 服务端回执 |
| `replyStyle` | String | 是 | 暖心陪伴、理性节约、简洁客观。`warm` / `frugal` / `concise` |
| `pending` | [Pending](#model-pending) | 否 | 信息不全或操作需确认时返回 |
| `task` | [TaskAck](#model-taskack) | 否 | 已受理的异步任务 |
| `target` | String | 否 | 前端跳转目标。`home` / `materials` / `ledger` / `plan` / `navigation` / `journal` / `organization` / `recommendations` |
| `targetId` | String | 否 | 目标资源 ID，与 target 配套 |
| `recommendations` | [Choices](#model-choices) | 否 | 推荐目的地时返回 |
| `inputMessageId` | String | 是 | 本次已持久化的用户消息 ID，指令整理时作为 commandMessageId |
| `recordState` | String | 否 | 本次原始记录的状态。`pending` / `processing` / `organized` / `partial` / `booked` |

<a id="model-commanddecision"></a>
### CommandDecision · 确认或放弃操作

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `decision` | String | 是 | 用户选择。`confirm` / `cancel` |
| `supplement` | String | 否 | 只补充所缺字段，仍不明确时继续追问。1～500 字符 |

<a id="model-messagepage"></a>
### MessagePage · 会话消息分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Message](#model-message)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-record"></a>
### Record · 原始记录

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `recordId` | String | 是 | 原始记录 ID |
| `tripId` | String | 是 | 所属旅行 ID |
| `text` | String | 是 | 文字或指令。1～4000 字符 |
| `mediaIds` | Array&lt;String&gt; | 是 | 同旅行的媒体 ID 数组。0～20 项，每项最多 128 字符 |
| `recordedAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `status` | String | 是 | 待整理、处理中、已整理、部分失败、已入账。`pending` / `processing` / `organized` / `partial` / `booked` |
| `notes` | Array&lt;String&gt; | 是 | 用户补充，不修改原文 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |
| `messageId` | String | 否 | 原消息 ID |
| `location` | [Point](#model-point) | 否 | 用户明确附加的位置 |

<a id="model-note"></a>
### Note · 追加说明

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `note` | String | 是 | 补充原始信息。1～500 字符 |

<a id="model-recordpage"></a>
### RecordPage · 记录分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Record](#model-record)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-organizeinput"></a>
### OrganizeInput · 发起整理

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `commandMessageId` | String | 是 | 包含用户明确整理要求的消息 ID |
| `scope` | String | 是 | 处理范围。`trip` / `date` / `records` |
| `recordIds` | Array&lt;String&gt; | 条件 | records 时必填。至少 1 项，每项最多 128 字符 |
| `date` | Date | 条件 | date 时必填，按旅行当地时间解释 |
| `retryBatchId` | String | 否 | 部分失败重试时带入旧批次，必须重新明确指令，只选失败记录 |

<a id="model-finding"></a>
### Finding · 整理条目

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `itemId` | String | 是 | 条目 ID |
| `recordId` | String | 是 | 原始记录 ID |
| `category` | String | 是 | 地点、见闻、录音、图片视频或消费。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | String | 是 | 文字或指令。1～4000 字符 |
| `mediaIds` | Array&lt;String&gt; | 是 | 同旅行的媒体 ID 数组。0～20 项，每项最多 128 字符 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `stopId` | String | 否 | 地点关联行程节点 |
| `expenseId` | String | 否 | 仅已确认的账目 ID |
| `pending` | [Pending](#model-pending) | 否 | 金额不明时返回待确认信息 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-groupcount"></a>
### GroupCount · 分类计数

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `category` | String | 是 | 分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `count` | Integer | 是 | 成功条目数。≥ 0 |

<a id="model-parseissue"></a>
### ParseIssue · 失败记录

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `recordId` | String | 是 | 原始记录 ID |
| `errorCode` | Integer | 是 | 错误码 |
| `reason` | String | 是 | 失败原因 |

<a id="model-organized"></a>
### Organized · 五类整理摘要

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `batchId` | String | 是 | 整理批次 |
| `status` | String | 是 | 全成功或部分失败。`complete` / `partial` |
| `groups` | Array&lt;[GroupCount](#model-groupcount)&gt; | 是 | 五类全部返回，无条目填 0。5～5 项 |
| `failures` | Array&lt;[ParseIssue](#model-parseissue)&gt; | 是 | 失败项 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-findingpage"></a>
### FindingPage · 分类条目分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Finding](#model-finding)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-correctitem"></a>
### CorrectItem · 纠正整理结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `category` | String | 是 | 修改后的分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | String | 是 | 文字或指令。1～4000 字符 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |

<a id="model-previewrequest"></a>
### PreviewRequest · 生成预览条件

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `batchId` | String | 是 | 成功整理批次 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `instruction` | String | 否 | 0～300 字，可留空。0～300 字符 |
| `includeExpenses` | Boolean | 是 | 仅纳入已确认的有效账目 |
| `templateId` | String | 是 | 模板标识 |
| `templateVersion` | Integer | 是 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `otherBatchIds` | Array&lt;String&gt; | 否 | 合并多次整理的更多同旅行批次，预览时冻结各自版本。每项最多 128 字符 |

<a id="model-draftresult"></a>
### DraftResult · 待确认手帐草稿

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `draftId` | String | 是 | 本次候选草稿 |
| `content` | [JournalInput](#model-journalinput) | 是 | 可供编辑器直接加载的块结构 |
| `expireAt` | Long | 是 | 到期时间 |
| `sourceBatchIds` | Array&lt;String&gt; | 否 | 参与生成的已整理批次。每项最多 128 字符 |

<a id="model-generatedraft"></a>
### GenerateDraft · 生成整本手帐

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `draftId` | String | 是 | 预览草稿 ID |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-expenseinput"></a>
### ExpenseInput · 手动补记

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `amountMinor` | Integer | 是 | 消费金额，必须大于零。≥ 1 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `category` | String | 是 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `note` | String | 是 | 备注，可空字符串。0～300 字符 |
| `splitMode` | String | 是 | 个人或均摊。`personal` / `equal` |
| `splitCount` | Integer | 是 | 个人填 1，均摊不超过同行人数。≥ 1 |

<a id="model-expenseedit"></a>
### ExpenseEdit · 修改流水

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `amountMinor` | Integer | 是 | 消费金额，必须大于零。≥ 1 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `category` | String | 是 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `note` | String | 是 | 备注，可空字符串。0～300 字符 |
| `splitMode` | String | 是 | 个人或均摊。`personal` / `equal` |
| `splitCount` | Integer | 是 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

<a id="model-expense"></a>
### Expense · 已确认流水

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `expenseId` | String | 是 | 流水 ID |
| `tripId` | String | 是 | 所属旅行 ID |
| `amountMinor` | Integer | 是 | 消费金额，必须大于零。≥ 1 |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `category` | String | 是 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `note` | String | 是 | 备注，可空字符串。0～300 字符 |
| `splitMode` | String | 是 | 个人或均摊。`personal` / `equal` |
| `splitCount` | Integer | 是 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `source` | String | 是 | 原始来源，编辑后保留。`assistant` / `manual` |
| `recordId` | String | 否 | 原始记录 ID |
| `updatedAt` | Long | 是 | 最后更新时间 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-budget"></a>
### Budget · 旅行预算

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `currency` | String | 是 | 三位币种代码，本稿默认 CNY。#RRGGBB |
| `budgetMinor` | Integer / null | 是 | null 表示未设置预算。≥ 0 |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

<a id="model-categoryspend"></a>
### CategorySpend · 分类花费

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `category` | String | 是 | 类别。`transport` / `lodging` / `food` / `ticket` / `other` |
| `amountMinor` | Integer | 是 | 金额，币种最小单位，CNY 为分。≥ 0 |

<a id="model-ledger"></a>
### Ledger · 实时统计

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `tripId` | String | 是 | 所属旅行 ID |
| `totalMinor` | Integer | 是 | 金额，币种最小单位，CNY 为分。≥ 0 |
| `perPersonMinor` | Integer | 是 | 总花费除同行总人数，四舍五入至分。≥ 0 |
| `travelers` | Integer | 是 | 同行人数。≥ 1 |
| `budget` | [Budget](#model-budget) | 是 | 预算与币种 |
| `budgetStatus` | String | 是 | 预算状态。`unset` / `within` / `over` |
| `categories` | Array&lt;[CategorySpend](#model-categoryspend)&gt; | 是 | 各类金额，前端按总额画环图，0 元时展示空状态。5～5 项 |

<a id="model-expensepage"></a>
### ExpensePage · 消费流水分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[Expense](#model-expense)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-navigate"></a>
### Navigate · 导航起点与目标

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `from` | [Point](#model-point) | 是 | 当前位置或手动选定的起点 |
| `nextStopId` | String | 是 | 下一站节点 ID |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

<a id="model-step"></a>
### Step · 导航步骤

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `instruction` | String | 是 | 道路或换乘提示 |
| `distanceM` | Integer | 是 | 米。≥ 0 |
| `durationSec` | Integer | 是 | 秒。≥ 0 |

<a id="model-modetime"></a>
### ModeTime · 方式估算

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `durationSec` | Integer / null | 是 | 不可用则 null。≥ 0 |

<a id="model-navpreview"></a>
### NavPreview · 导航预览

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `nextStop` | [Stop](#model-stop) | 是 | 下一站 |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `polyline` | Array&lt;[Point](#model-point)&gt; | 是 | GCJ02 路线点序列。至少 2 项 |
| `distanceM` | Integer | 是 | 剩余米数。≥ 0 |
| `durationSec` | Integer | 是 | 预计剩余秒数。≥ 0 |
| `trafficLights` | Integer / null | 是 | 红绿灯数。≥ 0 |
| `traffic` | String / null | 是 | 实时路况说明 |
| `steps` | Array&lt;[Step](#model-step)&gt; | 是 | 步骤列表 |
| `alternatives` | Array&lt;[ModeTime](#model-modetime)&gt; | 是 | 各方式预计时长 |
| `provider` | String | 是 | 地图服务来源。`amap` |

<a id="model-navigation"></a>
### Navigation · 导航状态

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `navId` | String | 是 | 导航会话 |
| `tripId` | String | 是 | 所属旅行 ID |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `status` | String | 是 | 正常、偏航、修正中、结束。`active` / `deviated` / `correcting` / `ended` |
| `nextStop` | [Stop](#model-stop) | 是 | 下一站 |
| `mode` | String | 是 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `polyline` | Array&lt;[Point](#model-point)&gt; | 是 | GCJ02 路线点序列。至少 2 项 |
| `distanceM` | Integer | 是 | 剩余米数。≥ 0 |
| `durationSec` | Integer | 是 | 预计剩余秒数。≥ 0 |
| `trafficLights` | Integer / null | 是 | 红绿灯数。≥ 0 |
| `traffic` | String / null | 是 | 实时路况说明 |
| `steps` | Array&lt;[Step](#model-step)&gt; | 是 | 步骤列表 |
| `alternatives` | Array&lt;[ModeTime](#model-modetime)&gt; | 是 | 各方式预计时长 |
| `provider` | String | 是 | 地图服务来源。`amap` |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-fixpoint"></a>
### FixPoint · 设备定位

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `point` | [Point](#model-point) | 是 | 已授权的当前坐标 |
| `sampledAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `accuracyM` | Number | 是 | 定位精度，米 |

<a id="model-detourpoi"></a>
### DetourPoi · 顺路建议

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `poi` | [Poi](#model-poi) | 是 | 候选景点 |
| `distanceM` | Integer | 是 | 米。≥ 0 |
| `etaSec` | Integer | 是 | 预计到达用时，秒。≥ 0 |
| `rating` | Number / null | 是 | 评分，缺失时 null |
| `stayMin` | Integer | 是 | 建议停留分钟。≥ 1 |

<a id="model-detour"></a>
### Detour · 偏航详情

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `deviationId` | String | 是 | 偏航事件 ID |
| `distanceM` | Integer | 是 | 偏离米数。≥ 0 |
| `nearest` | [Point](#model-point) | 是 | 原路线最近位置 |
| `lateSec` | Integer | 是 | 预计迟到秒数。≥ 0 |
| `choices` | Array&lt;[DetourPoi](#model-detourpoi)&gt; | 是 | 顺路建议，无时 [] |

<a id="model-decideroute"></a>
### DecideRoute · 导航动作

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `planVersion` | Integer | 是 | 规划版本。≥ 1 |
| `action` | String | 是 | 修正、加点、忽略、切换交通、进入下一站、结束。`correct` / `add` / `ignore` / `switch` / `next` / `end` |
| `deviationId` | String | 条件 | correct、add、ignore 必传 |
| `poiId` | String | 条件 | add 必传 |
| `mode` | String | 条件 | switch 必传。`walk` / `drive` / `transit` / `cycle` |
| `decision` | String | 条件 | add 或涉及预订变动时必传。`confirmed` |
| `from` | [Point](#model-point) | 条件 | 重新算路时必传 |

<a id="model-sample"></a>
### Sample · 轨迹采样

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `sampleId` | String | 是 | 端侧稳定采样编号 |
| `point` | [Point](#model-point) | 是 | GCJ02 采样点 |
| `sampledAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `source` | String | 是 | 数据来源。`gps` / `navigation` / `checkin` / `manual` |
| `staySec` | Integer | 是 | 停留秒数。≥ 0 |
| `poiId` | String / null | 否 | 景点 ID，null 代表未归类 |
| `added` | Boolean | 否 | 临时新增点 |
| `navId` | String | 否 | 来源为导航时绑定会话 |

<a id="model-samples"></a>
### Samples · 批量采样上报

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `samples` | Array&lt;[Sample](#model-sample)&gt; | 是 | 按时间升序，按账号、旅行与 sampleId 去重。1～500 项 |

<a id="model-track"></a>
### Track · 实际路线

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `trackId` | String | 是 | 轨迹 ID |
| `distanceM` | Integer | 是 | 实际路线估算长度，米。≥ 0 |
| `stopCount` | Integer | 是 | 停留点数量。≥ 0 |
| `addedCount` | Integer | 是 | 临时新增点数量。≥ 0 |
| `points` | Array&lt;[Point](#model-point)&gt; | 是 | 顺序点列。至少 2 项 |
| `version` | Integer | 是 | 当前版本，从 1 起算。≥ 1 |

<a id="model-trackedit"></a>
### TrackEdit · 手动调整路线

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `points` | Array&lt;[Point](#model-point)&gt; | 是 | 按移动顺序提交，保留未经修改的原始采样。至少 2 项 |

<a id="model-trackbuild"></a>
### TrackBuild · 生成或重新生成实际路线

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `baseVersion` | Integer | 是 | 首次为 0，重新生成必须提供当前版本。≥ 0 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-maprender"></a>
### MapRender · 路线预览输入

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `source` | String | 是 | 来源。`planned` / `actual` |
| `sourceVersion` | Integer | 是 | 计划或实际路线版本。≥ 1 |

<a id="model-mappreview"></a>
### MapPreview · 透明路线预览

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `previewId` | String | 是 | 预览 ID |
| `url` | URL | 是 | 临时预览地址 |
| `expireAt` | Long | 是 | 到期时间 |

<a id="model-mapsave"></a>
### MapSave · 确认导入

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `previewId` | String | 是 | 预览 ID |
| `target` | String | 是 | 存入素材箱或插入手帐。`library` / `journal` |
| `journalId` | String | 条件 | 手帐 ID |
| `version` | Integer | 条件 | 待修改资源的当前版本。≥ 1 |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-mapsaved"></a>
### MapSaved · 导入回执

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `materialId` | String | 是 | 透明路线素材 ID |
| `journal` | [JournalAck](#model-journalack) | 否 | 插入手帐后回传版本 |
| `blockId` | String | 否 | 新增 route 块 ID |

<a id="model-publish"></a>
### Publish · 公开或撤回

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `visibility` | String | 是 | 公开或转私密。`public` / `private` |
| `decision` | String | 是 | 用户已明确确认。`confirmed` |

<a id="model-publication"></a>
### Publication · 作品发布状态

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `postId` | String / null | 是 | 未公开过可空 |
| `status` | String | 是 | 审核中、已公开、驳回、私有。`reviewing` / `published` / `rejected` / `private` |
| `reason` | String | 否 | 驳回原因 |

<a id="model-postcard"></a>
### PostCard · 公开手帐卡片

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `postId` | String | 是 | 公开作品 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `cover` | URL | 是 | 公开封面 |
| `author` | String | 是 | 公开昵称 |
| `pageCount` | Integer | 是 | 发布快照按导出排版计算的展示页数。≥ 1 |
| `publishedAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `visibility` | String | 是 | 公开标记。`public` |
| `likes` | Integer | 是 | 点赞总数。≥ 0 |
| `favorites` | Integer | 是 | 收藏总数。≥ 0 |
| `liked` | Boolean | 是 | 我是否点赞 |
| `favorited` | Boolean | 是 | 我是否收藏 |

<a id="model-publicblock"></a>
### PublicBlock · 公开内容块

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | String | 是 | 与手帐块类型对应。`title` / `text` / `image` / `video` / `audio` / `itinerary` / `observation` / `route` / `expense` / `live_photo` |
| `runs` | Array&lt;[Run](#model-run)&gt; | 否 | 展示文字 |
| `caption` | String | 否 | 说明 |
| `previewUrl` | URL | 否 | 公开衍生媒体短期地址 |
| `posterUrl` | URL | 否 | 视频首帧或实况封面 |
| `durationMs` | Integer | 否 | 音视频时长。≥ 0 |
| `waveform` | Array&lt;Number&gt; | 否 | 音频波形 |
| `transform` | [Transform](#model-transform) | 否 | 图块位置 |

<a id="model-publicpost"></a>
### PublicPost · 完整公开手帐

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `postId` | String | 是 | 公开作品 ID |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `cover` | URL | 是 | 公开封面 |
| `author` | String | 是 | 公开昵称 |
| `pageCount` | Integer | 是 | 发布快照按导出排版计算的展示页数。≥ 1 |
| `publishedAt` | Long | 是 | 事件发生时间，Unix 秒 |
| `visibility` | String | 是 | 公开标记。`public` |
| `likes` | Integer | 是 | 点赞总数。≥ 0 |
| `favorites` | Integer | 是 | 收藏总数。≥ 0 |
| `liked` | Boolean | 是 | 我是否点赞 |
| `favorited` | Boolean | 是 | 我是否收藏 |
| `template` | [Template](#model-template) | 是 | 公开排版快照 |
| `blocks` | Array&lt;[PublicBlock](#model-publicblock)&gt; | 是 | 按顺序展示完整内容。至少 1 项 |
| `shareUrl` | URL | 是 | 仅指向当前公开详情 |
| `expireAt` | Long | 是 | 到期时间 |

<a id="model-react"></a>
### React · 设置互动状态

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `liked` | Boolean | 是 | 目标点赞状态 |
| `favorited` | Boolean | 是 | 目标收藏状态 |

<a id="model-report"></a>
### Report · 举报理由

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `reason` | String | 是 | 具体原因。1～300 字符 |

<a id="model-postcardpage"></a>
### PostCardPage · 社区作品分页

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `list` | Array&lt;[PostCard](#model-postcard)&gt; | 是 | 本页记录 |
| `total` | Integer | 是 | 匹配总数。≥ 0 |
| `pageNum` | Integer | 是 | 当前页。≥ 1 |
| `pageSize` | Integer | 是 | 每页条数。1～50 |
| `pages` | Integer | 是 | 总页数。≥ 0 |

<a id="model-review"></a>
### Review · 内容审核结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `result` | String | 是 | 通过、拒绝、下架。`approve` / `reject` / `hide` |
| `reason` | String | 条件 | 拒绝或下架时必填。1～300 字符 |
| `journalVersion` | Integer | 是 | 待修改资源的当前版本。≥ 1 |

<a id="model-shareinput"></a>
### ShareInput · 导出设置

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `journalId` | String | 是 | 手帐 ID |
| `version` | Integer | 是 | 待修改资源的当前版本。≥ 1 |
| `format` | String | 是 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | Boolean | 是 | 是否另附音视频档案包 |

<a id="model-summary"></a>
### Summary · 分享预览

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `title` | String | 是 | 手帐名称。1～60 字符 |
| `summary` | String | 是 | 可直接复制的文字摘要 |
| `imageCount` | Integer | 是 | 图片数量。≥ 0 |
| `videoCount` | Integer | 是 | 视频数量。≥ 0 |
| `audioCount` | Integer | 是 | 录音数量。≥ 0 |
| `warning` | String | 是 | 静态导出差异提示 |

<a id="model-outputfile"></a>
### OutputFile · 导出文件

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `name` | String | 是 | 文件名 |
| `mimeType` | String | 是 | 内容类型 |
| `size` | Long | 是 | 字节。≥ 1 |
| `url` | URL | 是 | 私有下载链接 |
| `expireAt` | Long | 是 | 到期时间 |

<a id="model-packageresult"></a>
### PackageResult · 导出包结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `format` | String | 是 | 实际格式。`long_image` / `pdf` / `xiaohongshu` / `archive` / `account` |
| `summary` | String | 是 | 可复制摘要 |
| `files` | Array&lt;[OutputFile](#model-outputfile)&gt; | 是 | 按顺序发送，含按需附加的 ZIP。至少 1 项 |

<a id="model-health"></a>
### Health · 探针结果

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `status` | String | 是 | 服务健康。`ok` |

<a id="s26"></a>
# 26. 联调、自测与互审

## 26.1 建议联调次序

1. 分别配置业务、内部和探针地址与测试身份。先创建一趟旅行，记下 tripId、version。内部凭证只保留在后端环境。
2. 生成行程并轮询，读取首版的 poiId、stopId、version 和 planVersion。拖拽后重排，重新打开详情核对节点和路线。
3. 分别上传一张图片、一段录音和一段视频。用同一 poiId 查看分组及列表，拿到三个真实 materialId。
4. 获取风格，分别进行文生图和图生图。用真实生成素材替换混排示例中的图片 ID。取得 templateId 和 templateVersion 后新建手帐，换模板并回读。
5. 导出最后一次保存的版本，在真机核对相册结果。使用另一个测试账号验证数据隔离。

## 26.2 自测用例与验收标准

| 编号 | 操作 | 通过标准 |
| --- | --- | --- |
| T01 | 同键重复创建旅行，修改内容后再用同键 | 同内容只建一条，不同内容返回 10004 |
| T02 | 跨天移动节点、删除中间站、新增景点后重排 | 日程顺序正确，每日路段数为 max(节点数−1,0)，原景点素材仍可读 |
| T03 | 模拟高德无结果、限流、超时或异常 | 空搜索返回空页，异常分别有提示，失败不覆盖旧版 |
| T04 | 使用旧版提交重排或模拟旧任务迟到 | 52002，最新方案与版本保持不变 |
| T05 | 视频分片中断、恢复、重复确认 | 只传缺片，只出现一个素材 ID，原文件可播放 |
| T06 | 上传后丢失确认响应，重发完成登记 | 复用 materialId，本地副本在确认成功前保留 |
| T07 | 同一景点超过一页素材，切换到未归类，模拟 URL 过期 | 列表按筛选条件重置，缓存不串组，临时链接可刷新，未点击不加载整段视频 |
| T08 | 三家服务逐一测试文生图和图生图，记录实际可用组合 | 每种可用组合输出资源可访问，未支持组合有明确提示，原图没有被覆盖 |
| T09 | 模拟润色失败、供应商限流、超时、输出存储失败 | 分别得到 60011、60012、60002、60014，界面保留输入和重试入口 |
| T10 | 普通身份访问内部测评，再用授权身份对比两条记录并评分 | 普通身份被拒，授权记录包含三段提示词和结果，评分可回读 |
| T11 | 图文音视频混排，拖动、删块、换模板、保存后重启 | 块 ID、顺序、富文本和模板正确恢复，录音视频可播放，删块不删素材 |
| T12 | 两次提交相同手帐版本但使用不同操作键 | 第二次返回 70002，前端保留草稿 |
| T13 | 账号 B 访问 A 的旅行、素材、任务、手帐和导出 | 不返回私有数据、文件地址或可识别内容 |
| T14 | 拒绝相册权限或模拟部分图片写入失败 | 不误报保存成功，授权后只补存失败项 |
| T15 | 取消生成与导出，随后模拟供应商返回 | 取消成功后不回写迟到结果，已有文件与手帐不受影响 |

## 26.3 从新账号到完整手帐的验收路径

**最短可测试流程**　以两个测试账号 A、B 和一个独立游客会话执行。所有示例 ID 都要替换为上一步真实回执。执行异步任务时先查 7.1，终态为 succeeded 后再取对应结果。

| 步骤 | 请求顺序 | 必须检查的结果 |
| --- | --- | --- |
| 01 开机 | 24.1 → 24.2 → 14.1 → 14.2 → 14.3 → 14.8 | 新账号能读取协议、会话和个人资料。游客走 14.4，不能读写私人旅行。 |
| 02 当前旅行 | 15.1 → 15.5 → 4.1 → 15.2 → 15.3 | 无旅行时正确显示创建入口，推荐至少两项。选择后首页和助手均指向同一 tripId。 |
| 03 规划 | 6.1 → 7.1 → 6.2 → 6.3 | 使用切换状态后的最新版本。新建及重排的路线均可回读，错误版本不覆盖新数据。 |
| 04 记录 | 8.1 → 直传 → 8.2 → 16.1 → 16.2 → 16.4 | 用途选 attachment，消息含 mediaIds，记录为 pending，尚无消费入账或自动分类。 |
| 05 风格与追问 | 16.1 → 16.3 → 19.1 → 19.3 | 先发切换风格指令，再发缺少分摊的记账指令。追问前不入账，确认后仅一条。 |
| 06 整理 | 16.1 → 7.1 → 17.2 → 17.3 → 17.4 | 明确整理指令若已返回任务则不要再次提交 17.1。在独立整理页确认范围后，可凭 inputMessageId 发起 17.1。五类统计与条目一致。 |
| 07 生成 | 12.1 → 18.1 → 18.2 → 7.1 → 12.2 → 12.5 | 未整理先拦截。将最终草稿 content 和 draftId 保存为作品，重新生成不覆盖现有手动修改。 |
| 08 导航 | 20.1 → 20.2 → 20.4 → 20.5 → 20.3 | 切换四种交通方式。模拟偏航后分别验证修正、忽略和确认加点，同步检查当日行程。 |
| 09 回顾 | 21.1 → 21.2 → 7.1 → 21.3 → 21.4 → 21.5 → 21.6 | 真实轨迹含绕行或临时点。计划与实际图分别导入，换背景无白底，拖动缩放旋转后能恢复。 |
| 10 社区 | 22.1 → 22.7 → 22.2 → 22.3 → 22.4 → 22.5 → 22.1 | 审核仅内部身份执行。B 能看公开快照且不能访问 A 的原件，撤回后分享入口失效。 |
| 11 分享 | 23.1 → 23.2 → 7.1，另测 13.1 → 13.2 | 逐个检查长图、PDF、小红书图片和摘要、档案音视频、相册权限与部分失败。导出不自动发布。 |
| 12 个人资料 | 14.9 → 14.11 → 7.1 → 15.4 → 14.2 → 14.10 | 使用可清理测试账号，先导出验证，再分别检查删除与会话失效。生产账号不用于破坏性测试。 |

## 26.4 降级、性能与边界测试

| 场景 | 验收结果 |
| --- | --- |
| 断网与乱序 | 相同消息、分片和任务请求重复提交不重复处理；切换旅行后迟到响应不覆盖新页面。 |
| 整理部分失败 | 保留原始项和已成功分类，只重试失败记录。未确认、删除的账目不能进入手帐。 |
| 实况照片 | 静态图与短视频一起上传，归组后计数为一条；配对不符可重新选择。 |
| 位置权限撤回 | 设备停止采集，服务端拒绝新定位；无轨迹时可手动标点，不以计划冒充实测。 |
| 权限和隐私 | 游客点赞应引导登录，用户接口不得执行审核。未获授权媒体不可公开。检查日志无明文敏感内容。 |
| 性能与可用性 | 记录真机、网络和请求时延。正常网络下首页、素材箱及社区首屏 2 秒内展示主要结构；375～430pt 屏幕检查点击区域、空态、加载、报错和重试。 |
| 供应商故障 | 模拟短信、模型、地图、上传与导出异常。已保存记录仍可读取，失败操作有 traceId 和恢复路径。 |
| 删除与过期 | 社区举报可进入处理队列，撤回后公开内容失效。临时链接过期换签，过期任务文件清理后明确提示重建。 |

## 26.5 评审与修订

评审时记录接口编号、环境、版本、预期和实测结果、脱敏 traceId、负责人及修复状态。前后端分别互审，真实外部服务和设备回调通过前保留“待验收”。

| 版本 | 日期 | 说明 |
| --- | --- | --- |
| V1.0 评审稿 | 2026-12-21 | 以 PRD V1.0 全量需求重订，增加部署依赖、数据初始化、17 项需求追踪与跨模块验收。 |
