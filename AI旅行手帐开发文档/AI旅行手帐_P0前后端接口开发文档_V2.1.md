# AI 旅行手帐｜P0 前后端接口开发文档
V2.1　·　2026-12-24　·　联调评审稿　·　业务 API 版本 `v1`

**先做 A1～A6 的 35 个操作。** 短信服务未开通时，后端在隔离开发环境实现 B1 的验证码替身，前端照常调用 14.2、14.3。A7～A9 的 17 个操作可用预置记录、轨迹和公开快照并行开发。B 组按外部服务准备情况逐项联调。

| 分组 | 操作数 | 能交付什么 | 验收前提 |
| --- | --- | --- | --- |
| [A｜可直接开发](#base) | 52 | 身份与会话、旅行、账本、原始记录、手帐、任务及已有数据的读写 | 应用服务、数据库、本地任务进程、测试身份或预置数据 |
| [B｜需接入服务](#external) | 32 | 短信、地图、模型、存储、渲染、公开媒体与审核 | 对接相关服务或配置自建组件后验收完整流程，其中 22.7 仅内部使用 |

统计按 HTTP 方法与路径去重，共 84 个操作。分组依据是该操作能否在本地独立验证核心行为。同一个页面常常使用两组接口，A 组数据读写通过并不表明生成、上传或导航已可用。B 组可先用模拟返回值开发界面，不能据此认定真实集成通过。

**版本依据**　按《AI旅行手帐_PRD(2).md》第 2.1 节与第 5、9、11 章界定第一版，保留 V2.0 的接口编号和路径。本次只纳入 P0。实况照片、长图、PDF、小红书格式按新 PRD 纳入，图片保存用 23.2 生成的文件和手机系统能力。社区保留最小举报、审核与撤回流程。编号不连续是为了方便对照。

**交付边界**　这是供研发评审的契约；示例地址、令牌、定位结果、费用和 ID 均为演示值。没有在真实服务器执行请求。B 组服务既可采购也可自行部署。前后端联调时需替换示例地址与身份，按真实响应串联 ID。

## 阅读导航

| 入口 | 说明 |
| --- | --- |
| [公共规范](#common) | 鉴权、幂等、版本、分页、时间、金额、错误处理 |
| [12 项 P0 联调路径](#journeys) | 按产品页面找接口及前后端边界 |
| [跨模块交接](#gates) | 短信模拟、待整理状态、AI 指令、素材、任务结果、导出 |
| [错误码与恢复](#errors) | 按 HTTP 状态、业务码和任务状态处理 |
| [对象字典](#models) | 所有请求及响应结构，可从每个操作的类型名跳转 |
| [开发自测与验收](#tests) | 跨模块回归场景与团队联调记录 |

| 分组 | 数量 | 操作编号 |
| --- | --- | --- |
| [A1 账号、协议与个人资料](#a1) | 7 | [14.1](#op-policies)、[14.4](#op-guest)、[14.5](#op-refresh)、[14.6](#op-logout)、[14.7](#op-acceptpolicy)、[14.8](#op-me)、[14.9](#op-updateme) |
| [A2 旅行与工作台](#a2) | 8 | [4.1](#op-createtrip)、[4.2](#op-listtrips)、[4.3](#op-edittrip)、[6.2](#op-gettrip)、[15.1](#op-dashboard)、[15.2](#op-choosetrip)、[15.3](#op-changetripstate)、[15.4](#op-erasetrip) |
| [A3 消息保存与原始记录](#a3) | 5 | [16.1](#op-sendmessage)、[16.2](#op-history)、[16.4](#op-records)、[16.5](#op-appendnote)、[16.6](#op-removerecord) |
| [A4 预算、统计与手动流水](#a4) | 6 | [19.1](#op-ledger)、[19.2](#op-budget)、[19.3](#op-expenses)、[19.4](#op-createexpense)、[19.5](#op-editexpense)、[19.6](#op-deleteexpense) |
| [A5 模板与手帐编辑](#a5) | 6 | [12.1](#op-listtemplates)、[12.2](#op-createjournal)、[12.3](#op-savejournal)、[12.4](#op-listjournals)、[12.5](#op-getjournal)、[12.6](#op-removejournal) |
| [A6 共享任务](#a6) | 3 | [7.1](#op-gettask)、[7.2](#op-canceltask)、[7.3](#op-recenttasks) |
| [A7 素材元数据与生图样式](#a7) | 5 | [9.1](#op-materialgroups)、[9.2](#op-listmaterials)、[9.4](#op-tagmaterial)、[9.6](#op-getuses)、[10.1](#op-getimagestyles) |
| [A8 整理结果、草稿与预览](#a8) | 5 | [17.2](#op-findings)、[17.3](#op-correctitem)、[17.4](#op-getbatch)、[18.1](#op-previewdraft)、[23.1](#op-sharepreview) |
| [A9 路线数据与社区状态](#a9) | 7 | [21.1](#op-addsamples)、[21.2](#op-buildtrack)、[21.3](#op-gettrack)、[21.4](#op-edittrack)、[22.2](#op-publication)、[22.5](#op-reaction)、[22.6](#op-flagpost) |
| [B1 验证码与个人数据](#b1) | 4 | [14.2](#op-sendcode)、[14.3](#op-verifylogin)、[14.10](#op-eraseaccount)、[14.11](#op-personaldownload) |
| [B2 高德地图与行程规划](#b2) | 6 | [5.1](#op-searchpois)、[5.2](#op-nearbypois)、[5.3](#op-getroute)、[6.1](#op-startplan)、[6.3](#op-replan)、[15.5](#op-recommend) |
| [B3 文件、实况与生图](#b3) | 7 | [8.1](#op-getuploadticket)、[8.2](#op-confirmupload)、[8.3](#op-getuploadstate)、[9.3](#op-getmaterial)、[9.5](#op-pairlive)、[9.7](#op-removematerial)、[10.2](#op-generateimage) |
| [B4 助手指令、整理与手帐生成](#b4) | 3 | [16.3](#op-answercommand)、[17.1](#op-organize)、[18.2](#op-generatedraft) |
| [B5 实时导航、透明路线与文件导出](#b5) | 8 | [20.1](#op-previewnav)、[20.2](#op-startnav)、[20.3](#op-readnav)、[20.4](#op-offroute)、[20.5](#op-navdecision)、[21.5](#op-routepreview)、[21.6](#op-importmap)、[23.2](#op-makeshare) |
| [B6 完整手帐社区](#b6) | 4 | [22.1](#op-publish)、[22.3](#op-feed)、[22.4](#op-postdetail)、[22.7](#op-reviewpost) |

<a id="common"></a>
## 公共规范

### 环境与访问身份

业务地址使用 `https://api.example.invalid` 占位，内部审核使用 `https://internal.example.invalid`。替换为实际环境后直接拼接相对路径，不加额外前缀。请求和响应按 UTF-8 JSON 编码。上传到对象存储的 PUT 使用凭证指定的独立地址和请求头。

| 请求头 | 何时必传 | 示例及说明 |
| --- | --- | --- |
| Authorization | 见每项访问身份 | `Bearer {accessToken}`。免登录不带；游客只可访问标明允许游客的操作；内部令牌只留在审核服务。 |
| Content-Type | 有请求体 | `application/json` |
| `X-Request-Id` | 是 | `req_7b12`，单次请求唯一标识，重试换新 |
| `X-Client` | 是 | `ios-1.0.0`，客户端名称与版本 |
| `X-Device-Id` | 是 | `inst_01`，应用安装实例标识，内部服务用实例标识 |
| `X-API-Version` | 否 | `v1`，契约版本，默认 v1 |
| `Idempotency-Key` | 接口标有必传 | `action_002`，同一写操作网络重试不变，不同操作换新 |

### 请求与响应示例

```http
POST /trips HTTP/1.1
Host: api.example.invalid
Content-Type: application/json
Authorization: Bearer {accessToken}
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

| 响应字段 | 类型 | 处理方式 |
| --- | --- | --- |
| code | Integer | HTTP 200 且 code=0 表示本次调用成功。任务完成与否另看 status。 |
| message | String | 用户提示文案，程序逻辑依据 code。 |
| data | Object / null | 成功时读取具体业务对象；失败固定 null。 |
| traceId | String | 回显请求编号，缺失时服务端补发。反馈故障只给编号和脱敏信息。 |
| timestamp | Long | Unix 秒。移动端按秒转换，不能当成毫秒。 |

下文每个接口的成功响应只展示 data，外层结构始终相同。失败示例如下，完整映射见[错误码表](#errors)。

```json
{
  "code": 70002,
  "message": "手帐版本冲突",
  "data": null,
  "traceId": "req_conflict_01",
  "timestamp": 1797811200
}
```

### 联调必须遵守的约定

| 主题 | 约定 |
| --- | --- |
| 身份隔离 | 后端从令牌取账号。入参中的旅行、素材、手帐和任务必须属于同一授权范围。跨账号读取私有 ID 按资源不存在处理。公开快照不得使用作者的私有原件链接。 |
| 会话 | 访问令牌失效时合并并发刷新。成功只重试原请求一次，换请求编号并保留原操作键。刷新失败转登录，游客过期直接重建游客会话。 |
| 幂等 | 同一逻辑写操作复用 Idempotency-Key，建议保存 24 小时。按账号或匿名安装实例、方法、目标路径与键判重，同时比对查询参数和请求体。同键不同内容返回 10004。权限检查后先判重再比对版本。 |
| 版本控制 | version 从 1 递增，绑定当前资源，不得混用旅行、手帐、流水、预算和轨迹版本。HTTP 409 保留本地修改，拉取最新版，用户确认后重新提交。 |
| 删除 | Path 和 Query 分开编码，DELETE 不传 JSON。需要二次确认的删除须同时传 version 和 decision=confirmed。仅退出登录不需要删除确认。 |
| 字段 | ID 为 1～128 字符的不透明字符串。必填和允许 null 是两个不同维度；可选字段省略与显式 null 分别遵循字段表。未知枚举应显示兼容提示。 |
| 分页 | pageNum 从 1 开始，pageSize 默认 10、最大 50。pages 为总数除每页条数向上取整；空集合 list=[]、total=0、pages=0。越界保留真实总数。相同时间按资源 ID 稳定排序。 |
| 单位 | 日历日为目的地当地 YYYY-MM-DD。时间戳按秒，媒体长度按毫秒，路线距离按米，通行时间按秒，停留时长看字段后缀。GCJ02 坐标使用 lng、lat。 |
| 金额 | 第一版建议统一 CNY，金额字段使用整数分，3800 表示 38.00 元。总额只计有效已确认流水，人均按旅行总人数四舍五入到分。单笔 splitCount 不改变全程平均口径。 |
| 断网与日志 | 未收到确认前保留本地待传原件、未发送文字、草稿及操作键。重试需重新生成请求编号。日志不写手机号全文、验证码、令牌、原始提示词、精确轨迹和完整签名地址。 |

<a id="journeys"></a>
## 12 项 P0 联调路径

| 需求 | 常用接口顺序 | 条件与分支 |
| --- | --- | --- |
| 账号与旅行 | [14.1](#op-policies) → [14.2](#op-sendcode) → [14.3](#op-verifylogin) → [14.8](#op-me) → [4.1](#op-createtrip) → [15.2](#op-choosetrip) → [15.1](#op-dashboard) | 首次验证创建账号。游客走 14.4。历史旅行走 4.2，手机系统负责权限申请。 |
| AI 助手 | [16.1](#op-sendmessage) → [16.2](#op-history) → [16.4](#op-records) → [16.3](#op-answercommand) | 助手先保存原始内容。需要补充信息时才调 16.3，风格切换只收对话指令。 |
| 行程规划 | [15.5](#op-recommend) → [4.1](#op-createtrip) → [6.1](#op-startplan) → [7.1](#op-gettask) → [6.2](#op-gettrip) → [6.3](#op-replan) | 自选跳过推荐；修改后再查任务。景点检索见 5.1～5.3，生图见 10.1、10.2。 |
| 计划路线导入 | [21.5](#op-routepreview) → [21.6](#op-importmap) → [12.3](#op-savejournal) | source=planned，仅线条和节点。客户端负责拖动、旋转、缩放和删除。 |
| 实时导航 | [20.1](#op-previewnav) → [20.2](#op-startnav) → [20.3](#op-readnav) → [20.4](#op-offroute) → [20.5](#op-navdecision) | 设备端持续定位和识别偏航。加入景点后重新读取 6.2。 |
| 素材箱 | [8.1](#op-getuploadticket) → [8.2](#op-confirmupload) → [9.1](#op-materialgroups) → [9.2](#op-listmaterials) → [9.3](#op-getmaterial) | 两次业务请求之间完成直传。中断恢复查 8.3，实况配对走 9.5。 |
| 旅行账本 | [16.1](#op-sendmessage) → [16.3](#op-answercommand) → [19.1](#op-ledger) → [19.3](#op-expenses) | 金额和分摊明确才入账，19.4 为手动补充。环形图由客户端渲染。 |
| 五类整理 | [16.1](#op-sendmessage) → [17.1](#op-organize) → [7.1](#op-gettask) → [17.4](#op-getbatch) → [17.2](#op-findings) | 已获得 taskId 则跳过 17.1。失败记录可单独重试或手动纠正。 |
| 手帐生成与编辑 | [12.1](#op-listtemplates) → [18.1](#op-previewdraft) → [18.2](#op-generatedraft) → [7.1](#op-gettask) → [12.2](#op-createjournal) → [12.5](#op-getjournal) | 手动编辑可直接从 12.1 到 12.2，更新用 12.3。 |
| 实际路线回顾 | [21.1](#op-addsamples) → [21.2](#op-buildtrack) → [7.1](#op-gettask) → [21.3](#op-gettrack) → [21.4](#op-edittrack) → [21.5](#op-routepreview) → [21.6](#op-importmap) | 只使用授权的实际数据。source=actual，允许手动补点。 |
| 社区 | [22.1](#op-publish) → [22.2](#op-publication) → [22.3](#op-feed) → [22.4](#op-postdetail) → [22.5](#op-reaction) | 审核端独立调 22.7，客户端只查状态。撤回走 22.1，举报走 22.6。 |
| 导出与分享 | [23.1](#op-sharepreview) → [23.2](#op-makeshare) → [7.1](#op-gettask) | 取得图片、PDF、摘要和按需附加的音视频档案。复制与系统保存由客户端完成。 |

<a id="gates"></a>
## 跨模块交接与测试数据

### A 组先跑通的最短路径

1. 后端初始化协议版本、测试用户 A/B、两枚分别有效的正式用户测试令牌、至少一个手帐模板。使用隔离开发环境，不增加公开测试登录接口。也可将 B1 的短信发送器切换为测试替身，14.2、14.3 仍按真实请求验证流水和协议。
2. A 调 4.1 创建 2 人旅行，保存 tripId；15.2 切换，6.2 验证 planVersion=0。16.1 仅传 text 和必要 ID，保存 message.recordId，再到 16.4 获取记录 version。
3. 19.4 补记 3800 分，19.1 应为 3800 和 1900；19.5 改成 4200 分，刷新后为 4200 和 2100。12.1 读取模板，用两个文字块调用 12.2，修改后通过 12.3、12.5 验证重开恢复。
4. 后端预置一个排队任务、一条已完成的整理批次、两条轨迹样本、一个公开手帐快照以及同旅行的素材元信息。可分别验证 7、17、21、22、9 章的本地读写。B 账号访问 A 的私有数据应失败。

### B 组配置及联调边界

| 依赖 | 服务端准备 | 前端与测试如何验证 |
| --- | --- | --- |
| 短信与身份 | 开发环境只允许测试号码接入模拟通道。验证码通过隔离测试收件箱获取，禁止将固定码作为生产验证方式。 | 申请与校验为两个调用；真实环境还要验证送达、过期、频控、重复消费。 |
| 高德与定位 | 配置地点、周边、路线及导航服务，区分业务服务密钥和移动 SDK 配置。 | 无定位授权时可手选起点预览，禁止自动采集。无实时路况显示暂无数据。 |
| 对象存储 | 配置私有空间、签名地址、分片上传和清理。头像用途 tripId=null，其他上传必须绑定旅行。 | 按 parts 的 offset 和 size 发送二进制，不转发应用令牌。完整保留 ETag。 |
| AI 助手与生成 | 配置文本模型、语音识别、多模态解析和生图适配器。供应商密钥只由服务端保管。 | 检查输入留存、状态更新和错误恢复。明确指令与普通记录分开，生成图片必须由用户确认插入。 |
| 渲染和档案 | 配置中文字体、图片渲染、PDF 生成、原件打包和私有存储。可使用自建组件。 | 校验中文无缺字、透明底、首帧、音频标题、原件 ZIP 与链接刷新。 |
| 发布审核 | 设置独立审核身份，提供脱敏预览与审核队列。审核故障时保持 reviewing。 | 用户端看 22.2。未通过审核的作品不得出现在公开列表。 |

### 本稿对 V2.0 字段的细化

以下规则供双方评审，现有实现若未返回新增字段，联调时应明确记录差异。

| 接口 | 细化规则 |
| --- | --- |
| 4.2、6.2 | Trip.status、materialCount、journalCount 固定返回。无素材与手帐填 0。没有计划时省略 plan。 |
| 7.1 | organize 类型固定返回 processed、total、etaSec，剩余时间未知为 null。失败和取消时 result=null，进度达到 100 只代表成功终态。 |
| 8.2、9.1～9.3、16.4 | attachment 完成登记后仅在原始记录和聊天中预览，由 16.4 的 pending 读取，未经整理不进入正式景点分组。library 素材可主动打标签。素材箱可独立展示待整理记录入口，不把记录条数当作文件数。 |
| 9.1、9.2 | 正式素材组固定返回 pendingCount、usedCount、generatedCount。usedInJournal 表示当前被手帐引用，新增 usedInGeneration 表示参与过成功 AI 手帐生成。按素材去重，统计项可重叠。 |
| 16.1、17.1 | 客户端用 inputMessageId 作为 commandMessageId。若助手回执已含 task，直接查任务。若入口需要手动指定范围，提交同一指令号幂等创建。 |
| 7.3、18.1 | 重新进入生成页，先查本旅行 taskType=organize 且 status=succeeded 的任务，再通过 7.1 取 organizeResult.batchId。用 17.4 重读最新批次版本；无批次先引导整理。 |
| 12.3、18.2 | 使用最终 journalResult.content 与 draftId；覆盖原作额外传当前 version 和 confirmOverwrite=true。用户拒绝覆盖时可另存新手帐。 |

### 16.1 的两阶段交付

A 组先以固定回执完成文本记录的保存与重放。若未启用模型，界面须明确仅支持记录，不显示自动整理成功。B 组接入服务后继续使用同一路径，按下表处理；两组不重复统计。

| intent | 服务端行为 | 前端分支 |
| --- | --- | --- |
| save | 写入原文、附件引用和 pending 状态，禁止后台自动分类。 | 显示回执，按 recordId 绑定原始记录。 |
| style | 识别对话中的暖心陪伴、理性节约、简洁客观指令，更新回复偏好。 | 根据 replyStyle 显示确认，不增加单独的切换按钮。 |
| organize / generate | 校验明确指令和当前旅行。生成前必须有有效整理批次。 | 存在 task 就轮询，未整理时引导整理。不得二次创建任务。 |
| expense | 明确要求入账且金额、时间、币种、分摊明确后才写账。 | 有 pending 时调用 16.3；入账后刷新 19.1 与 19.3。 |
| replan / navigate | 改动预订前必须确认。导航要求授权，计划变更需校验版本。 | 依据 target、targetId 跳转，变更完成后重新读取 6.2。 |
| create_trip / recommend | 无当前旅行时可接收创建需求或推荐请求。 | 读取 targetId 或 recommendations，用户选择后再规划。 |
| query / clarify | 读取授权数据或发起澄清。不得臆造金额或地点。 | 使用 replyTo 补充原消息。若有 commandId 则走 16.3。 |

### 异步任务结果

| taskType | 成功时 data.result 中的唯一字段 | 后续动作 |
| --- | --- | --- |
| plan / replan | planResult | 刷新行程与版本 |
| image | imageResult | 预览后按 materialId 插入 |
| organize | organizeResult | 读取批次、分类和部分失败项 |
| journal | journalResult | 用户确认后写入作品 |
| track | trackResult | 进入轨迹回顾 |
| package | packageResult | 按文件顺序下载 |
| account_export | account_exportResult | 私有个人数据导出，tripId 可为空 |

接收任务编号后前 3 次每 2 秒轮询，后续每 5 秒。queued、running 可取消；succeeded、failed、timeout、cancelled 停止轮询。网络超时先查原任务，不能据此重复发起付费生成。按 retryAfterSec 或响应头 Retry-After 退避。任务失败与查询失败使用不同界面提示。

<a id="base"></a>
## A 组 · 可直接开发的基础接口
A1～A6 是首批 35 个操作。A7～A9 另有 17 个可在数据库预置数据后验收的操作。联调正式账号可先用开发环境身份，生产短信登录独立见 B1。

<a id="a1"></a>
### A1　账号、协议与个人资料（7）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [14.1](#op-policies) | `GET /policies` | 获取最新协议 | 切换协议版本后，携旧版登录返回 40002。 |
| [14.4](#op-guest) | `POST /auth/guests` | 进入游客模式 | 以游客请求 4.2 返回 40005，不能读取私人旅行。 |
| [14.5](#op-refresh) | `POST /auth/refresh` | 刷新登录状态 | 旧凭证换新键再用返回 40003；清理会话并回到登录。 |
| [14.6](#op-logout) | `DELETE /auth/sessions/current` | 退出当前会话 | 旧访问令牌读取个人资料返回 10401。 |
| [14.7](#op-acceptpolicy) | `POST /me/consents` | 更新协议同意记录 | 过期版本返回 40002，拒绝同意时不写新记录。 |
| [14.8](#op-me) | `GET /me` | 读取当前账号 | 新账号 currentTripId 可为 null，游客受限。 |
| [14.9](#op-updateme) | `PUT /me` | 更新资料和授权 | 版本不符返回 40006；关闭定位后拒收自动采样。 |

<a id="op-policies"></a>
#### 14.1　获取最新协议

`GET /policies`　·　免登录　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 启动时读取两份协议的版本及地址，用户同意后才提交版本号。 |
| 后端 | 返回当前已发布协议，更新只覆盖生效指针，保留历史同意记录。 |
| 成功 data | [Policies](#m-policies)　生效协议 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 切换协议版本后，携旧版登录返回 40002。 |

无请求体。只携带公共请求头。

**请求示例**

```http
GET /policies
```

**成功响应中的 data**

```json
{
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "termsUrl": "https://media.example.invalid/terms",
  "privacyUrl": "https://media.example.invalid/privacy"
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-guest"></a>
#### 14.4　进入游客模式

`POST /auth/guests`　·　免登录　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 勾选后提交协议版本；游客资料与正式用户按身份分区。 |
| 后端 | 只颁发游客访问令牌，refreshToken 为空。只允许浏览协议、公开社区和退出。 |
| 成功 data | [Session](#m-session)　会话 |
| 异常处理 | `40002` 协议版本已更新。另见[通用错误与恢复](#errors) |
| 验收 | 以游客请求 4.2 返回 40005，不能读取私人旅行。 |

**请求体**　[Accept](#m-accept)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `termsVersion` | string | 是 | 否 | 用户协议版本 |
| `privacyVersion` | string | 是 | 否 | 隐私政策版本 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /auth/guests

{
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "accountId": "guest_01",
  "role": "guest",
  "accessToken": "demo_guest",
  "expireAt": 1797812100,
  "refreshToken": null,
  "isNew": true,
  "refreshExpireAt": null
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-refresh"></a>
#### 14.5　刷新登录状态

`POST /auth/refresh`　·　免登录　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 同一设备并发过期只发一次刷新，请求成功后原子替换凭证对。 |
| 后端 | 按会话校验并轮换刷新令牌，旧令牌失效；网络重放复用原幂等结果。 |
| 成功 data | [Session](#m-session)　会话 |
| 异常处理 | `40003` 刷新凭证失效。另见[通用错误与恢复](#errors) |
| 验收 | 旧凭证换新键再用返回 40003；清理会话并回到登录。 |

**请求体**　[Refresh](#m-refresh)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `refreshToken` | string | 是 | 否 | 当前刷新令牌 |

**请求示例**

```http
POST /auth/refresh

{
  "refreshToken": "demo_refresh"
}
```

**成功响应中的 data**

```json
{
  "accountId": "a_01",
  "role": "user",
  "accessToken": "demo_access_new",
  "expireAt": 1797812100,
  "refreshToken": "demo_refresh_new",
  "isNew": false,
  "refreshExpireAt": 1800403200
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-logout"></a>
#### 14.6　退出当前会话

`DELETE /auth/sessions/current`　·　用户或游客令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 退出前停止轮询，清理当前身份缓存，已输入内容只留在原账号分区。 |
| 后端 | 撤销当前会话的访问和刷新凭证，不注销其他设备。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 旧访问令牌读取个人资料返回 10401。 |

无请求体。只携带公共请求头。

**请求示例**

```http
DELETE /auth/sessions/current
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-acceptpolicy"></a>
#### 14.7　更新协议同意记录

`POST /me/consents`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 收到协议变更提示时重读 14.1，重新确认后提交。 |
| 后端 | 保存账号、两份协议版本和服务端同意时间，不接受客户端伪造时间。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `40002` 协议版本已更新。另见[通用错误与恢复](#errors) |
| 验收 | 过期版本返回 40002，拒绝同意时不写新记录。 |

**请求体**　[Accept](#m-accept)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `termsVersion` | string | 是 | 否 | 用户协议版本 |
| `privacyVersion` | string | 是 | 否 | 隐私政策版本 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/consents

{
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-me"></a>
#### 14.8　读取当前账号

`GET /me`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 恢复昵称、头像引用、当前旅行和授权偏好。无当前旅行显示创建入口。 |
| 后端 | 从登录态取账号；只返回本人资料，风格字段只读。 |
| 成功 data | [Profile](#m-profile)　个人中心 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 新账号 currentTripId 可为 null，游客受限。 |

无请求体。只携带公共请求头。

**请求示例**

```http
GET /me
```

**成功响应中的 data**

```json
{
  "accountId": "a_01",
  "profile": {
    "nickname": "小旅人",
    "avatarMaterialId": null,
    "cloudSync": false,
    "trackConsent": false
  },
  "replyStyle": "warm",
  "currentTripId": null,
  "acceptedAt": 1797811140,
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "version": 1
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="op-updateme"></a>
#### 14.9　更新资料和授权

`PUT /me`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 提交整份 profile 和原 version。权限仍由手机系统授予。 |
| 后端 | 只更新本人资料；avatarMaterialId 未接存储时传 null。cloudSync 仅保存偏好。 |
| 成功 data | [Profile](#m-profile)　个人中心 |
| 异常处理 | `53007` 素材不存在 / `40006` 资料版本已变更。另见[通用错误与恢复](#errors) |
| 验收 | 版本不符返回 40006；关闭定位后拒收自动采样。 |

资料更新只保存授权偏好，系统授权仍以设备为准。关闭定位后停止自动采集；头像文件上传依赖 B3。

**请求体**　[PrefsWrite](#m-prefswrite)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `profile` | [Prefs](#m-prefs) | 是 | 否 | 整份资料，无需提交系统权限状态 |

**请求示例**

```http
PUT /me

{
  "version": 1,
  "profile": {
    "nickname": "阿澄",
    "avatarMaterialId": null,
    "cloudSync": false,
    "trackConsent": false
  }
}
```

**成功响应中的 data**

```json
{
  "accountId": "a_01",
  "profile": {
    "nickname": "阿澄",
    "avatarMaterialId": null,
    "cloudSync": false,
    "trackConsent": false
  },
  "replyStyle": "warm",
  "currentTripId": null,
  "acceptedAt": 1797811140,
  "termsVersion": "terms-v1",
  "privacyVersion": "privacy-v1",
  "version": 2
}
```

返回 [A1 模块索引](#a1)　·　[P0 联调路径](#journeys)

<a id="a2"></a>
### A2　旅行与工作台（8）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [4.1](#op-createtrip) | `POST /trips` | 创建旅行 | 连续重复提交同一键只创建一趟旅行。 |
| [4.2](#op-listtrips) | `GET /trips` | 查询我的旅行 | 空库返回空页，不返回其他用户的数据。 |
| [4.3](#op-edittrip) | `PUT /trips/{tripId}` | 修改未规划的旅行 | 已规划走 6.3；版本冲突 52002，任务占用 52003。 |
| [6.2](#op-gettrip) | `GET /trips/{tripId}` | 读取旅行和完整行程 | 读取刚创建的旅行，planVersion=0 且无 plan。 |
| [15.1](#op-dashboard) | `GET /home` | 加载首页 | 当前卡片与 19.1 金额一致，同一资源计数不重复。 |
| [15.2](#op-choosetrip) | `PUT /me/current-trip` | 切换当前旅行 | 另一用户的 tripId 返回 52001，原选择保持不变。 |
| [15.3](#op-changetripstate) | `PATCH /trips/{tripId}/status` | 开始、结束或归档旅行 | 非法迁移返回 52006，状态更新不能改变 planVersion。 |
| [15.4](#op-erasetrip) | `DELETE /trips/{tripId}` | 删除旅行数据 | 删除成功后详情不可见，其他旅行仍可读取。 |

<a id="op-createtrip"></a>
#### 4.1　创建旅行

`POST /trips`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 提交目的地、天数及可选日期、人数、偏好，记下 tripId，再调用 15.2。 |
| 后端 | 事务创建草稿和初始空预算。version=1、planVersion=0，结束日为出发日期加天数减一。 |
| 成功 data | [Trip](#m-trip)　旅行档案 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 连续重复提交同一键只创建一趟旅行。 |

**请求体**　[TripInput](#m-tripinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `destination` | string | 是 | 否 | 目的地城市或地区。1～80 字符 |
| `startDate` | 日期 | 否 | 是 | 当地出发日期，未定可省略或传 null |
| `days` | integer | 是 | 否 | 行程天数。1～30 |
| `preferences` | 数组&lt;string&gt; | 否 | 否 | 偏好标签，默认空数组。0～10 项，每项 1～30 字符 |
| `travelers` | integer | 否 | 否 | 含本人。已有流水时不得缩减至小于有效流水的最大分摊人数。默认 `1`，1～99 |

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

**成功响应中的 data**

```json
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
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-listtrips"></a>
#### 4.2　查询我的旅行

`GET /trips`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 按页读取旅行卡片，切换排序清空旧页。 |
| 后端 | 按账号过滤；返回状态、素材和手帐计数，排除已删除旅行。 |
| 成功 data | [TripPage](#m-trippage)　旅行分页 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 空库返回空页，不返回其他用户的数据。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | string | 否 | 按更新时间排序。`update_desc` / `update_asc`，默认 `update_desc` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips?pageNum=1&pageSize=10&sort=update_desc
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-edittrip"></a>
#### 4.3　修改未规划的旅行

`PUT /trips/{tripId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 编辑表单使用详情中的 version，提交完整 requirements。 |
| 后端 | 只允许未生成方案且无运行中规划任务的旅行；更新日期及人数后重算摘要。 |
| 成功 data | [Trip](#m-trip)　旅行档案 |
| 异常处理 | `52001` 旅行不存在 / `52002` 旅行或行程版本过期 / `52003` 该旅行已有规划任务运行。另见[通用错误与恢复](#errors) |
| 验收 | 已规划走 6.3；版本冲突 52002，任务占用 52003。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[EditTrip](#m-edittrip)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前旅行版本。≥ 1 |
| `requirements` | [TripInput](#m-tripinput) | 是 | 否 | 完整需求 |

**请求示例**

```http
PUT /trips/tr_01

{
  "version": 1,
  "requirements": {
    "destination": "大理",
    "startDate": "2026-12-25",
    "days": 2,
    "preferences": [
      "人文",
      "慢游"
    ],
    "travelers": 2
  }
}
```

**成功响应中的 data**

```json
{
  "tripId": "tr_01",
  "destination": "大理",
  "startDate": "2026-12-25",
  "days": 2,
  "preferences": [
    "人文",
    "慢游"
  ],
  "travelers": 2,
  "endDate": "2026-12-26",
  "version": 2,
  "planVersion": 0,
  "createdAt": 1797811140,
  "updatedAt": 1797811200,
  "status": "draft",
  "activeTaskId": null,
  "materialCount": 0,
  "journalCount": 0
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-gettrip"></a>
#### 6.2　读取旅行和完整行程

`GET /trips/{tripId}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 打开详情时读取 trip。plan 缺省时展示尚未规划，不能按空方案崩溃。 |
| 后端 | 无计划也应返回旅行详情。已有计划按同版本返回每日节点和折线；此接口不触发地图调用。 |
| 成功 data | [TripDetail](#m-tripdetail)　旅行和当前方案 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 读取刚创建的旅行，planVersion=0 且无 plan。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01
```

**成功响应中的 data**

```json
{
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
}
```

**其他情况**　首次创建，未规划

```json
{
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
  }
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-dashboard"></a>
#### 15.1　加载首页

`GET /home`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 显示当前卡片和最近旅行，空态可直接跳转 4.1。 |
| 后端 | 按当前用户聚合旅行状态、有效流水金额及真实素材和手帐数量。 |
| 成功 data | [Home](#m-home)　工作台 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 当前卡片与 19.1 金额一致，同一资源计数不重复。 |

无请求体。只携带公共请求头。

**请求示例**

```http
GET /home
```

**成功响应中的 data**

```json
{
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
    "materialCount": 0,
    "journalCount": 0,
    "spentMinor": 0,
    "currency": "CNY"
  },
  "recent": []
}
```

**其他情况**　空工作台

```json
{
  "currentTripId": null,
  "recent": []
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-choosetrip"></a>
#### 15.2　切换当前旅行

`PUT /me/current-trip`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 切换后取消旧页面请求，按新 tripId 重载会话、素材和账本。 |
| 后端 | 验证归属再更新当前旅行指针，不复制旧数据。 |
| 成功 data | [Home](#m-home)　工作台 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 另一用户的 tripId 返回 52001，原选择保持不变。 |

**请求体**　[ChooseTrip](#m-choosetrip)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |

**请求示例**

```http
PUT /me/current-trip

{
  "tripId": "tr_01"
}
```

**成功响应中的 data**

```json
{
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
    "materialCount": 0,
    "journalCount": 0,
    "spentMinor": 0,
    "currency": "CNY"
  },
  "recent": []
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-changetripstate"></a>
#### 15.3　开始、结束或归档旅行

`PATCH /trips/{tripId}/status`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 发送目标状态和当前旅行版本，成功后替换本地版本。 |
| 后端 | 允许 draft 到 active、active 到 ended、ended 到 journaled，ended 或 journaled 可归档。成册需已保存作品。 |
| 成功 data | [Trip](#m-trip)　旅行档案 |
| 异常处理 | `52001` 旅行不存在 / `52002` 旅行或行程版本过期 / `52006` 旅行状态不允许此操作。另见[通用错误与恢复](#errors) |
| 验收 | 非法迁移返回 52006，状态更新不能改变 planVersion。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[TripStatus](#m-tripstatus)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `status` | string | 是 | 否 | 目标状态。draft 仅在创建时赋值。`active` / `ended` / `journaled` / `archived` |

**请求示例**

```http
PATCH /trips/tr_01/status

{
  "version": 1,
  "status": "active"
}
```

**成功响应中的 data**

```json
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
  "version": 2,
  "planVersion": 0,
  "createdAt": 1797811140,
  "updatedAt": 1797811200,
  "status": "active",
  "activeTaskId": null,
  "materialCount": 0,
  "journalCount": 0
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="op-erasetrip"></a>
#### 15.4　删除旅行数据

`DELETE /trips/{tripId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 展示影响范围并二次确认，版本和 decision 放 Query。 |
| 后端 | 事务内标记删除、清空当前指针、撤回公开引用、阻止任务回写；清理文件可异步执行。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `52001` 旅行不存在 / `52002` 旅行或行程版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 删除成功后详情不可见，其他旅行仍可读取。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `version` | query | integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | string | 是 | 用户已明确确认。`confirmed` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
DELETE /trips/tr_01?version=1&decision=confirmed
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A2 模块索引](#a2)　·　[P0 联调路径](#journeys)

<a id="a3"></a>
### A3　消息保存与原始记录（5）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [16.1](#op-sendmessage) | `POST /assistant/messages` | 发送图文、语音、视频或指令 | 输入“打车38元”只新增一条待整理记录，不能自动记账。重复提交不新增。 |
| [16.2](#op-history) | `GET /trips/{tripId}/messages` | 分页读取聊天历史 | 首屏能看到原文和回执，翻页无跨旅行消息。 |
| [16.4](#op-records) | `GET /trips/{tripId}/records` | 查看待整理和已整理记录 | 筛选 pending 可定位 16.1 返回的 recordId。 |
| [16.5](#op-appendnote) | `POST /records/{recordId}/notes` | 补充原始记录 | 旧版本返回 61003，刷新后仍可见原文及已有备注。 |
| [16.6](#op-removerecord) | `DELETE /records/{recordId}` | 删除原始记录 | 删除后记录列表不再返回该项，原账目金额不变。 |

<a id="op-sendmessage"></a>
#### 16.1　发送图文、语音、视频或指令

`POST /assistant/messages`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 文字先保存，显示“已保存待整理”。超时保留 clientMessageId 和操作键。媒体先走 8.1、8.2。 |
| 后端 | 同一事务写入用户消息、原始记录及回执。基础模式只验收 save；意图解析和音视频理解在 B 组联调。 |
| 成功 data | [Reply](#m-reply)　助手处理结果 |
| 异常处理 | `52001` 旅行不存在 / `53007` 素材不存在 / `61001` 缺少明确操作指令。另见[通用错误与恢复](#errors) |
| 验收 | 输入“打车38元”只新增一条待整理记录，不能自动记账。重复提交不新增。 |

text 与非空 mediaIds 至少提供一项。无旅行时 tripId=null 仅用于创建旅行或目的地推荐。基础保存必须有 tripId。启用 AI 后识别 save、style、expense、organize 等意图；信息不全回 pending，尚未执行副作用。

**请求体**　[MessageInput](#m-messageinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 开启旅行前传 null，仅限创建或推荐 |
| `clientMessageId` | string | 是 | 否 | 客户端稳定消息 ID |
| `text` | string | 条件 | 否 | 原始文字或指令。纯文本模式须去除首尾空格后非空。1～4000 字符 |
| `mediaIds` | 数组&lt;string&gt; | 条件 | 否 | 同旅行的媒体 ID 数组。0～20 项 |
| `recordedAt` | Long | 否 | 否 | 事件发生时间，Unix 秒 |
| `location` | [Point](#m-point) | 否 | 否 | 仅限已授权坐标 |
| `replyTo` | string | 否 | 否 | 补充信息时指向被追问的消息 |

**请求示例**

```http
POST /assistant/messages

{
  "tripId": "tr_01",
  "clientMessageId": "client_01",
  "text": "傍晚在古城门前听到一首歌。",
  "recordedAt": 1797811140
}
```

**成功响应中的 data**

```json
{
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
}
```

**其他情况**　分摊待确认

```json
{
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
}
```

**其他情况**　已开始整理

```json
{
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
}
```

返回 [A3 模块索引](#a3)　·　[P0 联调路径](#journeys)

<a id="op-history"></a>
#### 16.2　分页读取聊天历史

`GET /trips/{tripId}/messages`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 向上翻页并按 messageId 去重；切换旅行后丢弃迟到响应。 |
| 后端 | 先按最新消息分组取页，单页内正序显示，保留用户与助手的关联。 |
| 成功 data | [MessagePage](#m-messagepage)　会话消息分页 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 首屏能看到原文和回执，翻页无跨旅行消息。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/messages?pageNum=1&pageSize=10
```

**成功响应中的 data**

```json
{
  "list": [
    {
      "messageId": "msg_01",
      "role": "user",
      "text": "傍晚在古城门前听到一首歌。",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    },
    {
      "messageId": "msg_02",
      "role": "assistant",
      "text": "已保存到本次旅行，尚未整理。",
      "mediaIds": [],
      "recordId": "rec_01",
      "createdAt": 1797811140
    }
  ],
  "total": 2,
  "pageNum": 1,
  "pageSize": 10,
  "pages": 1
}
```

返回 [A3 模块索引](#a3)　·　[P0 联调路径](#journeys)

<a id="op-records"></a>
#### 16.4　查看待整理和已整理记录

`GET /trips/{tripId}/records`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 按状态筛选记录，展示原文、备注和引用，不用消息 ID 代替记录 ID。 |
| 后端 | 按记录时间倒序列出当前旅行数据，保持原始内容不变。 |
| 成功 data | [RecordPage](#m-recordpage)　记录分页 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 筛选 pending 可定位 16.1 返回的 recordId。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `status` | query | string | 否 | 按整理状态筛选。`pending` / `processing` / `organized` / `partial` / `booked` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/records?pageNum=1&pageSize=10&status=pending
```

**成功响应中的 data**

```json
{
  "list": [
    {
      "recordId": "rec_01",
      "tripId": "tr_01",
      "text": "傍晚在古城门前听到一首歌。",
      "mediaIds": [],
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
}
```

返回 [A3 模块索引](#a3)　·　[P0 联调路径](#journeys)

<a id="op-appendnote"></a>
#### 16.5　补充原始记录

`POST /records/{recordId}/notes`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 追加说明时保留用户原文，使用记录 version。 |
| 后端 | 追加备注并递增记录版本。运行中的整理任务仍使用提交时快照。 |
| 成功 data | [Record](#m-record)　原始记录 |
| 异常处理 | `61003` 记录尚未整理或源版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 旧版本返回 61003，刷新后仍可见原文及已有备注。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `recordId` | path | string | 是 | recordId 路径标识 |

**请求体**　[Note](#m-note)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `note` | string | 是 | 否 | 补充原始信息。1～500 字符 |

**请求示例**

```http
POST /records/rec_01/notes

{
  "version": 1,
  "note": "拍摄于古城南门"
}
```

**成功响应中的 data**

```json
{
  "recordId": "rec_01",
  "tripId": "tr_01",
  "text": "傍晚在古城门前听到一首歌。",
  "mediaIds": [],
  "recordedAt": 1797811140,
  "status": "pending",
  "notes": [
    "拍摄于古城南门"
  ],
  "version": 2
}
```

返回 [A3 模块索引](#a3)　·　[P0 联调路径](#journeys)

<a id="op-removerecord"></a>
#### 16.6　删除原始记录

`DELETE /records/{recordId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 删除前提示影响，提交 version 和 confirmed。 |
| 后端 | 移除原始内容，聊天保留删除占位；已确认账目和已保存手帐独立保留。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `61003` 记录尚未整理或源版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 删除后记录列表不再返回该项，原账目金额不变。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `recordId` | path | string | 是 | recordId 路径标识 |
| `version` | query | integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | string | 是 | 用户已明确确认。`confirmed` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
DELETE /records/rec_01?version=1&decision=confirmed
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A3 模块索引](#a3)　·　[P0 联调路径](#journeys)

<a id="a4"></a>
### A4　预算、统计与手动流水（6）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [19.1](#op-ledger) | `GET /trips/{tripId}/ledger` | 查询旅行统计与分类金额 | 两人旅行记 3800 分，总额 3800、人均 1900；零支出不除零。 |
| [19.2](#op-budget) | `PUT /trips/{tripId}/budget` | 修改旅行预算 | 旧预算版本 62002，币种不一致 62003。 |
| [19.3](#op-expenses) | `GET /trips/{tripId}/expenses` | 按类别查询流水 | 交通筛选不出现餐饮记录，汇总仍包含全部类别。 |
| [19.4](#op-createexpense) | `POST /trips/{tripId}/expenses` | 手动补记 | 金额或分摊条件不合法拒绝入账；重复同键不重复扣算。 |
| [19.5](#op-editexpense) | `PUT /expenses/{expenseId}` | 修改已确认流水 | 将 3800 分改为 4200 分，两人均值变为 2100 分。 |
| [19.6](#op-deleteexpense) | `DELETE /expenses/{expenseId}` | 删除流水 | 删除最后一笔后总额为 0，分类金额也为 0。 |

<a id="op-ledger"></a>
#### 19.1　查询旅行统计与分类金额

`GET /trips/{tripId}/ledger`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 展示总额、人均、预算状态和五类金额，用分类金额绘制环形图。 |
| 后端 | 汇总未删除的有效流水；按旅行总人数求人均。预算未设置返回 unset。 |
| 成功 data | [Ledger](#m-ledger)　实时统计 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 两人旅行记 3800 分，总额 3800、人均 1900；零支出不除零。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/ledger
```

**成功响应中的 data**

```json
{
  "tripId": "tr_01",
  "totalMinor": 3800,
  "perPersonMinor": 1900,
  "travelers": 2,
  "budget": {
    "currency": "CNY",
    "budgetMinor": 300000,
    "version": 2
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
}
```

**其他情况**　新旅行的初始账本

```json
{
  "tripId": "tr_01",
  "totalMinor": 0,
  "perPersonMinor": 0,
  "travelers": 2,
  "budget": {
    "currency": "CNY",
    "budgetMinor": null,
    "version": 1
  },
  "budgetStatus": "unset",
  "categories": [
    {
      "category": "transport",
      "amountMinor": 0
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
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="op-budget"></a>
#### 19.2　修改旅行预算

`PUT /trips/{tripId}/budget`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 从 19.1 读取 budget.version。清除预算传 budgetMinor=null。 |
| 后端 | 维护单旅行单币种预算，已存在有效流水时禁止换币种。 |
| 成功 data | [Budget](#m-budget)　旅行预算 |
| 异常处理 | `52001` 旅行不存在 / `62002` 账本版本过期 / `62003` 币种不一致。另见[通用错误与恢复](#errors) |
| 验收 | 旧预算版本 62002，币种不一致 62003。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[Budget](#m-budget)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `budgetMinor` | integer | 是 | 是 | null 表示未设置预算。≥ 0 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
PUT /trips/tr_01/budget

{
  "currency": "CNY",
  "budgetMinor": 300000,
  "version": 1
}
```

**成功响应中的 data**

```json
{
  "currency": "CNY",
  "budgetMinor": 300000,
  "version": 2
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="op-expenses"></a>
#### 19.3　按类别查询流水

`GET /trips/{tripId}/expenses`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 切换分类时重置分页，筛选不改变总览口径。 |
| 后端 | 只列有效流水，按发生时间倒序，时间相同用流水 ID 排序。 |
| 成功 data | [ExpensePage](#m-expensepage)　消费流水分页 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 交通筛选不出现餐饮记录，汇总仍包含全部类别。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `category` | query | string | 否 | 类别。`transport` / `lodging` / `food` / `ticket` / `other` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/expenses?pageNum=1&pageSize=10&category=transport
```

**成功响应中的 data**

```json
{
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
      "updatedAt": 1797811200,
      "version": 1
    }
  ],
  "total": 1,
  "pageNum": 1,
  "pageSize": 10,
  "pages": 1
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="op-createexpense"></a>
#### 19.4　手动补记

`POST /trips/{tripId}/expenses`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 手动补记仅调用一次，成功后重读 19.1 和 19.3。 |
| 后端 | 金额为正整数；personal 仅 1 人，equal 不超过同行人数；来源固定 manual。 |
| 成功 data | [Expense](#m-expense)　已确认流水 |
| 异常处理 | `52001` 旅行不存在 / `62001` 金额、币种或分摊不明确 / `62003` 币种不一致。另见[通用错误与恢复](#errors) |
| 验收 | 金额或分摊条件不合法拒绝入账；重复同键不重复扣算。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[ExpenseInput](#m-expenseinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `amountMinor` | integer | 是 | 否 | 消费金额，必须大于零。≥ 1 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `category` | string | 是 | 否 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `note` | string | 是 | 否 | 备注，可空字符串。0～300 字符 |
| `splitMode` | string | 是 | 否 | 个人或均摊。`personal` / `equal` |
| `splitCount` | integer | 是 | 否 | 个人填 1，均摊不超过同行人数。≥ 1 |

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

**成功响应中的 data**

```json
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
  "updatedAt": 1797811200,
  "version": 1
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="op-editexpense"></a>
#### 19.5　修改已确认流水

`PUT /expenses/{expenseId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 传整份流水和该流水的 version，冲突后保留输入。 |
| 后端 | 按版本更新，保持来源和原始记录关联，变更后重算统计。 |
| 成功 data | [Expense](#m-expense)　已确认流水 |
| 异常处理 | `62002` 账本版本过期 / `62001` 金额、币种或分摊不明确 / `62003` 币种不一致。另见[通用错误与恢复](#errors) |
| 验收 | 将 3800 分改为 4200 分，两人均值变为 2100 分。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `expenseId` | path | string | 是 | expenseId 路径标识 |

**请求体**　[ExpenseEdit](#m-expenseedit)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `amountMinor` | integer | 是 | 否 | 消费金额，必须大于零。≥ 1 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `category` | string | 是 | 否 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `note` | string | 是 | 否 | 备注，可空字符串。0～300 字符 |
| `splitMode` | string | 是 | 否 | 个人或均摊。`personal` / `equal` |
| `splitCount` | integer | 是 | 否 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
PUT /expenses/expense_01

{
  "amountMinor": 4200,
  "currency": "CNY",
  "category": "transport",
  "occurredAt": 1797811140,
  "note": "打车",
  "splitMode": "equal",
  "splitCount": 2,
  "version": 1
}
```

**成功响应中的 data**

```json
{
  "expenseId": "expense_01",
  "tripId": "tr_01",
  "amountMinor": 4200,
  "currency": "CNY",
  "category": "transport",
  "occurredAt": 1797811140,
  "note": "打车",
  "splitMode": "equal",
  "splitCount": 2,
  "source": "manual",
  "updatedAt": 1797811200,
  "version": 2
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="op-deleteexpense"></a>
#### 19.6　删除流水

`DELETE /expenses/{expenseId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 二次确认后删除，刷新总览和列表。 |
| 后端 | 软删除并使旧预览失效，后续生成手帐不得引用已删账目。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `62002` 账本版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 删除最后一笔后总额为 0，分类金额也为 0。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `expenseId` | path | string | 是 | expenseId 路径标识 |
| `version` | query | integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | string | 是 | 用户已明确确认。`confirmed` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
DELETE /expenses/expense_01?version=1&decision=confirmed
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A4 模块索引](#a4)　·　[P0 联调路径](#journeys)

<a id="a5"></a>
### A5　模板与手帐编辑（6）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [12.1](#op-listtemplates) | `GET /journal-templates` | 加载手帐模板 | 切换模板不改变内容块顺序及素材引用。 |
| [12.2](#op-createjournal) | `POST /journals` | 新建混排手帐 | 纯文本可单独验收，跨旅行媒体返回 70006。 |
| [12.3](#op-savejournal) | `PUT /journals/{id}` | 保存整本手帐 | 两个不同操作键提交相同版本仅一个成功，另一个返回 70002。 |
| [12.4](#op-listjournals) | `GET /trips/{tripId}/journals` | 查看旅行下的手帐 | 列表的 blockCount 等于详情块数。 |
| [12.5](#op-getjournal) | `GET /journals/{id}` | 恢复手帐编辑内容 | 保存后重启，行内样式、顺序和录音引用不丢失。 |
| [12.6](#op-removejournal) | `DELETE /journals/{id}` | 删除手帐 | 仍公开返回 71001，成功后列表不可见。 |

<a id="op-listtemplates"></a>
#### 12.1　加载手帐模板

`GET /journal-templates`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 载入模板，先在本地预览再确认保存。 |
| 后端 | 提供带版本的可用模板，保留历史快照用于恢复。 |
| 成功 data | [TemplateList](#m-templatelist)　可用模板 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 切换模板不改变内容块顺序及素材引用。 |

无请求体。只携带公共请求头。

**请求示例**

```http
GET /journal-templates
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="op-createjournal"></a>
#### 12.2　新建混排手帐

`POST /journals`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 可先用 blocks=[] 建空白草稿，保存响应中的 journalId 和 version。 |
| 后端 | 验证模板版本、旅行归属、块 ID 唯一性及引用类型，存模板快照。 |
| 成功 data | [JournalAck](#m-journalack)　手帐保存回执 |
| 异常处理 | `70001` 手帐结构非法 / `52001` 旅行不存在 / `61003` 记录尚未整理或源版本过期 / `70005` 模板版本不可用 / `70006` 素材引用无效或类型不符。另见[通用错误与恢复](#errors) |
| 验收 | 纯文本可单独验收，跨旅行媒体返回 70006。 |

title、text、itinerary、observation、expense 传非空 runs；image、video、audio、live_photo、route 传 materialId。route 另需 routeSource；坐标变换放 transform。数组顺序即显示顺序。

**请求体**　[JournalInput](#m-journalinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | 数组&lt;[Block](#m-block)&gt; | 是 | 否 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `draftId` | string | 否 | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | boolean | 否 | 否 | 以 AI 结果覆盖已有作品时必须为 true |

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
    }
  ]
}
```

**素材接通后的混排请求体**

```json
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

**成功响应中的 data**

```json
{
  "journalId": "j_01",
  "version": 1,
  "blockCount": 2,
  "updatedAt": 1797811200
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="op-savejournal"></a>
#### 12.3　保存整本手帐

`PUT /journals/{id}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 保存时发送全量 blocks，串行写入。用户确认后才允许用 AI 草稿覆盖。 |
| 后端 | 验证手帐版本和不可变 tripId，原子替换内容并维护引用。删除块不删除原媒体。 |
| 成功 data | [JournalAck](#m-journalack)　手帐保存回执 |
| 异常处理 | `70001` 手帐结构非法 / `70007` 手帐不存在 / `61003` 记录尚未整理或源版本过期 / `70002` 手帐版本冲突 / `70005` 模板版本不可用 / `70006` 素材引用无效或类型不符。另见[通用错误与恢复](#errors) |
| 验收 | 两个不同操作键提交相同版本仅一个成功，另一个返回 70002。 |

块约束同 12.2。块内容全量覆盖；漏传旧块表示移除。版本冲突时不可用自动重试覆盖对方的修改。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 手帐 ID |

**请求体**　[JournalSave](#m-journalsave)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | 数组&lt;[Block](#m-block)&gt; | 是 | 否 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `draftId` | string | 否 | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | boolean | 条件 | 否 | 以 AI 结果覆盖已有作品时必须为 true |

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
          "text": "夕阳落在古城门上。",
          "bold": true,
          "color": "#305F63"
        }
      ]
    }
  ],
  "version": 1
}
```

**成功响应中的 data**

```json
{
  "journalId": "j_01",
  "version": 2,
  "blockCount": 2,
  "updatedAt": 1797811200
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="op-listjournals"></a>
#### 12.4　查看旅行下的手帐

`GET /trips/{tripId}/journals`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 列表先加载摘要，点开后再取完整内容。 |
| 后端 | 按旅行归属筛选，按更新时间和 ID 稳定排序。 |
| 成功 data | [JournalSummaryPage](#m-journalsummarypage)　手帐分页 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 列表的 blockCount 等于详情块数。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | string | 否 | 按更新时间排序。`update_desc` / `update_asc`，默认 `update_desc` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/journals?pageNum=1&pageSize=10&sort=update_desc
```

**成功响应中的 data**

```json
{
  "list": [
    {
      "journalId": "j_01",
      "version": 2,
      "blockCount": 2,
      "updatedAt": 1797811200,
      "tripId": "tr_01",
      "title": "大理一日"
    }
  ],
  "total": 1,
  "pageNum": 1,
  "pageSize": 10,
  "pages": 1
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="op-getjournal"></a>
#### 12.5　恢复手帐编辑内容

`GET /journals/{id}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 按模板快照和数组顺序恢复内容，进入可视区才加载媒体。 |
| 后端 | 返回完整块与稳定引用，禁止将临时下载地址当作长期来源。 |
| 成功 data | [Journal](#m-journal)　可恢复的作品 |
| 异常处理 | `70007` 手帐不存在。另见[通用错误与恢复](#errors) |
| 验收 | 保存后重启，行内样式、顺序和录音引用不丢失。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 手帐 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /journals/j_01
```

**成功响应中的 data**

```json
{
  "journalId": "j_01",
  "version": 2,
  "blockCount": 2,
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
          "text": "夕阳落在古城门上。",
          "bold": true,
          "color": "#305F63"
        }
      ]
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
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="op-removejournal"></a>
#### 12.6　删除手帐

`DELETE /journals/{id}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 有公开版本时先调用 22.1 撤回，删除需二次确认。 |
| 后端 | 校验版本，删除作品并解除引用，保留素材库原件。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `70007` 手帐不存在 / `70002` 手帐版本冲突 / `71001` 公开状态或作品快照已变化。另见[通用错误与恢复](#errors) |
| 验收 | 仍公开返回 71001，成功后列表不可见。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 手帐 ID |
| `version` | query | integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | string | 是 | 用户已明确确认。`confirmed` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
DELETE /journals/j_01?version=1&decision=confirmed
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A5 模块索引](#a5)　·　[P0 联调路径](#journeys)

<a id="a6"></a>
### A6　共享任务（3）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [7.1](#op-gettask) | `GET /tasks/{id}` | 查询任务状态与结果 | 查询 HTTP 200 时也可能 status=failed，前端应展示重试入口。 |
| [7.2](#op-canceltask) | `POST /tasks/{id}/cancel` | 取消未完成任务 | 重复取消返回 cancelled，已成功任务返回 60004。 |
| [7.3](#op-recenttasks) | `GET /trips/{tripId}/tasks` | 找回进行中或历史任务 | 预置多用户任务，列表只显示本人且分页正确。 |

<a id="op-gettask"></a>
#### 7.1　查询任务状态与结果

`GET /tasks/{id}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 接收 taskId 后轮询，判断 data.status，终态停止。 |
| 后端 | 按账号读任务快照。成功时 result 仅有一个分支，失败返回原因。 |
| 成功 data | [Task](#m-task)　异步任务详情 |
| 异常处理 | `60007` 任务不存在或不可访问 / `71004` 预览或导出资源已过期。另见[通用错误与恢复](#errors) |
| 验收 | 查询 HTTP 200 时也可能 status=failed，前端应展示重试入口。 |

成功示例默认展示生图，以下另列运行中和任务失败情况。所有任务分支详见对象字典及 A 组 OpenAPI。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 任务 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /tasks/task_img_01
```

**成功响应中的 data**

```json
{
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
}
```

**其他情况**　整理运行中

```json
{
  "taskId": "task_organize_01",
  "tripId": "tr_01",
  "taskType": "organize",
  "status": "running",
  "progress": 50,
  "errorCode": null,
  "errorMessage": null,
  "retryAfterSec": null,
  "result": null,
  "createdAt": 1797811140,
  "updatedAt": 1797811200,
  "processed": 1,
  "total": 2,
  "etaSec": null
}
```

**其他情况**　查询成功但任务失败

```json
{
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
}
```

返回 [A6 模块索引](#a6)　·　[P0 联调路径](#journeys)

<a id="op-canceltask"></a>
#### 7.2　取消未完成任务

`POST /tasks/{id}/cancel`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 取消按钮防重复点击，取消与任务完成竞争时重新查 7.1。 |
| 后端 | 只有 queued、running 可取消；取消后工作进程不得提交迟到结果。 |
| 成功 data | [Task](#m-task)　异步任务详情 |
| 异常处理 | `60007` 任务不存在或不可访问 / `60004` 任务已结束。另见[通用错误与恢复](#errors) |
| 验收 | 重复取消返回 cancelled，已成功任务返回 60004。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 任务 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
POST /tasks/task_img_01/cancel
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A6 模块索引](#a6)　·　[P0 联调路径](#journeys)

<a id="op-recenttasks"></a>
#### 7.3　找回进行中或历史任务

`GET /trips/{tripId}/tasks`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 应用重启后按 tripId、状态或类型查找任务，再查详情。 |
| 后端 | 按更新时间倒序，只列当前旅行任务；个人导出另存回执。 |
| 成功 data | [TaskShortPage](#m-taskshortpage)　任务分页 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 预置多用户任务，列表只显示本人且分页正确。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `status` | query | string | 否 | 按状态过滤。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `taskType` | query | string | 否 | 按类型过滤。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/tasks?pageNum=1&pageSize=10&status=succeeded&taskType=image
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A6 模块索引](#a6)　·　[P0 联调路径](#journeys)

<a id="a7"></a>
### A7　素材元数据与生图样式（5）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [9.1](#op-materialgroups) | `GET /trips/{tripId}/materials/groups` | 加载景点分组和数量 | 各组 count 总和等于 total，空库返回 0 和空数组。 |
| [9.2](#op-listmaterials) | `GET /trips/{tripId}/materials` | 分页加载景点素材 | 未点击前不下载原视频，素材 ID 不跨组重复。 |
| [9.4](#op-tagmaterial) | `PATCH /materials/{id}` | 调整素材归类 | 旧版本 53008，原手帐仍能引用素材。 |
| [9.6](#op-getuses) | `GET /materials/{id}/references` | 检查素材引用 | 不泄露其他账号作品或记录编号。 |
| [10.1](#op-getimagestyles) | `GET /ai/images/styles` | 查询生图风格 | 图生图入口只对支持参考图的风格开放。 |

<a id="op-materialgroups"></a>
#### 9.1　加载景点分组和数量

`GET /trips/{tripId}/materials/groups`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 显示全部、各景点、未归类与待整理数。 |
| 后端 | 按旅行与媒体类型聚合；正式素材与待整理附件去重，未归类排最后。 |
| 成功 data | [Groups](#m-groups)　素材分组统计 |
| 异常处理 | `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 各组 count 总和等于 total，空库返回 0 和空数组。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `type` | query | string | 否 | 省略表示全部媒体。`image` / `video` / `audio` / `live_photo` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/materials/groups?type=image
```

**成功响应中的 data**

```json
{
  "total": 1,
  "groups": [
    {
      "poiId": "poi_01",
      "poiName": "大理古城南门",
      "count": 1
    }
  ],
  "pendingCount": 1,
  "usedCount": 0,
  "generatedCount": 0
}
```

返回 [A7 模块索引](#a7)　·　[P0 联调路径](#journeys)

<a id="op-listmaterials"></a>
#### 9.2　分页加载景点素材

`GET /trips/{tripId}/materials`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 仅加载可视区缩略图，切换景点重置页码。 |
| 后端 | 按 createdAt 和 materialId 双降序，未归类和具体 poiId 条件互斥。 |
| 成功 data | [MaterialPage](#m-materialpage)　素材分页 |
| 异常处理 | `51001` 景点不存在 / `52001` 旅行不存在。另见[通用错误与恢复](#errors) |
| 验收 | 未点击前不下载原视频，素材 ID 不跨组重复。 |

unassigned=true 与 poiId 互斥。二者都省略查询全部正式素材。待整理聊天附件由 16.4 提供。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |
| `poiId` | query | string | 否 | 与 unassigned=true 互斥，均省略时查全部 |
| `unassigned` | query | boolean | 否 | 仅查未归类。默认 `false` |
| `type` | query | string | 否 | 省略表示全部媒体。`image` / `video` / `audio` / `live_photo` |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/materials?poiId=poi_01&unassigned=false&type=image&pageNum=1&pageSize=10
```

**成功响应中的 data**

```json
{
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
      "usedInJournal": false,
      "usedInGeneration": false
    }
  ],
  "total": 1,
  "pageNum": 1,
  "pageSize": 10,
  "pages": 1
}
```

返回 [A7 模块索引](#a7)　·　[P0 联调路径](#journeys)

<a id="op-tagmaterial"></a>
#### 9.4　调整素材归类

`PATCH /materials/{id}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 提交更新后的完整标签列表；poiId=null 解除景点关联。 |
| 后端 | 校验版本和目标景点，修改标签不得替换原件。 |
| 成功 data | [Material](#m-material)　素材摘要 |
| 异常处理 | `51001` 景点不存在 / `53007` 素材不存在 / `53008` 素材版本冲突。另见[通用错误与恢复](#errors) |
| 验收 | 旧版本 53008，原手帐仍能引用素材。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 素材 ID |

**请求体**　[MaterialUpdate](#m-materialupdate)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `poiId` | string | 是 | 是 | 景点 ID，null 代表未归类 |
| `tags` | 数组&lt;string&gt; | 是 | 否 | 全量覆盖标签，[] 清空。0～10 项，每项 1～30 字符 |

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

**成功响应中的 data**

```json
{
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
  "updatedAt": 1797811200,
  "usedInGeneration": false,
  "usedInJournal": false,
  "processing": "pending"
}
```

返回 [A7 模块索引](#a7)　·　[P0 联调路径](#journeys)

<a id="op-getuses"></a>
#### 9.6　检查素材引用

`GET /materials/{id}/references`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 删除前列出相关原始记录、手帐及公开版本。 |
| 后端 | 按本人授权范围查询使用关系，返回删除所需版本。 |
| 成功 data | [References](#m-references)　素材删除影响 |
| 异常处理 | `53007` 素材不存在。另见[通用错误与恢复](#errors) |
| 验收 | 不泄露其他账号作品或记录编号。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 素材 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /materials/m_01/references
```

**成功响应中的 data**

```json
{
  "journalIds": [
    "j_01"
  ],
  "recordIds": [
    "rec_01"
  ],
  "postIds": [],
  "version": 1
}
```

返回 [A7 模块索引](#a7)　·　[P0 联调路径](#journeys)

<a id="op-getimagestyles"></a>
#### 10.1　查询生图风格

`GET /ai/images/styles`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 展示可用风格和模式，列表为空时保留用户输入。 |
| 后端 | 读取本地风格配置和已启用服务能力，未接模型时可用测试配置。 |
| 成功 data | [Styles](#m-styles)　风格列表 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 图生图入口只对支持参考图的风格开放。 |

无请求体。只携带公共请求头。

**请求示例**

```http
GET /ai/images/styles
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A7 模块索引](#a7)　·　[P0 联调路径](#journeys)

<a id="a8"></a>
### A8　整理结果、草稿与预览（5）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [17.2](#op-findings) | `GET /organizations/{batchId}/items` | 查询分类详情 | 五类可分别读取，数量与 17.4 一致。 |
| [17.3](#op-correctitem) | `PATCH /organization-items/{itemId}` | 手动修改分类与关联 | 旧版预览不可继续生成，原始流水保持不变。 |
| [17.4](#op-getbatch) | `GET /organizations/{batchId}` | 刷新批次摘要 | 无内容的类别也返回 0，部分失败明确标注。 |
| [18.1](#op-previewdraft) | `POST /trips/{tripId}/journal-previews` | 预览生成范围和内容块 | 未整理返回 61003，已删流水不出现在预览内。 |
| [23.1](#op-sharepreview) | `POST /share-previews` | 预览导出并复制摘要 | 预览不创建导出任务，版本过期返回 70002。 |

<a id="op-findings"></a>
#### 17.2　查询分类详情

`GET /organizations/{batchId}/items`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 按批次和分类分页，素材缩略图与录音波形按需加载。 |
| 后端 | 仅查询已产生的整理项，不主动触发识别。 |
| 成功 data | [FindingPage](#m-findingpage)　分类条目分页 |
| 异常处理 | `61003` 记录尚未整理或源版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 五类可分别读取，数量与 17.4 一致。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `batchId` | path | string | 是 | batchId 路径标识 |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `category` | query | string | 否 | 选择五类之一。`places` / `observations` / `audio` / `visual` / `expenses` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /organizations/batch_01/items?pageNum=1&pageSize=10&category=observations
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A8 模块索引](#a8)　·　[P0 联调路径](#journeys)

<a id="op-correctitem"></a>
#### 17.3　手动修改分类与关联

`PATCH /organization-items/{itemId}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 用户更正后刷新批次和预览，保留原始记录。 |
| 后端 | 更新整理项及批次版本，禁止通过改分类隐式修改账本。 |
| 成功 data | [Finding](#m-finding)　整理条目 |
| 异常处理 | `61003` 记录尚未整理或源版本过期。另见[通用错误与恢复](#errors) |
| 验收 | 旧版预览不可继续生成，原始流水保持不变。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `itemId` | path | string | 是 | itemId 路径标识 |

**请求体**　[CorrectItem](#m-correctitem)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `category` | string | 是 | 否 | 修改后的分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | string | 是 | 否 | 文字或指令。1～4000 字符 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |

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

**成功响应中的 data**

```json
{
  "itemId": "item_01",
  "recordId": "rec_01",
  "category": "observations",
  "text": "傍晚在古城门前听到一首歌。",
  "mediaIds": [
    "m_01"
  ],
  "poiId": "poi_01",
  "version": 2
}
```

返回 [A8 模块索引](#a8)　·　[P0 联调路径](#journeys)

<a id="op-getbatch"></a>
#### 17.4　刷新批次摘要

`GET /organizations/{batchId}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 恢复整理结果页，展示成功项、失败项和进度。 |
| 后端 | 始终返回五类计数及失败列表；部分失败可仅重试失败记录。 |
| 成功 data | [Organized](#m-organized)　五类整理摘要 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 无内容的类别也返回 0，部分失败明确标注。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `batchId` | path | string | 是 | batchId 路径标识 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /organizations/batch_01
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A8 模块索引](#a8)　·　[P0 联调路径](#journeys)

<a id="op-previewdraft"></a>
#### 18.1　预览生成范围和内容块

`POST /trips/{tripId}/journal-previews`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 选择已整理批次、模板和是否纳入账目，仅预览。 |
| 后端 | 读取已整理项构造预览，不必调用生成模型。冻结批次、模板和有效账目版本。 |
| 成功 data | [DraftResult](#m-draftresult)　待确认手帐草稿 |
| 异常处理 | `61003` 记录尚未整理或源版本过期 / `61004` 没有符合条件的记录 / `70005` 模板版本不可用。另见[通用错误与恢复](#errors) |
| 验收 | 未整理返回 61003，已删流水不出现在预览内。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[PreviewRequest](#m-previewrequest)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `batchId` | string | 是 | 否 | 成功整理批次 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `instruction` | string | 否 | 否 | 0～300 字，可留空。0～300 字符 |
| `includeExpenses` | boolean | 是 | 否 | 仅纳入已确认的有效账目 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `otherBatchIds` | 数组&lt;string&gt; | 否 | 否 | 合并多次整理的更多同旅行批次，预览时冻结各自版本 |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [A8 模块索引](#a8)　·　[P0 联调路径](#journeys)

<a id="op-sharepreview"></a>
#### 23.1　预览导出并复制摘要

`POST /share-previews`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 预览摘要、媒体数量与静态格式提示，支持复制文本。 |
| 后端 | 按已保存版本拼接摘要，不发布、不上传到社交平台。 |
| 成功 data | [Summary](#m-summary)　分享预览 |
| 异常处理 | `70003` 导出参数有误 / `70007` 手帐不存在 / `70002` 手帐版本冲突。另见[通用错误与恢复](#errors) |
| 验收 | 预览不创建导出任务，版本过期返回 70002。 |

**请求体**　[ShareInput](#m-shareinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `format` | string | 是 | 否 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | boolean | 是 | 否 | 是否另附音视频档案包 |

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

**成功响应中的 data**

```json
{
  "title": "大理一日",
  "summary": "傍晚在大理古城听街巷里的歌声。",
  "imageCount": 1,
  "videoCount": 1,
  "audioCount": 1,
  "warning": "静态图片和 PDF 不播放音视频。"
}
```

返回 [A8 模块索引](#a8)　·　[P0 联调路径](#journeys)

<a id="a9"></a>
### A9　路线数据与社区状态（7）

| 编号 | 方法与路径 | 用途 | 验收重点 |
| --- | --- | --- | --- |
| [21.1](#op-addsamples) | `POST /trips/{tripId}/track-samples` | 追加定位或手动打卡 | 重复包不重复累计，撤回授权后拒收新 GPS 数据。 |
| [21.2](#op-buildtrack) | `POST /trips/{tripId}/tracks` | 生成实际路线 | 少于两个有效点返回 63003，不使用计划路线代替。 |
| [21.3](#op-gettrack) | `GET /trips/{tripId}/tracks/current` | 查看实际路线与统计 | 绕行轨迹与计划路线不同，统计没有被计划覆盖。 |
| [21.4](#op-edittrack) | `PUT /trips/{tripId}/tracks/current` | 手动调整实际路线 | 旧版本返回 63005，重新打开时修改仍有效。 |
| [22.2](#op-publication) | `GET /journals/{id}/publication` | 查询作者发布状态 | 其他用户无法读取审核原因。 |
| [22.5](#op-reaction) | `PUT /community/posts/{postId}/reaction` | 点赞、收藏或取消 | 同状态反复提交计数不变，游客返回 40005。 |
| [22.6](#op-flagpost) | `POST /community/posts/{postId}/reports` | 举报公开内容 | 目标撤回后不可再操作，已受理举报保留处理记录。 |

<a id="op-addsamples"></a>
#### 21.1　追加定位或手动打卡

`POST /trips/{tripId}/track-samples`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 先用手动打卡或测试坐标联调。系统定位需用户授权，断网后按 sampleId 补传。 |
| 后端 | 按账号、旅行及采样编号去重，拒收未授权的自动采样。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `63001` 缺少定位授权。另见[通用错误与恢复](#errors) |
| 验收 | 重复包不重复累计，撤回授权后拒收新 GPS 数据。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[Samples](#m-samples)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `samples` | 数组&lt;[Sample](#m-sample)&gt; | 是 | 否 | 按时间升序，按账号、旅行与 sampleId 去重。1～500 项 |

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
    },
    {
      "sampleId": "s_02",
      "point": {
        "lng": 100.166,
        "lat": 25.689
      },
      "sampledAt": 1797811195,
      "source": "checkin",
      "staySec": 0,
      "poiId": "poi_02",
      "added": true
    }
  ]
}
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-buildtrack"></a>
#### 21.2　生成实际路线

`POST /trips/{tripId}/tracks`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 首次 baseVersion=0，重新生成传当前版本并确认。 |
| 后端 | 后台按时间合并轨迹、去重并保留绕行；本地计算可先用预置点验收。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `52001` 旅行不存在 / `63005` 路线版本冲突 / `63003` 轨迹不足。另见[通用错误与恢复](#errors) |
| 验收 | 少于两个有效点返回 63003，不使用计划路线代替。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[TrackBuild](#m-trackbuild)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `baseVersion` | integer | 是 | 否 | 首次为 0，重新生成必须提供当前版本。≥ 0 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /trips/tr_01/tracks

{
  "baseVersion": 0,
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "taskId": "task_track_01",
  "taskType": "track",
  "status": "queued"
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-gettrack"></a>
#### 21.3　查看实际路线与统计

`GET /trips/{tripId}/tracks/current`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 回顾页显示里程、停留点和新增点数。 |
| 后端 | 读取最近成功的轨迹版本，未生成时明确返回 63003。 |
| 成功 data | [Track](#m-track)　实际路线 |
| 异常处理 | `63003` 轨迹不足。另见[通用错误与恢复](#errors) |
| 验收 | 绕行轨迹与计划路线不同，统计没有被计划覆盖。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /trips/tr_01/tracks/current
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-edittrack"></a>
#### 21.4　手动调整实际路线

`PUT /trips/{tripId}/tracks/current`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 提交完整点列和当前版本，已导入图片不自动替换。 |
| 后端 | 重新计算距离、保留原始采样，旧版本拒绝更新。 |
| 成功 data | [Track](#m-track)　实际路线 |
| 异常处理 | `63005` 路线版本冲突 / `63003` 轨迹不足。另见[通用错误与恢复](#errors) |
| 验收 | 旧版本返回 63005，重新打开时修改仍有效。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[TrackEdit](#m-trackedit)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `points` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | 按移动顺序提交，保留未经修改的原始采样。至少 2 项 |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-publication"></a>
#### 22.2　查询作者发布状态

`GET /journals/{id}/publication`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 仅作者可查看审核状态和驳回原因。 |
| 后端 | 验证作品归属，未公开时返回 private。 |
| 成功 data | [Publication](#m-publication)　作品发布状态 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 其他用户无法读取审核原因。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 手帐 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /journals/j_01/publication
```

**成功响应中的 data**

```json
{
  "postId": "post_01",
  "status": "reviewing"
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-reaction"></a>
#### 22.5　点赞、收藏或取消

`PUT /community/posts/{postId}/reaction`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 传点赞和收藏两个目标状态，不按点击次数累加。 |
| 后端 | 按账号和公开快照唯一写入，撤回后禁止互动。 |
| 成功 data | [PostCard](#m-postcard)　公开手帐卡片 |
| 异常处理 | `71003` 作品未公开或已撤回。另见[通用错误与恢复](#errors) |
| 验收 | 同状态反复提交计数不变，游客返回 40005。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | string | 是 | postId 路径标识 |

**请求体**　[React](#m-react)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `liked` | boolean | 是 | 否 | 目标点赞状态 |
| `favorited` | boolean | 是 | 否 | 目标收藏状态 |

**请求示例**

```http
PUT /community/posts/post_01/reaction

{
  "liked": true,
  "favorited": true
}
```

**成功响应中的 data**

```json
{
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
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="op-flagpost"></a>
#### 22.6　举报公开内容

`POST /community/posts/{postId}/reports`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 前端 | 提交具体举报原因并显示受理结果。 |
| 后端 | 登记到受限处理队列，对作者隐藏举报人资料。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `71003` 作品未公开或已撤回。另见[通用错误与恢复](#errors) |
| 验收 | 目标撤回后不可再操作，已受理举报保留处理记录。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | string | 是 | postId 路径标识 |

**请求体**　[Report](#m-report)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `reason` | string | 是 | 否 | 具体原因。1～300 字符 |

**请求示例**

```http
POST /community/posts/post_01/reports

{
  "reason": "图片未经授权"
}
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [A9 模块索引](#a9)　·　[P0 联调路径](#journeys)

<a id="external"></a>
## B 组 · 配置依赖后才能完整验收的接口
B 组 32 个操作。接口行为中依赖的服务须在测试环境实际接通后再判定完成。任务查询、原始消息保存和手帐保存复用 A 组操作。

<a id="b1"></a>
### B1　验证码与个人数据（4）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [14.2](#op-sendcode) | `POST /auth/challenges` | 申请验证码 | 短信网关 |
| [14.3](#op-verifylogin) | `POST /auth/sessions` | 注册或登录 | 短信验证 |
| [14.10](#op-eraseaccount) | `POST /me/deletion` | 确认注销账号 | 短信验证与异步清理 |
| [14.11](#op-personaldownload) | `POST /me/data-exports` | 导出个人数据 | 私有存储、打包进程 |

<a id="op-sendcode"></a>
#### 14.2　申请验证码

`POST /auth/challenges`　·　免登录　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 短信网关 |
| 前端 | 填写手机号后请求验证码，按 retryAfterSec 控制重新发送。 |
| 后端 | 隔离测试号码可接本地短信替身；按手机号、设备与来源限流。 |
| 成功 data | [Challenge](#m-challenge)　验证请求 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 真实号码可收取验证码，响应与普通日志不含验证码。 |

**请求体**　[SendCode](#m-sendcode)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `phone` | string | 是 | 否 | 带国家码的手机号，示例不可用。1～20 字符 |
| `purpose` | string | 是 | 否 | 使用目的。`login` / `delete_account` |

**请求示例**

```http
POST /auth/challenges

{
  "phone": "+8600000000000",
  "purpose": "login"
}
```

**成功响应中的 data**

```json
{
  "challengeId": "ch_01",
  "expireAt": 1797812100,
  "retryAfterSec": 60
}
```

返回 [B1 模块索引](#b1)　·　[P0 联调路径](#journeys)

<a id="op-verifylogin"></a>
#### 14.3　注册或登录

`POST /auth/sessions`　·　免登录　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 短信验证 |
| 前端 | 传 challengeId、验证码和生效协议，成功后保存会话。 |
| 后端 | 验证流水一次性消费；首次注册，已有手机号直接登录，绑定同意记录。 |
| 成功 data | [Session](#m-session)　会话 |
| 异常处理 | `40001` 验证码无效或已过期 / `40002` 协议版本已更新。另见[通用错误与恢复](#errors) |
| 验收 | 同一手机号再次登录 accountId 不变、isNew=false，过期验证码返回 40001。 |

开发环境以短信替身测试。本例手机号和验证码均为占位，不可用于真实登录。登录过期时间以服务端返回为准。

**请求体**　[Login](#m-login)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `challengeId` | string | 是 | 否 | 登录验证流水 ID |
| `code` | string | 是 | 否 | 短信验证码，示例无效。1～10 字符 |
| `consent` | [Accept](#m-accept) | 是 | 否 | 同意当前协议 |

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

**成功响应中的 data**

```json
{
  "accountId": "a_01",
  "role": "user",
  "accessToken": "demo_access",
  "expireAt": 1797812100,
  "refreshToken": "demo_refresh",
  "isNew": true,
  "refreshExpireAt": 1800403200
}
```

返回 [B1 模块索引](#b1)　·　[P0 联调路径](#journeys)

<a id="op-eraseaccount"></a>
#### 14.10　确认注销账号

`POST /me/deletion`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 短信验证与异步清理 |
| 前端 | 先调 14.2，purpose 选 delete_account，展示影响后确认。 |
| 后端 | 核对用途、本人手机号和当前会话，受理后立即撤销会话与公开访问，后台清理。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `40004` 敏感操作未确认。另见[通用错误与恢复](#errors) |
| 验收 | 登录验证码不能注销；done 仅表示已受理。 |

**请求体**　[Erase](#m-erase)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `challengeId` | string | 是 | 否 | 注销专用验证流水 |
| `code` | string | 是 | 否 | 注销验证码。1～10 字符 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/deletion

{
  "challengeId": "ch_del",
  "code": "000000",
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [B1 模块索引](#b1)　·　[P0 联调路径](#journeys)

<a id="op-personaldownload"></a>
#### 14.11　导出个人数据

`POST /me/data-exports`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 私有存储、打包进程 |
| 前端 | 确认后记录 taskId，经 7.1 获取 account_exportResult。 |
| 后端 | 导出本人资料、记录、旅行、手帐和授权媒体清单，下载地址限时。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | tripId 为 null，其他账号不能查询或下载。 |

**请求体**　[Confirm](#m-confirm)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /me/data-exports

{
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "taskId": "task_account_export_01",
  "taskType": "account_export",
  "status": "queued"
}
```

返回 [B1 模块索引](#b1)　·　[P0 联调路径](#journeys)

<a id="b2"></a>
### B2　高德地图与行程规划（6）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [5.1](#op-searchpois) | `GET /map/pois` | 按关键词查景点位置 | 高德地点检索 |
| [5.2](#op-nearbypois) | `GET /map/pois/nearby` | 查找附近景点 | 高德周边检索 |
| [5.3](#op-getroute) | `POST /map/routes` | 计算两景点间的路线 | 高德路线服务 |
| [6.1](#op-startplan) | `POST /trips/{tripId}/plans/generate` | 生成首版行程 | 规划工作流与高德 |
| [6.3](#op-replan) | `POST /trips/{tripId}/plans/replan` | 修改行程并重算 | 规划工作流与高德 |
| [15.5](#op-recommend) | `POST /destinations/recommendations` | 按描述推荐目的地 | 偏好解析与目的地推荐 |

<a id="op-searchpois"></a>
#### 5.1　按关键词查景点位置

`GET /map/pois`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德地点检索 |
| 前端 | 输入关键词、城市，选择候选项时保存 poiId。 |
| 后端 | 归一化为 GCJ02 坐标，同名景点按 ID 区分。 |
| 成功 data | [PoiPage](#m-poipage)　景点分页 |
| 异常处理 | `51001` 景点不存在 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 空搜索返回空页，限流返回 51002。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `keyword` | query | string | 是 | 景点名称或关键词。1～60 字符 |
| `city` | query | string | 是 | 限定城市。1～80 字符 |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /map/pois?keyword=古城南门&city=大理&pageNum=1&pageSize=10
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="op-nearbypois"></a>
#### 5.2　查找附近景点

`GET /map/pois/nearby`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德周边检索 |
| 前端 | 无定位权限时允许用户选地图中心。 |
| 后端 | 校验经纬度、半径，按直线距离及 poiId 排序。 |
| 成功 data | [PoiPage](#m-poipage)　景点分页 |
| 异常处理 | `51001` 景点不存在 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 坐标越界拒绝；周边无结果不视为异常。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `lng` | query | number | 是 | 经度。-180～180 |
| `lat` | query | number | 是 | 纬度。-90～90 |
| `radiusM` | query | integer | 否 | 半径，米。默认 `1000`，1～5000 |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /map/pois/nearby?lng=100.164&lat=25.694&radiusM=1000&pageNum=1&pageSize=10
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="op-getroute"></a>
#### 5.3　计算两景点间的路线

`POST /map/routes`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德路线服务 |
| 前端 | 试算两个不同景点的路线，在地图渲染折线。 |
| 后端 | 只返回路线预览，不写入计划，标明米和秒。 |
| 成功 data | [Segment](#m-segment)　两点间路线 |
| 异常处理 | `51001` 景点不存在 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 不可达返回 51005，旧行程不变。 |

**请求体**　[RouteInput](#m-routeinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `fromPoiId` | string | 是 | 否 | 起点 |
| `toPoiId` | string | 是 | 否 | 终点，与起点不同 |
| `mode` | string | 是 | 否 | 交通方式。`walk` / `drive` |

**请求示例**

```http
POST /map/routes

{
  "fromPoiId": "poi_01",
  "toPoiId": "poi_02",
  "mode": "walk"
}
```

**成功响应中的 data**

```json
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
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="op-startplan"></a>
#### 6.1　生成首版行程

`POST /trips/{tripId}/plans/generate`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 规划工作流与高德 |
| 前端 | 提交当前旅行版本和方式，拿到任务编号后查 7.1。 |
| 后端 | 只接受 planVersion=0，按需求分日、匹配景点、计算相邻路段。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `52001` 旅行不存在 / `52002` 旅行或行程版本过期 / `52003` 该旅行已有规划任务运行。另见[通用错误与恢复](#errors) |
| 验收 | 一个旅行只允许一个规划任务，成功后 6.2 可回读。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[PlanInput](#m-planinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `mode` | string | 是 | 否 | 交通方式。`walk` / `drive` |

**请求示例**

```http
POST /trips/tr_01/plans/generate

{
  "version": 1,
  "mode": "walk"
}
```

**成功响应中的 data**

```json
{
  "taskId": "task_plan_01",
  "taskType": "plan",
  "status": "queued"
}
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="op-replan"></a>
#### 6.3　修改行程并重算

`POST /trips/{tripId}/plans/replan`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 规划工作流与高德 |
| 前端 | 拖动后提交全部日程及双版本，保留原 stopId，新增节点省略该字段。 |
| 后端 | 重算受影响路段，提交和落库都校验版本。异步失败不得覆盖旧方案。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `51001` 景点不存在 / `52001` 旅行不存在 / `52002` 旅行或行程版本过期 / `52003` 该旅行已有规划任务运行 / `52004` 行程节点、天数或约束不合法。另见[通用错误与恢复](#errors) |
| 验收 | 跨日不连线，单日 N 站对应 max(N−1,0) 段。 |

schedule 传入时必须提供所有日序，且全程至少一个节点。仅变更交通方式可以省略 schedule 和 requirements。服务端禁止旧任务延迟写回。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[ReplanInput](#m-replaninput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前旅行 version。≥ 1 |
| `planVersion` | integer | 是 | 否 | 当前方案版本。≥ 1 |
| `mode` | string | 是 | 否 | 新的交通方式。`walk` / `drive` |
| `requirements` | [TripInput](#m-tripinput) | 否 | 否 | 改变偏好、日期、人数或天数时传整份需求，目的地不可改 |
| `schedule` | 数组&lt;[DayEdit](#m-dayedit)&gt; | 否 | 否 | 手动调整时传全部天，遗漏节点即删除。1～30 项 |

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

**成功响应中的 data**

```json
{
  "taskId": "task_replan_01",
  "taskType": "replan",
  "status": "queued"
}
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="op-recommend"></a>
#### 15.5　按描述推荐目的地

`POST /destinations/recommendations`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 偏好解析与目的地推荐 |
| 前端 | 解析后允许修改偏好，换一批时提交 exclude。 |
| 后端 | 至少返回两个有理由的候选；用户选定后再创建旅行。 |
| 成功 data | [Choices](#m-choices)　推荐结果 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 候选不含排除项，匹配分不显示为客观概率。 |

**请求体**　[Ideas](#m-ideas)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `description` | string | 是 | 否 | 至少含时长、预算、偏好之一。1～500 字符 |
| `days` | integer | 否 | 否 | 用户修正的天数。1～30 |
| `budgetMinor` | integer | 否 | 否 | 用户预算，单位分。≥ 0 |
| `preferences` | 数组&lt;string&gt; | 否 | 否 | 用户修正后优先采用的标签 |
| `exclude` | 数组&lt;string&gt; | 否 | 否 | 换一批时排除已展示目的地 |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [B2 模块索引](#b2)　·　[P0 联调路径](#journeys)

<a id="b3"></a>
### B3　文件、实况与生图（7）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [8.1](#op-getuploadticket) | `POST /material-uploads` | 申请直传或恢复上传 | 私有对象存储 |
| [8.2](#op-confirmupload) | `POST /material-uploads/complete` | 确认上传并写入素材库 | 私有存储与媒体校验 |
| [8.3](#op-getuploadstate) | `GET /material-uploads/{uploadId}` | 恢复上传进度 | 存储分片状态 |
| [9.3](#op-getmaterial) | `GET /materials/{id}` | 获取预览、播放或下载地址 | 私有存储与预览 |
| [9.5](#op-pairlive) | `POST /trips/{tripId}/live-photos` | 合并实况照片 | 照片与视频配对 |
| [9.7](#op-removematerial) | `DELETE /materials/{id}` | 确认删除素材 | 存储删除与引用回收 |
| [10.2](#op-generateimage) | `POST /ai/images/generate` | 提交文生图或图生图 | 提示词处理、生图模型与存储 |

<a id="op-getuploadticket"></a>
#### 8.1　申请直传或恢复上传

`POST /material-uploads`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 私有对象存储 |
| 前端 | 按 offset、size 切片并直传，保存 ETag。续签用原 uploadId 和新的操作键。 |
| 后端 | 绑定账号、目的和文件属性，签发限时地址，只列未完成分片。 |
| 成功 data | [Ticket](#m-ticket)　直传凭证 |
| 异常处理 | `53001` 不支持的文件类型 / `52001` 旅行不存在 / `53003` 上传会话无效或文件不匹配 / `53002` 文件过大。另见[通用错误与恢复](#errors) |
| 验收 | 中断后仅补缺片，文件过大返回 53002。 |

**请求体**　[UploadInput](#m-uploadinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 所属旅行 ID |
| `type` | string | 是 | 否 | 媒体类型。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `ext` | string | 是 | 否 | 小写后缀，不带点。`jpg` / `jpeg` / `png` / `webp` / `mp4` / `mov` / `m4a` / `mp3` / `wav` / `heic` |
| `mimeType` | string | 是 | 否 | 应与文件实际类型匹配 |
| `size` | Long | 是 | 否 | 原始文件总字节数。≥ 1 |
| `uploadId` | string | 否 | 否 | 续传或续签时带原会话 ID，首次省略 |
| `purpose` | string | 否 | 否 | 主动存素材、助手附件或头像。附件先进入暂存区。。`library` / `attachment` / `avatar`，默认 `library` |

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

对象存储直传示意，按实际返回的 putUrl 和 headers 发送。

```http
PUT /put/part1 HTTP/1.1
Host: media.example.invalid
Content-Type: image/jpeg

<对应分片的文件字节>
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-confirmupload"></a>
#### 8.2　确认上传并写入素材库

`POST /material-uploads/complete`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 私有存储与媒体校验 |
| 前端 | 提交完整回执，成功取得 materialId 后再清理本地待传副本。 |
| 后端 | 核对分片和真实类型，必要时合并。按 uploadId 唯一登记，attachment 暂存不自动归类。 |
| 成功 data | [MaterialDetail](#m-materialdetail)　素材及原件地址 |
| 异常处理 | `53001` 不支持的文件类型 / `51001` 景点不存在 / `53003` 上传会话无效或文件不匹配 / `53004` 分片缺失或校验失败 / `53002` 文件过大 / `53005` 合并后文件校验失败 / `53006` 素材登记失败。另见[通用错误与恢复](#errors) |
| 验收 | 重复确认返回同一 materialId，分片缺失 53004。 |

**请求体**　[UploadDone](#m-uploaddone)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 所属旅行 ID |
| `uploadId` | string | 是 | 否 | 上传会话，绑定当前账号和旅行 |
| `key` | string | 是 | 否 | 服务端生成的对象键 |
| `type` | string | 是 | 否 | 与申请一致。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `size` | Long | 是 | 否 | 总字节数。≥ 1 |
| `parts` | 数组&lt;[PartReceipt](#m-partreceipt)&gt; | 是 | 否 | 按编号升序回传全部分片回执。至少 1 项 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `tags` | 数组&lt;string&gt; | 否 | 否 | 打卡标签，默认 []。0～10 项，每项 1～30 字符 |
| `capturedAt` | Long | 否 | 是 | 拍摄或录音时间，未知留空 |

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

**成功响应中的 data**

```json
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
  "url": "https://media.example.invalid/m_01.jpg",
  "expireAt": 1797812100,
  "processing": "pending",
  "usedInJournal": false,
  "usedInGeneration": false
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-getuploadstate"></a>
#### 8.3　恢复上传进度

`GET /material-uploads/{uploadId}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 存储分片状态 |
| 前端 | 恢复应用时先读取会话；registered 直接取素材，uploaded 调 8.2。 |
| 后端 | 核对归属并对照存储分片状态，返回完成列表。 |
| 成功 data | [UploadState](#m-uploadstate)　上传会话状态 |
| 异常处理 | `53003` 上传会话无效或文件不匹配。另见[通用错误与恢复](#errors) |
| 验收 | 过期会话需重新申请，不删除本地原件。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `uploadId` | path | string | 是 | uploadId 路径标识 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /material-uploads/up_01
```

**成功响应中的 data**

```json
{
  "uploadId": "up_01",
  "status": "registered",
  "completed": [
    {
      "partNumber": 1,
      "etag": "etag-demo-01"
    }
  ],
  "materialId": "m_01"
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-getmaterial"></a>
#### 9.3　获取预览、播放或下载地址

`GET /materials/{id}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 私有存储与预览 |
| 前端 | 可视区按素材 ID 获取短期链接，过期重新查一次，离屏暂停播放。 |
| 后端 | 校验账号并签发地址，录音附波形或缺省占位，实况附运动视频引用。 |
| 成功 data | [MaterialDetail](#m-materialdetail)　素材及原件地址 |
| 异常处理 | `53007` 素材不存在。另见[通用错误与恢复](#errors) |
| 验收 | 原件过期可刷新，其他用户不能获取地址。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 素材 ID |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /materials/m_01
```

**成功响应中的 data**

```json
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
  "url": "https://media.example.invalid/m_01.jpg",
  "expireAt": 1797812100,
  "processing": "pending",
  "usedInJournal": false,
  "usedInGeneration": false
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-pairlive"></a>
#### 9.5　合并实况照片

`POST /trips/{tripId}/live-photos`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 照片与视频配对 |
| 前端 | 分别上传静态图和配套短片，提交同一配对标识。 |
| 后端 | 核实同一旅行与文件配对关系，合并为单个逻辑素材。 |
| 成功 data | [Material](#m-material)　素材摘要 |
| 异常处理 | `53007` 素材不存在 / `53010` 实况媒体配对失败。另见[通用错误与恢复](#errors) |
| 验收 | 配对失败 53010，成功后列表只计一条。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[LiveInput](#m-liveinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `stillId` | string | 是 | 否 | 已上传的静态照片 ID |
| `motionId` | string | 是 | 否 | 已上传的配对视频 ID |
| `pairKey` | string | 是 | 否 | 同一设备素材配对标识 |

**请求示例**

```http
POST /trips/tr_01/live-photos

{
  "stillId": "m_01",
  "motionId": "m_vid_01",
  "pairKey": "pair_01"
}
```

**成功响应中的 data**

```json
{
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
  "motionMaterialId": "m_vid_01",
  "usedInGeneration": false
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-removematerial"></a>
#### 9.7　确认删除素材

`DELETE /materials/{id}`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 存储删除与引用回收 |
| 前端 | 先查 9.6，解除引用后按所示版本确认。 |
| 后端 | 保护手帐和公开引用，撤销访问并清理无引用文件，保留消息删除占位。 |
| 成功 data | [Done](#m-done)　操作回执 |
| 异常处理 | `53007` 素材不存在 / `53008` 素材版本冲突 / `53009` 媒体仍被引用。另见[通用错误与恢复](#errors) |
| 验收 | 仍被引用返回 53009，删除生成图不影响原图。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | path | string | 是 | 素材 ID |
| `version` | query | integer | 是 | 待修改资源的当前版本。≥ 1 |
| `decision` | query | string | 是 | 用户已明确确认。`confirmed` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
DELETE /materials/m_01?version=1&decision=confirmed
```

**成功响应中的 data**

```json
{
  "done": true,
  "updatedAt": 1797811200
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="op-generateimage"></a>
#### 10.2　提交文生图或图生图

`POST /ai/images/generate`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 提示词处理、生图模型与存储 |
| 前端 | 选择 10.1 风格；图生图先登记参考图；任务成功后由用户决定是否插入。 |
| 后端 | 保留原始限制，经润色后调用可用服务。文件和素材记录成功保存才报成功。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `60001` 生图参数组合无效 / `60005` 原始提示词超出 300 字 / `60008` 参考图不可用 / `51001` 景点不存在 / `52001` 旅行不存在 / `53007` 素材不存在 / `60009` 风格或服务不支持当前模式 / `60010` 输入或结果未通过内容校验。另见[通用错误与恢复](#errors) |
| 验收 | 文生图不传参考图，图生图必传本人当前旅行图片。模型超时不重复扣费重试。 |

mode=text_to_image 时省略 referenceMaterialId，image_to_image 只传一张已授权同旅行图片。可用 provider 由部署配置决定，不要求所有服务同时启用。

**请求体**　[GenerateImage](#m-generateimage)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `mode` | string | 是 | 否 | 文生图或图生图。`text_to_image` / `image_to_image` |
| `prompt` | string | 是 | 否 | 原始提示词，去掉首尾空白后不能为空。1～300 字符 |
| `styleId` | string | 是 | 否 | 来自风格列表 |
| `referenceMaterialId` | string | 条件 | 否 | 图生图必填一张本旅行图片，文生图必须省略 |
| `provider` | string | 否 | 否 | 候选服务别名，只启用实际配置的服务；默认由后端路由。`doubao` / `gemini` / `openai_image2` |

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

**文生图请求体**

```json
{
  "tripId": "tr_01",
  "mode": "text_to_image",
  "styleId": "watercolor",
  "prompt": "傍晚的大理古城南门，暖色侧光，横向构图。"
}
```

**成功响应中的 data**

```json
{
  "taskId": "task_img_01",
  "taskType": "image",
  "status": "queued"
}
```

返回 [B3 模块索引](#b3)　·　[P0 联调路径](#journeys)

<a id="b4"></a>
### B4　助手指令、整理与手帐生成（3）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [16.3](#op-answercommand) | `POST /assistant/commands/{commandId}/decision` | 补充信息或确认指令 | 助手意图识别和业务路由 |
| [17.1](#op-organize) | `POST /trips/{tripId}/organizations` | 按明确指令整理 | 文本、语音与图像识别 |
| [18.2](#op-generatedraft) | `POST /trips/{tripId}/journal-generations` | 以指令生成可编辑手帐 | 手帐生成模型 |

<a id="op-answercommand"></a>
#### 16.3　补充信息或确认指令

`POST /assistant/commands/{commandId}/decision`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 助手意图识别和业务路由 |
| 前端 | 16.1 返回 pending 时仅追问缺失项，传 commandId 和确认决定。 |
| 后端 | 绑定账号、指令、目标版本和有效期。确认后仅执行一次，取消无业务副作用。 |
| 成功 data | [Reply](#m-reply)　助手处理结果 |
| 异常处理 | `52002` 旅行或行程版本过期 / `61002` 确认请求失效或已处理 / `62001` 金额、币种或分摊不明确。另见[通用错误与恢复](#errors) |
| 验收 | 金额或分摊仍不清楚就继续询问，不得擅自入账。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `commandId` | path | string | 是 | commandId 路径标识 |

**请求体**　[CommandDecision](#m-commanddecision)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `decision` | string | 是 | 否 | 用户选择。`confirm` / `cancel` |
| `supplement` | string | 否 | 否 | 只补充所缺字段，仍不明确时继续追问。1～500 字符 |

**请求示例**

```http
POST /assistant/commands/cmd_01/decision

{
  "decision": "confirm",
  "supplement": "两人均摊"
}
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B4 模块索引](#b4)　·　[P0 联调路径](#journeys)

<a id="op-organize"></a>
#### 17.1　按明确指令整理

`POST /trips/{tripId}/organizations`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 文本、语音与图像识别 |
| 前端 | 凭用户明确指令的 inputMessageId 提交范围；已有 taskId 时直接查 7.1。 |
| 后端 | 按 commandMessageId 去重，输出五类统计。未确认的消费不能直接入账。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `52001` 旅行不存在 / `61001` 缺少明确操作指令 / `61004` 没有符合条件的记录。另见[通用错误与恢复](#errors) |
| 验收 | 单项失败保留成功项和原件，部分失败只重试缺失记录。 |

scope=records 要求 recordIds；date 要求 date；trip 处理当前旅行。部分重试传 retryBatchId 和失败记录 ID。五类为地点、见闻、录音、图片视频、消费。单纯整理不会自动确认消费。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[OrganizeInput](#m-organizeinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `commandMessageId` | string | 是 | 否 | 包含用户明确整理要求的消息 ID |
| `scope` | string | 是 | 否 | 处理范围。`trip` / `date` / `records` |
| `recordIds` | 数组&lt;string&gt; | 条件 | 否 | records 时必填。至少 1 项 |
| `date` | 日期 | 条件 | 否 | date 时必填，按旅行当地时间解释 |
| `retryBatchId` | string | 否 | 否 | 部分失败重试时带入旧批次，必须重新明确指令，只选失败记录 |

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

**成功响应中的 data**

```json
{
  "taskId": "task_organize_01",
  "taskType": "organize",
  "status": "queued"
}
```

返回 [B4 模块索引](#b4)　·　[P0 联调路径](#journeys)

<a id="op-generatedraft"></a>
#### 18.2　以指令生成可编辑手帐

`POST /trips/{tripId}/journal-generations`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 手帐生成模型 |
| 前端 | 先查 18.1，确认后用预览 draftId 创建任务。 |
| 后端 | 校验输入版本，生成新草稿，不覆盖已有作品。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `61003` 记录尚未整理或源版本过期 / `70005` 模板版本不可用。另见[通用错误与恢复](#errors) |
| 验收 | 取 journalResult.content 和最终 draftId 保存。原作品未确认前保持不变。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[GenerateDraft](#m-generatedraft)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `draftId` | string | 是 | 否 | 预览草稿 ID |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

**请求示例**

```http
POST /trips/tr_01/journal-generations

{
  "draftId": "draft_01",
  "decision": "confirmed"
}
```

**成功响应中的 data**

```json
{
  "taskId": "task_journal_01",
  "taskType": "journal",
  "status": "queued"
}
```

返回 [B4 模块索引](#b4)　·　[P0 联调路径](#journeys)

<a id="b5"></a>
### B5　实时导航、透明路线与文件导出（8）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [20.1](#op-previewnav) | `POST /trips/{tripId}/navigation/preview` | 试算各方式并预览 | 高德路线及交通数据 |
| [20.2](#op-startnav) | `POST /trips/{tripId}/navigation` | 开始导航 | 高德与设备定位 |
| [20.3](#op-readnav) | `GET /navigation/{navId}` | 刷新导航、步骤和路况 | 高德路况 |
| [20.4](#op-offroute) | `POST /navigation/{navId}/deviations` | 报告偏航并获取顺路建议 | 设备定位及周边检索 |
| [20.5](#op-navdecision) | `POST /navigation/{navId}/actions` | 处理偏航、切换方式或结束 | 高德算路与导航会话 |
| [21.5](#op-routepreview) | `POST /trips/{tripId}/route-previews` | 预览计划或实际路线图 | 透明 PNG 渲染与私有存储 |
| [21.6](#op-importmap) | `POST /trips/{tripId}/route-imports` | 确认导入透明路线图 | 图片持久化 |
| [23.2](#op-makeshare) | `POST /share-packages` | 生成导出文件 | 中文渲染、归档与私有存储 |

<a id="op-previewnav"></a>
#### 20.1　试算各方式并预览

`POST /trips/{tripId}/navigation/preview`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德路线及交通数据 |
| 前端 | 选择当前位置或手动起点，展示步行、驾车、骑行、公交用时。 |
| 后端 | 获取路线、步骤和可用方式，试算不产生历史轨迹。 |
| 成功 data | [NavPreview](#m-navpreview)　导航预览 |
| 异常处理 | `63002` 导航会话过期或方案已变化 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 不可用方式时长为 null，路况缺失不得填演示值。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[Navigate](#m-navigate)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `from` | [Point](#m-point) | 是 | 否 | 当前位置或手动选定的起点 |
| `nextStopId` | string | 是 | 否 | 下一站节点 ID |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-startnav"></a>
#### 20.2　开始导航

`POST /trips/{tripId}/navigation`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德与设备定位 |
| 前端 | 主动授权后开始导航，保留 navId 和 version。 |
| 后端 | 校验计划版本、目标节点和授权，建立会话。 |
| 成功 data | [Navigation](#m-navigation)　导航状态 |
| 异常处理 | `63001` 缺少定位授权 / `63002` 导航会话过期或方案已变化 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 未授权 63001，计划过期 63002。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[Navigate](#m-navigate)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `from` | [Point](#m-point) | 是 | 否 | 当前位置或手动选定的起点 |
| `nextStopId` | string | 是 | 否 | 下一站节点 ID |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-readnav"></a>
#### 20.3　刷新导航、步骤和路况

`GET /navigation/{navId}`　·　正式用户令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德路况 |
| 前端 | 应用恢复后读取下一站、步骤、路况和剩余时间。 |
| 后端 | 校验会话归属，按当前方式刷新路况及预计时长。 |
| 成功 data | [Navigation](#m-navigation)　导航状态 |
| 异常处理 | `63002` 导航会话过期或方案已变化 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 切换方式后返回对应步骤，旧会话不能更新计划。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | string | 是 | navId 路径标识 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /navigation/nav_01
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-offroute"></a>
#### 20.4　报告偏航并获取顺路建议

`POST /navigation/{navId}/deviations`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 设备定位及周边检索 |
| 前端 | 设备发现偏航后提交最新有效定位，展示修正或推荐。 |
| 后端 | 计算偏离距离、预计迟到时间和顺路建议，不擅自改行程。 |
| 成功 data | [Detour](#m-detour)　偏航详情 |
| 异常处理 | `63001` 缺少定位授权 / `63002` 导航会话过期或方案已变化 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 同次偏航不重复提示，无候选返回空列表。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | string | 是 | navId 路径标识 |

**请求体**　[FixPoint](#m-fixpoint)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `point` | [Point](#m-point) | 是 | 否 | 已授权的当前坐标 |
| `sampledAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `accuracyM` | number | 是 | 否 | 定位精度，米 |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-navdecision"></a>
#### 20.5　处理偏航、切换方式或结束

`POST /navigation/{navId}/actions`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 高德算路与导航会话 |
| 前端 | 提交动作和最新版本，加入新地点需明确确认。 |
| 后端 | 修正只更新导航；加点须同时提交计划与导航更新；结束后停止采集。 |
| 成功 data | [Navigation](#m-navigation)　导航状态 |
| 异常处理 | `52002` 旅行或行程版本过期 / `63002` 导航会话过期或方案已变化 / `51005` 当前交通方式无可用路线 / `51002` 高德请求限流 / `51003` 高德请求失败或结果异常 / `51004` 高德调用超时。另见[通用错误与恢复](#errors) |
| 验收 | 忽略不加点，加点后 6.2 与 20.3 一致。 |

correct、add、ignore 要求 deviationId；add 要求 poiId 和 decision=confirmed；switch 要求 mode。重新算路的动作提供 from。更改已确认预订前必须再次获得用户确认。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `navId` | path | string | 是 | navId 路径标识 |

**请求体**　[DecideRoute](#m-decideroute)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `action` | string | 是 | 否 | 修正、加点、忽略、切换交通、进入下一站、结束。`correct` / `add` / `ignore` / `switch` / `next` / `end` |
| `deviationId` | string | 条件 | 否 | correct、add、ignore 必传 |
| `poiId` | string | 条件 | 否 | add 必传 |
| `mode` | string | 条件 | 否 | switch 必传。`walk` / `drive` / `transit` / `cycle` |
| `decision` | string | 条件 | 否 | add 或涉及预订变动时必传。`confirmed` |
| `from` | [Point](#m-point) | 条件 | 否 | 重新算路时必传 |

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

**成功响应中的 data**

```json
{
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
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-routepreview"></a>
#### 21.5　预览计划或实际路线图

`POST /trips/{tripId}/route-previews`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 透明 PNG 渲染与私有存储 |
| 前端 | 选 planned 或 actual，提交对应版本，先预览再确认。 |
| 后端 | 只画路线与节点，透明底，无地点文字、底图或账目。 |
| 成功 data | [MapPreview](#m-mappreview)　透明路线预览 |
| 异常处理 | `63005` 路线版本冲突 / `63003` 轨迹不足。另见[通用错误与恢复](#errors) |
| 验收 | 预览不写入素材箱或手帐，切换底色验证透明度。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[MapRender](#m-maprender)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `source` | string | 是 | 否 | 来源。`planned` / `actual` |
| `sourceVersion` | integer | 是 | 否 | 计划或实际路线版本。≥ 1 |

**请求示例**

```http
POST /trips/tr_01/route-previews

{
  "source": "actual",
  "sourceVersion": 1
}
```

**成功响应中的 data**

```json
{
  "previewId": "prev_01",
  "url": "https://media.example.invalid/route.png",
  "expireAt": 1797812100
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-importmap"></a>
#### 21.6　确认导入透明路线图

`POST /trips/{tripId}/route-imports`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 图片持久化 |
| 前端 | 存素材或插入手帐。选择 journal 时提交 journalId 与当前手帐版本。 |
| 后端 | 生成独立 route 块，写入素材和引用。插入时同步更新手帐版本。 |
| 成功 data | [MapSaved](#m-mapsaved)　导入回执 |
| 异常处理 | `63005` 路线版本冲突 / `70002` 手帐版本冲突 / `71004` 预览或导出资源已过期。另见[通用错误与恢复](#errors) |
| 验收 | 冲突不重复插块；移动、缩放、旋转后可通过 12.3 保存。 |

target=journal 时 journalId 与 version 必填，target=library 时省略。预览过期重新取 21.5。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `tripId` | path | string | 是 | 旅行 ID |

**请求体**　[MapSave](#m-mapsave)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `previewId` | string | 是 | 否 | 预览 ID |
| `target` | string | 是 | 否 | 存入素材箱或插入手帐。`library` / `journal` |
| `journalId` | string | 条件 | 否 | 手帐 ID |
| `version` | integer | 条件 | 否 | 待修改资源的当前版本。≥ 1 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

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

**成功响应中的 data**

```json
{
  "materialId": "m_route",
  "journal": {
    "journalId": "j_01",
    "version": 2,
    "blockCount": 6,
    "updatedAt": 1797811200
  },
  "blockId": "b_route"
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="op-makeshare"></a>
#### 23.2　生成导出文件

`POST /share-packages`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 中文渲染、归档与私有存储 |
| 前端 | 按 23.1 预览的版本提交，用 7.1 取得 packageResult，按顺序下载。 |
| 后端 | 生成长图、PDF、小红书图文或原件档案包。分享与公开独立。 |
| 成功 data | [TaskAck](#m-taskack)　任务受理回执 |
| 异常处理 | `70003` 导出参数有误 / `70007` 手帐不存在 / `70002` 手帐版本冲突。另见[通用错误与恢复](#errors) |
| 验收 | 静态文件只含音视频占位；勾选档案可下载原件，不自动发帖。 |

长图 long_image、PDF pdf、小红书 xiaohongshu、原件包 archive。includeArchive=true 另附音视频原件；选择 archive 时不重复打包。小红书模式只准备图片和文案，不自动发布。

**请求体**　[ShareInput](#m-shareinput)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `format` | string | 是 | 否 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | boolean | 是 | 否 | 是否另附音视频档案包 |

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

**成功响应中的 data**

```json
{
  "taskId": "task_package_01",
  "taskType": "package",
  "status": "queued"
}
```

返回 [B5 模块索引](#b5)　·　[P0 联调路径](#journeys)

<a id="b6"></a>
### B6　完整手帐社区（4）

| 编号 | 方法与路径 | 用途 | 必要依赖 |
| --- | --- | --- | --- |
| [22.1](#op-publish) | `PUT /community/publication` | 公开手帐或撤回公开 | 公开快照与审核流程 |
| [22.3](#op-feed) | `GET /community/posts` | 查询完整手帐信息流 | 公开内容与封面服务 |
| [22.4](#op-postdetail) | `GET /community/posts/{postId}` | 查看与分享完整手帐 | 公开媒体分发 |
| [22.7](#op-reviewpost) | `POST /internal/posts/{postId}/review` | 审核或下架作品 | 内部审核岗位或审核服务 |

<a id="op-publish"></a>
#### 22.1　公开手帐或撤回公开

`PUT /community/publication`　·　正式用户令牌　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 公开快照与审核流程 |
| 前端 | 展示将公开的范围，主动确认后提交。撤回传 private。 |
| 后端 | 公开时生成脱敏快照并等待审核。撤回应立即停止分发并阻止旧审核回写。 |
| 成功 data | [Publication](#m-publication)　作品发布状态 |
| 异常处理 | `70007` 手帐不存在 / `70002` 手帐版本冲突 / `71001` 公开状态或作品快照已变化 / `71002` 内容未通过公开检查。另见[通用错误与恢复](#errors) |
| 验收 | 未通过审核不进信息流；撤回后详情不可访问。 |

**请求体**　[Publish](#m-publish)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `visibility` | string | 是 | 否 | 公开或转私密。`public` / `private` |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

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

**成功响应中的 data**

```json
{
  "postId": "post_01",
  "status": "reviewing"
}
```

返回 [B6 模块索引](#b6)　·　[P0 联调路径](#journeys)

<a id="op-feed"></a>
#### 22.3　查询完整手帐信息流

`GET /community/posts`　·　用户或游客令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 公开内容与封面服务 |
| 前端 | 推荐、最新、收藏按页加载。游客不能查看个人收藏。 |
| 后端 | 仅查询已公开快照，返回封面和当前用户互动状态。 |
| 成功 data | [PostCardPage](#m-postcardpage)　社区作品分页 |
| 异常处理 | 见[通用错误与恢复](#errors) |
| 验收 | 私密及审核中内容均不出现，空库正常返回空页。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `pageNum` | query | integer | 否 | 页码。默认 `1`，≥ 1 |
| `pageSize` | query | integer | 否 | 每页数量。默认 `10`，1～50 |
| `sort` | query | string | 否 | 默认推荐。`recommended` / `latest` / `favorites` |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /community/posts?pageNum=1&pageSize=10&sort=latest
```

**成功响应中的 data**

```json
{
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
}
```

返回 [B6 模块索引](#b6)　·　[P0 联调路径](#journeys)

<a id="op-postdetail"></a>
#### 22.4　查看与分享完整手帐

`GET /community/posts/{postId}`　·　用户或游客令牌　·　无需操作键

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 公开媒体分发 |
| 前端 | 按完整作品渲染，使用公开预览地址，不访问作者私有素材。 |
| 后端 | 检查可见性，按顺序返回安全内容块及有效期。 |
| 成功 data | [PublicPost](#m-publicpost)　完整公开手帐 |
| 异常处理 | `71003` 作品未公开或已撤回。另见[通用错误与恢复](#errors) |
| 验收 | 作者撤回后返回 71003，分享链接也应失效。 |

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | string | 是 | postId 路径标识 |

无请求体。路径和查询参数见上表。

**请求示例**

```http
GET /community/posts/post_01
```

**成功响应中的 data**

```json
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
}
```

返回 [B6 模块索引](#b6)　·　[P0 联调路径](#journeys)

<a id="op-reviewpost"></a>
#### 22.7　审核或下架作品

`POST /internal/posts/{postId}/review`　·　内部岗位凭证　·　必传 Idempotency-Key

| 交接项 | 开发要求 |
| --- | --- |
| 完成依赖 | 内部审核岗位或审核服务 |
| 前端 | 仅审核端使用，移动端只查 22.2。 |
| 后端 | 验证审核权限和快照版本，拒绝或下架时要求提供原因。 |
| 成功 data | [Publication](#m-publication)　作品发布状态 |
| 异常处理 | `71001` 公开状态或作品快照已变化。另见[通用错误与恢复](#errors) |
| 验收 | 普通用户调用返回 10403，撤回后不得重新发布。 |

审核端从受限队列获得 postId 和 journalVersion。reject、hide 必须提供 reason。使用内部服务地址与内部令牌。

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| `postId` | path | string | 是 | postId 路径标识 |

**请求体**　[Review](#m-review)

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `result` | string | 是 | 否 | 通过、拒绝、下架。`approve` / `reject` / `hide` |
| `reason` | string | 条件 | 否 | 拒绝或下架时必填。1～300 字符 |
| `journalVersion` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

**请求示例**

```http
POST /internal/posts/post_01/review

{
  "result": "approve",
  "journalVersion": 1
}
```

**成功响应中的 data**

```json
{
  "postId": "post_01",
  "status": "published"
}
```

返回 [B6 模块索引](#b6)　·　[P0 联调路径](#journeys)

<a id="errors"></a>
## 错误码与恢复

以下是本次操作涉及的错误。每个业务接口均可能返回参数错误、鉴权失败、限流或暂不可用。游客越权按 40005；跨账号资源按不存在处理。HTTP 为“—”的错误仅作为任务结果返回。

| 业务码 | HTTP | 含义 | 前端处理 |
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
| 70005 | 422 | 模板版本不可用 | 重新选择模板 |
| 70006 | 422 | 素材引用无效或类型不符 | 重新绑定对应素材 |
| 70007 | 404 | 手帐不存在 | 刷新列表 |
| 71001 | 409 | 公开状态或作品快照已变化 | 读取最新版 |
| 71002 | 422 | 内容未通过公开检查 | 修改后重新提交 |
| 71003 | 404 | 作品未公开或已撤回 | 退出详情并刷新列表 |
| 71004 | 410 | 预览或导出资源已过期 | 重新生成预览或导出文件 |
| 71005 | — | 导出包生成失败 | 重试任务，不重复发布 |

<a id="models"></a>
## 对象字典
点击接口的响应类型或下表中的对象名称可以跳转。本节的必传列在响应结构中表示服务端必返。条件字段同时遵循对应接口正文。

| 对象 | 对象 | 对象 |
| --- | --- | --- |
| [Accept](#m-accept) 同意协议 | [Block](#m-block) 手帐内容块 | [Budget](#m-budget) 旅行预算 |
| [CategorySpend](#m-categoryspend) 分类花费 | [Challenge](#m-challenge) 验证请求 | [Choices](#m-choices) 推荐结果 |
| [ChooseTrip](#m-choosetrip) 切换当前旅行 | [CommandDecision](#m-commanddecision) 确认或放弃操作 | [Confirm](#m-confirm) 确认操作 |
| [CorrectItem](#m-correctitem) 纠正整理结果 | [Day](#m-day) 每日行程 | [DayEdit](#m-dayedit) 调整后的日程 |
| [DecideRoute](#m-decideroute) 导航动作 | [Detour](#m-detour) 偏航详情 | [DetourPoi](#m-detourpoi) 顺路建议 |
| [Done](#m-done) 操作回执 | [DraftResult](#m-draftresult) 待确认手帐草稿 | [EditTrip](#m-edittrip) 编辑规划前信息 |
| [Erase](#m-erase) 账号注销确认 | [Error](#m-error) 错误响应 | [Expense](#m-expense) 已确认流水 |
| [ExpenseEdit](#m-expenseedit) 修改流水 | [ExpenseInput](#m-expenseinput) 手动补记 | [ExpensePage](#m-expensepage) 消费流水分页 |
| [Finding](#m-finding) 整理条目 | [FindingPage](#m-findingpage) 分类条目分页 | [FixPoint](#m-fixpoint) 设备定位 |
| [GenerateDraft](#m-generatedraft) 生成整本手帐 | [GenerateImage](#m-generateimage) 生图请求 | [Group](#m-group) 景点分组 |
| [GroupCount](#m-groupcount) 分类计数 | [Groups](#m-groups) 素材分组统计 | [Home](#m-home) 工作台 |
| [Idea](#m-idea) 候选目的地 | [Ideas](#m-ideas) 推荐输入 | [ImageResult](#m-imageresult) 生图结果 |
| [Journal](#m-journal) 可恢复的作品 | [JournalAck](#m-journalack) 手帐保存回执 | [JournalInput](#m-journalinput) 新建手帐 |
| [JournalSave](#m-journalsave) 全量保存手帐 | [JournalSummary](#m-journalsummary) 手帐摘要 | [JournalSummaryPage](#m-journalsummarypage) 手帐分页 |
| [Ledger](#m-ledger) 实时统计 | [LiveInput](#m-liveinput) 实况媒体配对 | [Login](#m-login) 验证并登录 |
| [MapPreview](#m-mappreview) 透明路线预览 | [MapRender](#m-maprender) 路线预览输入 | [MapSave](#m-mapsave) 确认导入 |
| [MapSaved](#m-mapsaved) 导入回执 | [Material](#m-material) 素材摘要 | [MaterialDetail](#m-materialdetail) 素材及原件地址 |
| [MaterialPage](#m-materialpage) 素材分页 | [MaterialUpdate](#m-materialupdate) 纠正景点与打卡标签 | [Message](#m-message) 会话消息 |
| [MessageInput](#m-messageinput) 统一输入 | [MessagePage](#m-messagepage) 会话消息分页 | [ModeTime](#m-modetime) 方式估算 |
| [NavPreview](#m-navpreview) 导航预览 | [Navigate](#m-navigate) 导航起点与目标 | [Navigation](#m-navigation) 导航状态 |
| [Note](#m-note) 追加说明 | [OrganizeInput](#m-organizeinput) 发起整理 | [Organized](#m-organized) 五类整理摘要 |
| [OutputFile](#m-outputfile) 导出文件 | [PackageResult](#m-packageresult) 导出包结果 | [ParseIssue](#m-parseissue) 失败记录 |
| [Part](#m-part) 待传分片 | [PartReceipt](#m-partreceipt) 分片回执 | [Pending](#m-pending) 待确认操作 |
| [Plan](#m-plan) 当前完整方案 | [PlanInput](#m-planinput) 首次规划请求 | [Poi](#m-poi) 景点 |
| [PoiPage](#m-poipage) 景点分页 | [Point](#m-point) 地图坐标 | [Policies](#m-policies) 生效协议 |
| [PostCard](#m-postcard) 公开手帐卡片 | [PostCardPage](#m-postcardpage) 社区作品分页 | [Prefs](#m-prefs) 可修改的个人资料 |
| [PrefsWrite](#m-prefswrite) 修改资料和授权 | [PreviewRequest](#m-previewrequest) 生成预览条件 | [Profile](#m-profile) 个人中心 |
| [PublicBlock](#m-publicblock) 公开内容块 | [PublicPost](#m-publicpost) 完整公开手帐 | [Publication](#m-publication) 作品发布状态 |
| [Publish](#m-publish) 公开或撤回 | [React](#m-react) 设置互动状态 | [Record](#m-record) 原始记录 |
| [RecordPage](#m-recordpage) 记录分页 | [References](#m-references) 素材删除影响 | [Refresh](#m-refresh) 续期凭证 |
| [ReplanInput](#m-replaninput) 重排请求 | [Reply](#m-reply) 助手处理结果 | [Report](#m-report) 举报理由 |
| [Review](#m-review) 内容审核结果 | [RouteInput](#m-routeinput) 分段路线请求 | [Run](#m-run) 行内富文本片段 |
| [Sample](#m-sample) 轨迹采样 | [Samples](#m-samples) 批量采样上报 | [Segment](#m-segment) 两点间路线 |
| [SendCode](#m-sendcode) 验证码请求 | [Session](#m-session) 会话 | [ShareInput](#m-shareinput) 导出设置 |
| [Step](#m-step) 导航步骤 | [Stop](#m-stop) 行程节点 | [StopEdit](#m-stopedit) 调整后的节点 |
| [Style](#m-style) 可选风格 | [Styles](#m-styles) 风格列表 | [Summary](#m-summary) 分享预览 |
| [Task](#m-task) 异步任务详情 | [TaskAck](#m-taskack) 任务受理回执 | [TaskShort](#m-taskshort) 任务索引 |
| [TaskShortPage](#m-taskshortpage) 任务分页 | [Template](#m-template) 手帐排版模板 | [TemplateList](#m-templatelist) 可用模板 |
| [Ticket](#m-ticket) 直传凭证 | [Track](#m-track) 实际路线 | [TrackBuild](#m-trackbuild) 生成或重新生成实际路线 |
| [TrackEdit](#m-trackedit) 手动调整路线 | [Transform](#m-transform) 路线图片变换 | [Trip](#m-trip) 旅行档案 |
| [TripCard](#m-tripcard) 工作台卡片 | [TripDetail](#m-tripdetail) 旅行和当前方案 | [TripInput](#m-tripinput) 旅行需求 |
| [TripPage](#m-trippage) 旅行分页 | [TripStatus](#m-tripstatus) 旅行状态变更 | [UploadDone](#m-uploaddone) 完成上传并登记素材 |
| [UploadInput](#m-uploadinput) 申请或续传 | [UploadState](#m-uploadstate) 上传会话状态 |  |

<a id="m-accept"></a>
### Accept · 同意协议

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `termsVersion` | string | 是 | 否 | 用户协议版本 |
| `privacyVersion` | string | 是 | 否 | 隐私政策版本 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-block"></a>
### Block · 手帐内容块

五种文字块要求 runs。媒体块要求 materialId，路线块另要求 routeSource。

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `blockId` | string | 是 | 否 | 客户端生成，整本唯一，重排时保持 |
| `type` | string | 是 | 否 | 标题、正文、图片、视频、录音、行程、见闻、路线、消费、实况。`title` / `text` / `image` / `video` / `audio` / `itinerary` / `observation` / `route` / `expense` / `live_photo` |
| `runs` | 数组&lt;[Run](#m-run)&gt; | 条件 | 否 | title、text、itinerary、observation、expense 必填。至少 1 项 |
| `materialId` | string | 条件 | 否 | image、video、audio、route、live_photo 必填 |
| `caption` | string | 否 | 否 | 媒体说明或录音标题。1～120 字符 |
| `transform` | [Transform](#m-transform) | 否 | 否 | 路线图块专用，缺省原尺寸 |
| `sourceId` | string | 否 | 否 | 行程节点、已整理项或已确认账目 ID |
| `routeSource` | string | 条件 | 否 | route 必填，计划路线与实际轨迹分离。`planned` / `actual` |

<a id="m-budget"></a>
### Budget · 旅行预算

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `budgetMinor` | integer | 是 | 是 | null 表示未设置预算。≥ 0 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

<a id="m-categoryspend"></a>
### CategorySpend · 分类花费

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `category` | string | 是 | 否 | 类别。`transport` / `lodging` / `food` / `ticket` / `other` |
| `amountMinor` | integer | 是 | 否 | 金额，币种最小单位，CNY 为分。≥ 0 |

<a id="m-challenge"></a>
### Challenge · 验证请求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `challengeId` | string | 是 | 否 | 验证流水 ID |
| `expireAt` | Long | 是 | 否 | 到期时间 |
| `retryAfterSec` | integer | 是 | 否 | 允许再次申请前的等待秒数。≥ 1 |

<a id="m-choices"></a>
### Choices · 推荐结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `parsed` | [Ideas](#m-ideas) | 是 | 否 | 可修改的偏好 |
| `list` | 数组&lt;[Idea](#m-idea)&gt; | 是 | 否 | 至少两个候选。至少 2 项 |

<a id="m-choosetrip"></a>
### ChooseTrip · 切换当前旅行

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |

<a id="m-commanddecision"></a>
### CommandDecision · 确认或放弃操作

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `decision` | string | 是 | 否 | 用户选择。`confirm` / `cancel` |
| `supplement` | string | 否 | 否 | 只补充所缺字段，仍不明确时继续追问。1～500 字符 |

<a id="m-confirm"></a>
### Confirm · 确认操作

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-correctitem"></a>
### CorrectItem · 纠正整理结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `category` | string | 是 | 否 | 修改后的分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | string | 是 | 否 | 文字或指令。1～4000 字符 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |

<a id="m-day"></a>
### Day · 每日行程

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `day` | integer | 是 | 否 | 从 1 开始的连续日序。≥ 1 |
| `date` | 日期 | 是 | 是 | 未定日期为 null |
| `theme` | string | 是 | 否 | 当日主题 |
| `stops` | 数组&lt;[Stop](#m-stop)&gt; | 是 | 否 | 按到访顺序排列 |
| `segments` | 数组&lt;[Segment](#m-segment)&gt; | 是 | 否 | 第 i 段连接第 i 和 i+1 个节点，零或一个节点时传 [] |

<a id="m-dayedit"></a>
### DayEdit · 调整后的日程

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `day` | integer | 是 | 否 | 连续日序。≥ 1 |
| `theme` | string | 是 | 否 | 当日主题。1～80 字符 |
| `stops` | 数组&lt;[StopEdit](#m-stopedit)&gt; | 是 | 否 | 按目标顺序，允许某天为空 |

<a id="m-decideroute"></a>
### DecideRoute · 导航动作

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `action` | string | 是 | 否 | 修正、加点、忽略、切换交通、进入下一站、结束。`correct` / `add` / `ignore` / `switch` / `next` / `end` |
| `deviationId` | string | 条件 | 否 | correct、add、ignore 必传 |
| `poiId` | string | 条件 | 否 | add 必传 |
| `mode` | string | 条件 | 否 | switch 必传。`walk` / `drive` / `transit` / `cycle` |
| `decision` | string | 条件 | 否 | add 或涉及预订变动时必传。`confirmed` |
| `from` | [Point](#m-point) | 条件 | 否 | 重新算路时必传 |

<a id="m-detour"></a>
### Detour · 偏航详情

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `deviationId` | string | 是 | 否 | 偏航事件 ID |
| `distanceM` | integer | 是 | 否 | 偏离米数。≥ 0 |
| `nearest` | [Point](#m-point) | 是 | 否 | 原路线最近位置 |
| `lateSec` | integer | 是 | 否 | 预计迟到秒数。≥ 0 |
| `choices` | 数组&lt;[DetourPoi](#m-detourpoi)&gt; | 是 | 否 | 顺路建议，无时 [] |

<a id="m-detourpoi"></a>
### DetourPoi · 顺路建议

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `poi` | [Poi](#m-poi) | 是 | 否 | 候选景点 |
| `distanceM` | integer | 是 | 否 | 米。≥ 0 |
| `etaSec` | integer | 是 | 否 | 预计到达用时，秒。≥ 0 |
| `rating` | number | 是 | 是 | 评分，缺失时 null |
| `stayMin` | integer | 是 | 否 | 建议停留分钟。≥ 1 |

<a id="m-done"></a>
### Done · 操作回执

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `done` | boolean | 是 | 否 | 业务操作已提交 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |

<a id="m-draftresult"></a>
### DraftResult · 待确认手帐草稿

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `draftId` | string | 是 | 否 | 本次候选草稿 |
| `content` | [JournalInput](#m-journalinput) | 是 | 否 | 可供编辑器直接加载的块结构 |
| `expireAt` | Long | 是 | 否 | 到期时间 |
| `sourceBatchIds` | 数组&lt;string&gt; | 否 | 否 | 参与生成的已整理批次 |

<a id="m-edittrip"></a>
### EditTrip · 编辑规划前信息

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前旅行版本。≥ 1 |
| `requirements` | [TripInput](#m-tripinput) | 是 | 否 | 完整需求 |

<a id="m-erase"></a>
### Erase · 账号注销确认

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `challengeId` | string | 是 | 否 | 注销专用验证流水 |
| `code` | string | 是 | 否 | 注销验证码。1～10 字符 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-error"></a>
### Error · 错误响应

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `code` | integer | 是 | 否 | 业务错误码。≥ 1 |
| `message` | string | 是 | 否 | 可展示文案 |
| `data` | 对象 | 是 | 是 | 固定 null |
| `traceId` | string | 是 | 否 | 排查编号 |
| `timestamp` | Long | 是 | 否 | 服务端时间 |

<a id="m-expense"></a>
### Expense · 已确认流水

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `expenseId` | string | 是 | 否 | 流水 ID |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `amountMinor` | integer | 是 | 否 | 消费金额，必须大于零。≥ 1 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `category` | string | 是 | 否 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `note` | string | 是 | 否 | 备注，可空字符串。0～300 字符 |
| `splitMode` | string | 是 | 否 | 个人或均摊。`personal` / `equal` |
| `splitCount` | integer | 是 | 否 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `source` | string | 是 | 否 | 原始来源，编辑后保留。`assistant` / `manual` |
| `recordId` | string | 否 | 否 | 原始记录 ID |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-expenseedit"></a>
### ExpenseEdit · 修改流水

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `amountMinor` | integer | 是 | 否 | 消费金额，必须大于零。≥ 1 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `category` | string | 是 | 否 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `note` | string | 是 | 否 | 备注，可空字符串。0～300 字符 |
| `splitMode` | string | 是 | 否 | 个人或均摊。`personal` / `equal` |
| `splitCount` | integer | 是 | 否 | 个人填 1，均摊不超过同行人数。≥ 1 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

<a id="m-expenseinput"></a>
### ExpenseInput · 手动补记

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `amountMinor` | integer | 是 | 否 | 消费金额，必须大于零。≥ 1 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |
| `category` | string | 是 | 否 | 交通、住宿、餐饮、门票体验、其他。`transport` / `lodging` / `food` / `ticket` / `other` |
| `occurredAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `note` | string | 是 | 否 | 备注，可空字符串。0～300 字符 |
| `splitMode` | string | 是 | 否 | 个人或均摊。`personal` / `equal` |
| `splitCount` | integer | 是 | 否 | 个人填 1，均摊不超过同行人数。≥ 1 |

<a id="m-expensepage"></a>
### ExpensePage · 消费流水分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Expense](#m-expense)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-finding"></a>
### Finding · 整理条目

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `itemId` | string | 是 | 否 | 条目 ID |
| `recordId` | string | 是 | 否 | 原始记录 ID |
| `category` | string | 是 | 否 | 地点、见闻、录音、图片视频或消费。`places` / `observations` / `audio` / `visual` / `expenses` |
| `text` | string | 是 | 否 | 文字或指令。1～4000 字符 |
| `mediaIds` | 数组&lt;string&gt; | 是 | 否 | 同旅行的媒体 ID 数组。0～20 项 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `stopId` | string | 否 | 否 | 地点关联行程节点 |
| `expenseId` | string | 否 | 否 | 仅已确认的账目 ID |
| `pending` | [Pending](#m-pending) | 否 | 否 | 金额不明时返回待确认信息 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-findingpage"></a>
### FindingPage · 分类条目分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Finding](#m-finding)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-fixpoint"></a>
### FixPoint · 设备定位

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `point` | [Point](#m-point) | 是 | 否 | 已授权的当前坐标 |
| `sampledAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `accuracyM` | number | 是 | 否 | 定位精度，米 |

<a id="m-generatedraft"></a>
### GenerateDraft · 生成整本手帐

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `draftId` | string | 是 | 否 | 预览草稿 ID |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-generateimage"></a>
### GenerateImage · 生图请求

text_to_image 不传参考图，image_to_image 必须传一张已登记图片。

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `mode` | string | 是 | 否 | 文生图或图生图。`text_to_image` / `image_to_image` |
| `prompt` | string | 是 | 否 | 原始提示词，去掉首尾空白后不能为空。1～300 字符 |
| `styleId` | string | 是 | 否 | 来自风格列表 |
| `referenceMaterialId` | string | 条件 | 否 | 图生图必填一张本旅行图片，文生图必须省略 |
| `provider` | string | 否 | 否 | 候选服务别名，只启用实际配置的服务；默认由后端路由。`doubao` / `gemini` / `openai_image2` |

<a id="m-group"></a>
### Group · 景点分组

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `poiId` | string | 是 | 是 | 景点 ID，null 代表未归类 |
| `poiName` | string | 是 | 否 | 空 ID 显示未归类 |
| `count` | integer | 是 | 否 | 本组素材数。≥ 0 |

<a id="m-groupcount"></a>
### GroupCount · 分类计数

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `category` | string | 是 | 否 | 分类。`places` / `observations` / `audio` / `visual` / `expenses` |
| `count` | integer | 是 | 否 | 成功条目数。≥ 0 |

<a id="m-groups"></a>
### Groups · 素材分组统计

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `total` | integer | 是 | 否 | 全部匹配素材数。≥ 0 |
| `groups` | 数组&lt;[Group](#m-group)&gt; | 是 | 否 | 只返回非空组，未归类排末尾 |
| `pendingCount` | integer | 是 | 否 | 待整理数量。≥ 0 |
| `usedCount` | integer | 是 | 否 | 当前被已保存手帐引用的素材数，按素材去重。≥ 0 |
| `generatedCount` | integer | 是 | 否 | 至少参与过一次成功 AI 手帐生成的素材数，按素材去重。≥ 0 |

<a id="m-home"></a>
### Home · 工作台

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `currentTripId` | string | 是 | 是 | 无旅行时为 null |
| `current` | [TripCard](#m-tripcard) | 否 | 否 | 存在当前旅行时返回 |
| `recent` | 数组&lt;[TripCard](#m-tripcard)&gt; | 是 | 否 | 最近访问的历史旅行，完整列表走 4.2 |

<a id="m-idea"></a>
### Idea · 候选目的地

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `destination` | string | 是 | 否 | 目的地 |
| `match` | integer | 是 | 否 | 相对匹配参考分，不是概率。0～100 |
| `days` | integer | 是 | 否 | 建议天数。≥ 1 |
| `perPersonMinor` | integer | 是 | 否 | 预估人均预算，分。≥ 0 |
| `tags` | 数组&lt;string&gt; | 是 | 否 | 匹配标签 |
| `reason` | string | 是 | 否 | 推荐依据 |

<a id="m-ideas"></a>
### Ideas · 推荐输入

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `description` | string | 是 | 否 | 至少含时长、预算、偏好之一。1～500 字符 |
| `days` | integer | 否 | 否 | 用户修正的天数。1～30 |
| `budgetMinor` | integer | 否 | 否 | 用户预算，单位分。≥ 0 |
| `preferences` | 数组&lt;string&gt; | 否 | 否 | 用户修正后优先采用的标签 |
| `exclude` | 数组&lt;string&gt; | 否 | 否 | 换一批时排除已展示目的地 |

<a id="m-imageresult"></a>
### ImageResult · 生图结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `materialId` | string | 是 | 否 | 已持久化的图片素材 ID |
| `url` | URL | 是 | 否 | 短期可访问的生成图片地址 |
| `expireAt` | Long | 是 | 否 | 地址过期时间 |
| `provider` | string | 是 | 否 | 实际使用的服务别名。`doubao` / `gemini` / `openai_image2` |
| `styleId` | string | 是 | 否 | 生成时选用的风格 |

<a id="m-journal"></a>
### Journal · 可恢复的作品

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | integer | 是 | 否 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | 数组&lt;[Block](#m-block)&gt; | 是 | 否 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `template` | [Template](#m-template) | 是 | 否 | 已保存的排版模板快照 |
| `createdAt` | Long | 是 | 否 | 创建时间 |

<a id="m-journalack"></a>
### JournalAck · 手帐保存回执

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | integer | 是 | 否 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |

<a id="m-journalinput"></a>
### JournalInput · 新建手帐

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | 数组&lt;[Block](#m-block)&gt; | 是 | 否 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `draftId` | string | 否 | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | boolean | 否 | 否 | 以 AI 结果覆盖已有作品时必须为 true |

<a id="m-journalsave"></a>
### JournalSave · 全量保存手帐

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `blocks` | 数组&lt;[Block](#m-block)&gt; | 是 | 否 | 内容块全量数组，下标即显示顺序，空草稿传 [] |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `draftId` | string | 否 | 否 | 从 AI 草稿保存时提供，校验同旅行与有效期 |
| `confirmOverwrite` | boolean | 条件 | 否 | 以 AI 结果覆盖已有作品时必须为 true |

<a id="m-journalsummary"></a>
### JournalSummary · 手帐摘要

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `blockCount` | integer | 是 | 否 | 已保存块数。≥ 0 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |

<a id="m-journalsummarypage"></a>
### JournalSummaryPage · 手帐分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[JournalSummary](#m-journalsummary)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-ledger"></a>
### Ledger · 实时统计

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `totalMinor` | integer | 是 | 否 | 金额，币种最小单位，CNY 为分。≥ 0 |
| `perPersonMinor` | integer | 是 | 否 | 总花费除同行总人数，四舍五入至分。≥ 0 |
| `travelers` | integer | 是 | 否 | 同行人数。≥ 1 |
| `budget` | [Budget](#m-budget) | 是 | 否 | 预算与币种 |
| `budgetStatus` | string | 是 | 否 | 预算状态。`unset` / `within` / `over` |
| `categories` | 数组&lt;[CategorySpend](#m-categoryspend)&gt; | 是 | 否 | 各类金额，前端按总额画环图，0 元时展示空状态。5～5 项 |

<a id="m-liveinput"></a>
### LiveInput · 实况媒体配对

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `stillId` | string | 是 | 否 | 已上传的静态照片 ID |
| `motionId` | string | 是 | 否 | 已上传的配对视频 ID |
| `pairKey` | string | 是 | 否 | 同一设备素材配对标识 |

<a id="m-login"></a>
### Login · 验证并登录

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `challengeId` | string | 是 | 否 | 登录验证流水 ID |
| `code` | string | 是 | 否 | 短信验证码，示例无效。1～10 字符 |
| `consent` | [Accept](#m-accept) | 是 | 否 | 同意当前协议 |

<a id="m-mappreview"></a>
### MapPreview · 透明路线预览

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `previewId` | string | 是 | 否 | 预览 ID |
| `url` | URL | 是 | 否 | 临时预览地址 |
| `expireAt` | Long | 是 | 否 | 到期时间 |

<a id="m-maprender"></a>
### MapRender · 路线预览输入

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `source` | string | 是 | 否 | 来源。`planned` / `actual` |
| `sourceVersion` | integer | 是 | 否 | 计划或实际路线版本。≥ 1 |

<a id="m-mapsave"></a>
### MapSave · 确认导入

target=journal 必传 journalId 和 version。

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `previewId` | string | 是 | 否 | 预览 ID |
| `target` | string | 是 | 否 | 存入素材箱或插入手帐。`library` / `journal` |
| `journalId` | string | 条件 | 否 | 手帐 ID |
| `version` | integer | 条件 | 否 | 待修改资源的当前版本。≥ 1 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-mapsaved"></a>
### MapSaved · 导入回执

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `materialId` | string | 是 | 否 | 透明路线素材 ID |
| `journal` | [JournalAck](#m-journalack) | 否 | 否 | 插入手帐后回传版本 |
| `blockId` | string | 否 | 否 | 新增 route 块 ID |

<a id="m-material"></a>
### Material · 素材摘要

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `materialId` | string | 是 | 否 | 永久引用 ID |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `poiId` | string | 是 | 是 | 景点 ID，null 代表未归类 |
| `poiName` | string | 是 | 是 | 景点快照，未归类为 null |
| `tags` | 数组&lt;string&gt; | 是 | 否 | 用户打卡标签 |
| `type` | string | 是 | 否 | 素材种类。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `source` | string | 是 | 否 | 上传或生成。`upload` / `ai` / `route` |
| `size` | Long | 是 | 否 | 文件字节数。≥ 1 |
| `mimeType` | string | 是 | 否 | 核验后的 MIME 类型 |
| `width` | integer | 是 | 是 | 宽度 px，音频为 null。≥ 1 |
| `height` | integer | 是 | 是 | 高度 px，音频为 null。≥ 1 |
| `durationMs` | integer | 是 | 是 | 音视频时长毫秒，图片为 null。≥ 0 |
| `thumbnailUrl` | URL | 是 | 是 | 图片缩略图或视频首帧，缺失时为 null |
| `thumbnailExpireAt` | Long | 是 | 是 | 无缩略图为 null |
| `capturedAt` | Long | 是 | 是 | 拍摄或录音时间 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `createdAt` | Long | 是 | 否 | 创建时间 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `processing` | string | 是 | 否 | 素材整理状态。`pending` / `processing` / `organized` / `partial` |
| `usedInJournal` | boolean | 是 | 否 | 当前是否有已保存手帐引用该素材 |
| `motionMaterialId` | string | 否 | 否 | 实况照片配套视频 ID |
| `originTaskId` | string | 否 | 否 | 生成来源任务 |
| `usedInGeneration` | boolean | 是 | 否 | 是否参与过成功的 AI 手帐生成，手动插入不计 |

<a id="m-materialdetail"></a>
### MaterialDetail · 素材及原件地址

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `materialId` | string | 是 | 否 | 永久引用 ID |
| `tripId` | string | 是 | 是 | 所属旅行 ID |
| `poiId` | string | 是 | 是 | 景点 ID，null 代表未归类 |
| `poiName` | string | 是 | 是 | 景点快照，未归类为 null |
| `tags` | 数组&lt;string&gt; | 是 | 否 | 用户打卡标签 |
| `type` | string | 是 | 否 | 素材种类。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `source` | string | 是 | 否 | 上传或生成。`upload` / `ai` / `route` |
| `size` | Long | 是 | 否 | 文件字节数。≥ 1 |
| `mimeType` | string | 是 | 否 | 核验后的 MIME 类型 |
| `width` | integer | 是 | 是 | 宽度 px，音频为 null。≥ 1 |
| `height` | integer | 是 | 是 | 高度 px，音频为 null。≥ 1 |
| `durationMs` | integer | 是 | 是 | 音视频时长毫秒，图片为 null。≥ 0 |
| `thumbnailUrl` | URL | 是 | 是 | 图片缩略图或视频首帧，缺失时为 null |
| `thumbnailExpireAt` | Long | 是 | 是 | 无缩略图为 null |
| `capturedAt` | Long | 是 | 是 | 拍摄或录音时间 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `createdAt` | Long | 是 | 否 | 创建时间 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `url` | URL | 是 | 否 | 私有原件短期地址；实况照片为静态图 |
| `expireAt` | Long | 是 | 否 | 原件地址过期时间 |
| `waveform` | 数组&lt;number&gt; | 否 | 否 | 仅音频可选，归一化振幅序列。每项 0～1 |
| `processing` | string | 是 | 否 | 素材整理状态。`pending` / `processing` / `organized` / `partial` |
| `usedInJournal` | boolean | 是 | 否 | 当前是否有已保存手帐引用该素材 |
| `motionMaterialId` | string | 否 | 否 | 实况照片配套视频 ID |
| `originTaskId` | string | 否 | 否 | 生成来源任务 |
| `usedInGeneration` | boolean | 是 | 否 | 是否参与过成功的 AI 手帐生成，手动插入不计 |

<a id="m-materialpage"></a>
### MaterialPage · 素材分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Material](#m-material)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-materialupdate"></a>
### MaterialUpdate · 纠正景点与打卡标签

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `poiId` | string | 是 | 是 | 景点 ID，null 代表未归类 |
| `tags` | 数组&lt;string&gt; | 是 | 否 | 全量覆盖标签，[] 清空。0～10 项，每项 1～30 字符 |

<a id="m-message"></a>
### Message · 会话消息

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `messageId` | string | 是 | 否 | 消息 ID |
| `role` | string | 是 | 否 | 发送者。`user` / `assistant` |
| `text` | string | 是 | 否 | 正文或助手回执 |
| `mediaIds` | 数组&lt;string&gt; | 是 | 否 | 同旅行的媒体 ID 数组。0～20 项 |
| `recordId` | string | 是 | 是 | 关联原始记录，非记录类消息可空 |
| `createdAt` | Long | 是 | 否 | 创建时间 |
| `intent` | string | 否 | 否 | 助手消息回放时保留意图。`save` / `organize` / `expense` / `replan` / `navigate` / `generate` / `style` / `query` / `create_trip` / `recommend` / `clarify` |
| `taskId` | string | 否 | 否 | 从聊天历史恢复异步进度 |
| `targetId` | string | 否 | 否 | 结果资源 ID |
| `pending` | [Pending](#m-pending) | 否 | 否 | 仍有效的待确认请求 |

<a id="m-messageinput"></a>
### MessageInput · 统一输入

文本与非空媒体至少一项，也可同时传入。

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 开启旅行前传 null，仅限创建或推荐 |
| `clientMessageId` | string | 是 | 否 | 客户端稳定消息 ID |
| `text` | string | 条件 | 否 | 原始文字或指令。纯文本模式须去除首尾空格后非空。1～4000 字符 |
| `mediaIds` | 数组&lt;string&gt; | 条件 | 否 | 同旅行的媒体 ID 数组。0～20 项 |
| `recordedAt` | Long | 否 | 否 | 事件发生时间，Unix 秒 |
| `location` | [Point](#m-point) | 否 | 否 | 仅限已授权坐标 |
| `replyTo` | string | 否 | 否 | 补充信息时指向被追问的消息 |

<a id="m-messagepage"></a>
### MessagePage · 会话消息分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Message](#m-message)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-modetime"></a>
### ModeTime · 方式估算

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `durationSec` | integer | 是 | 是 | 不可用则 null。≥ 0 |

<a id="m-navpreview"></a>
### NavPreview · 导航预览

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `nextStop` | [Stop](#m-stop) | 是 | 否 | 下一站 |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `polyline` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | GCJ02 路线点序列。至少 2 项 |
| `distanceM` | integer | 是 | 否 | 剩余米数。≥ 0 |
| `durationSec` | integer | 是 | 否 | 预计剩余秒数。≥ 0 |
| `trafficLights` | integer | 是 | 是 | 红绿灯数。≥ 0 |
| `traffic` | string | 是 | 是 | 实时路况说明 |
| `steps` | 数组&lt;[Step](#m-step)&gt; | 是 | 否 | 步骤列表 |
| `alternatives` | 数组&lt;[ModeTime](#m-modetime)&gt; | 是 | 否 | 各方式预计时长 |
| `provider` | string | 是 | 否 | 地图服务来源。`amap` |

<a id="m-navigate"></a>
### Navigate · 导航起点与目标

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `from` | [Point](#m-point) | 是 | 否 | 当前位置或手动选定的起点 |
| `nextStopId` | string | 是 | 否 | 下一站节点 ID |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |

<a id="m-navigation"></a>
### Navigation · 导航状态

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `navId` | string | 是 | 否 | 导航会话 |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `planVersion` | integer | 是 | 否 | 规划版本。≥ 1 |
| `status` | string | 是 | 否 | 正常、偏航、修正中、结束。`active` / `deviated` / `correcting` / `ended` |
| `nextStop` | [Stop](#m-stop) | 是 | 否 | 下一站 |
| `mode` | string | 是 | 否 | 步行、驾车、公交、骑行。`walk` / `drive` / `transit` / `cycle` |
| `polyline` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | GCJ02 路线点序列。至少 2 项 |
| `distanceM` | integer | 是 | 否 | 剩余米数。≥ 0 |
| `durationSec` | integer | 是 | 否 | 预计剩余秒数。≥ 0 |
| `trafficLights` | integer | 是 | 是 | 红绿灯数。≥ 0 |
| `traffic` | string | 是 | 是 | 实时路况说明 |
| `steps` | 数组&lt;[Step](#m-step)&gt; | 是 | 否 | 步骤列表 |
| `alternatives` | 数组&lt;[ModeTime](#m-modetime)&gt; | 是 | 否 | 各方式预计时长 |
| `provider` | string | 是 | 否 | 地图服务来源。`amap` |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-note"></a>
### Note · 追加说明

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `note` | string | 是 | 否 | 补充原始信息。1～500 字符 |

<a id="m-organizeinput"></a>
### OrganizeInput · 发起整理

date 范围提供 date，records 范围提供非空 recordIds。

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `commandMessageId` | string | 是 | 否 | 包含用户明确整理要求的消息 ID |
| `scope` | string | 是 | 否 | 处理范围。`trip` / `date` / `records` |
| `recordIds` | 数组&lt;string&gt; | 条件 | 否 | records 时必填。至少 1 项 |
| `date` | 日期 | 条件 | 否 | date 时必填，按旅行当地时间解释 |
| `retryBatchId` | string | 否 | 否 | 部分失败重试时带入旧批次，必须重新明确指令，只选失败记录 |

<a id="m-organized"></a>
### Organized · 五类整理摘要

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `batchId` | string | 是 | 否 | 整理批次 |
| `status` | string | 是 | 否 | 全成功或部分失败。`complete` / `partial` |
| `groups` | 数组&lt;[GroupCount](#m-groupcount)&gt; | 是 | 否 | 五类全部返回，无条目填 0。5～5 项 |
| `failures` | 数组&lt;[ParseIssue](#m-parseissue)&gt; | 是 | 否 | 失败项 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-outputfile"></a>
### OutputFile · 导出文件

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `name` | string | 是 | 否 | 文件名 |
| `mimeType` | string | 是 | 否 | 内容类型 |
| `size` | Long | 是 | 否 | 字节。≥ 1 |
| `url` | URL | 是 | 否 | 私有下载链接 |
| `expireAt` | Long | 是 | 否 | 到期时间 |

<a id="m-packageresult"></a>
### PackageResult · 导出包结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `format` | string | 是 | 否 | 实际格式。`long_image` / `pdf` / `xiaohongshu` / `archive` / `account` |
| `summary` | string | 是 | 否 | 可复制摘要 |
| `files` | 数组&lt;[OutputFile](#m-outputfile)&gt; | 是 | 否 | 按顺序发送，含按需附加的 ZIP。至少 1 项 |

<a id="m-parseissue"></a>
### ParseIssue · 失败记录

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `recordId` | string | 是 | 否 | 原始记录 ID |
| `errorCode` | integer | 是 | 否 | 错误码 |
| `reason` | string | 是 | 否 | 失败原因 |

<a id="m-part"></a>
### Part · 待传分片

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `partNumber` | integer | 是 | 否 | 从 1 开始。≥ 1 |
| `offset` | integer | 是 | 否 | 文件起始偏移，字节。≥ 0 |
| `size` | Long | 是 | 否 | 本片长度，字节。≥ 1 |
| `putUrl` | URL | 是 | 否 | 仅允许向该地址 PUT 本片二进制 |
| `headers` | 对象 | 是 | 否 | 只附带签名指定的头，不附应用 Token。键值类型 string |

<a id="m-partreceipt"></a>
### PartReceipt · 分片回执

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `partNumber` | integer | 是 | 否 | 已上传分片编号。≥ 1 |
| `etag` | string | 是 | 否 | 上传响应的 ETag，按原值回传 |

<a id="m-pending"></a>
### Pending · 待确认操作

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `commandId` | string | 是 | 否 | 待确认操作 ID |
| `summary` | string | 是 | 否 | 展示具体影响 |
| `missingFields` | 数组&lt;string&gt; | 是 | 否 | 只追问缺失项 |
| `expireAt` | Long | 是 | 否 | 到期时间 |

<a id="m-plan"></a>
### Plan · 当前完整方案

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `planId` | string | 是 | 否 | 同一旅行的方案 ID，重排后沿用 |
| `planVersion` | integer | 是 | 否 | 每次成功生成或重排加 1。≥ 1 |
| `mode` | string | 是 | 否 | 本次规划使用的交通方式。`walk` / `drive` |
| `days` | 数组&lt;[Day](#m-day)&gt; | 是 | 否 | 长度等于旅行天数。1～30 项 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |

<a id="m-planinput"></a>
### PlanInput · 首次规划请求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `mode` | string | 是 | 否 | 交通方式。`walk` / `drive` |

<a id="m-poi"></a>
### Poi · 景点

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `poiId` | string | 是 | 否 | 项目内稳定 ID，非行程节点 ID |
| `name` | string | 是 | 否 | 展示名称 |
| `city` | string | 是 | 否 | 城市 |
| `address` | string | 是 | 是 | 详细地址，可空 |
| `coordinateSystem` | string | 是 | 否 | 所有地图点均用此坐标系。`GCJ02` |
| `location` | [Point](#m-point) | 是 | 否 | 地图定位 |
| `distanceM` | integer | 否 | 否 | 仅周边查询返回，到中心的直线距离，米。≥ 0 |

<a id="m-poipage"></a>
### PoiPage · 景点分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Poi](#m-poi)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-point"></a>
### Point · 地图坐标

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `lng` | number | 是 | 否 | 经度。-180～180 |
| `lat` | number | 是 | 否 | 纬度。-90～90 |

<a id="m-policies"></a>
### Policies · 生效协议

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `termsVersion` | string | 是 | 否 | 用户协议版本 |
| `privacyVersion` | string | 是 | 否 | 隐私政策版本 |
| `termsUrl` | URL | 是 | 否 | 协议正文 |
| `privacyUrl` | URL | 是 | 否 | 隐私政策正文 |

<a id="m-postcard"></a>
### PostCard · 公开手帐卡片

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `postId` | string | 是 | 否 | 公开作品 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `cover` | URL | 是 | 否 | 公开封面 |
| `author` | string | 是 | 否 | 公开昵称 |
| `pageCount` | integer | 是 | 否 | 发布快照按导出排版计算的展示页数。≥ 1 |
| `publishedAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `visibility` | string | 是 | 否 | 公开标记。`public` |
| `likes` | integer | 是 | 否 | 点赞总数。≥ 0 |
| `favorites` | integer | 是 | 否 | 收藏总数。≥ 0 |
| `liked` | boolean | 是 | 否 | 我是否点赞 |
| `favorited` | boolean | 是 | 否 | 我是否收藏 |

<a id="m-postcardpage"></a>
### PostCardPage · 社区作品分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[PostCard](#m-postcard)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-prefs"></a>
### Prefs · 可修改的个人资料

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `nickname` | string | 是 | 否 | 昵称。1～40 字符 |
| `avatarMaterialId` | string | 是 | 是 | 本人授权图片，null 为默认头像 |
| `cloudSync` | boolean | 是 | 否 | 只保存本地草稿同步偏好；不触发跨设备同步 |
| `trackConsent` | boolean | 是 | 否 | 是否允许本次授权范围内采集位置 |
| `cameraConsent` | boolean | 否 | 否 | 相机授权记录，实际以设备为准 |
| `microphoneConsent` | boolean | 否 | 否 | 麦克风授权记录 |
| `albumConsent` | boolean | 否 | 否 | 系统相册授权记录 |

<a id="m-prefswrite"></a>
### PrefsWrite · 修改资料和授权

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `profile` | [Prefs](#m-prefs) | 是 | 否 | 整份资料，无需提交系统权限状态 |

<a id="m-previewrequest"></a>
### PreviewRequest · 生成预览条件

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `batchId` | string | 是 | 否 | 成功整理批次 |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `instruction` | string | 否 | 否 | 0～300 字，可留空。0～300 字符 |
| `includeExpenses` | boolean | 是 | 否 | 仅纳入已确认的有效账目 |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `otherBatchIds` | 数组&lt;string&gt; | 否 | 否 | 合并多次整理的更多同旅行批次，预览时冻结各自版本 |

<a id="m-profile"></a>
### Profile · 个人中心

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `accountId` | string | 是 | 否 | 账号 ID |
| `profile` | [Prefs](#m-prefs) | 是 | 否 | 资料和授权偏好 |
| `replyStyle` | string | 是 | 否 | 暖心陪伴、理性节约、简洁客观。`warm` / `frugal` / `concise` |
| `currentTripId` | string | 是 | 是 | 当前旅行，可空 |
| `acceptedAt` | Long | 是 | 否 | 最后一次确认生效协议的服务端时间，Unix 秒 |
| `termsVersion` | string | 是 | 否 | 用户协议版本 |
| `privacyVersion` | string | 是 | 否 | 隐私政策版本 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-publicblock"></a>
### PublicBlock · 公开内容块

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `type` | string | 是 | 否 | 与手帐块类型对应。`title` / `text` / `image` / `video` / `audio` / `itinerary` / `observation` / `route` / `expense` / `live_photo` |
| `runs` | 数组&lt;[Run](#m-run)&gt; | 否 | 否 | 展示文字 |
| `caption` | string | 否 | 否 | 说明 |
| `previewUrl` | URL | 否 | 否 | 公开衍生媒体短期地址 |
| `posterUrl` | URL | 否 | 否 | 视频首帧或实况封面 |
| `durationMs` | integer | 否 | 否 | 音视频时长。≥ 0 |
| `waveform` | 数组&lt;number&gt; | 否 | 否 | 音频波形 |
| `transform` | [Transform](#m-transform) | 否 | 否 | 图块位置 |

<a id="m-publicpost"></a>
### PublicPost · 完整公开手帐

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `postId` | string | 是 | 否 | 公开作品 ID |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `cover` | URL | 是 | 否 | 公开封面 |
| `author` | string | 是 | 否 | 公开昵称 |
| `pageCount` | integer | 是 | 否 | 发布快照按导出排版计算的展示页数。≥ 1 |
| `publishedAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `visibility` | string | 是 | 否 | 公开标记。`public` |
| `likes` | integer | 是 | 否 | 点赞总数。≥ 0 |
| `favorites` | integer | 是 | 否 | 收藏总数。≥ 0 |
| `liked` | boolean | 是 | 否 | 我是否点赞 |
| `favorited` | boolean | 是 | 否 | 我是否收藏 |
| `template` | [Template](#m-template) | 是 | 否 | 公开排版快照 |
| `blocks` | 数组&lt;[PublicBlock](#m-publicblock)&gt; | 是 | 否 | 按顺序展示完整内容。至少 1 项 |
| `shareUrl` | URL | 是 | 否 | 仅指向当前公开详情 |
| `expireAt` | Long | 是 | 否 | 到期时间 |

<a id="m-publication"></a>
### Publication · 作品发布状态

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `postId` | string | 是 | 是 | 未公开过可空 |
| `status` | string | 是 | 否 | 审核中、已公开、驳回、私有。`reviewing` / `published` / `rejected` / `private` |
| `reason` | string | 否 | 否 | 驳回原因 |

<a id="m-publish"></a>
### Publish · 公开或撤回

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `visibility` | string | 是 | 否 | 公开或转私密。`public` / `private` |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-react"></a>
### React · 设置互动状态

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `liked` | boolean | 是 | 否 | 目标点赞状态 |
| `favorited` | boolean | 是 | 否 | 目标收藏状态 |

<a id="m-record"></a>
### Record · 原始记录

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `recordId` | string | 是 | 否 | 原始记录 ID |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `text` | string | 是 | 否 | 原始文字，仅媒体消息可为空字符串。0～4000 字符 |
| `mediaIds` | 数组&lt;string&gt; | 是 | 否 | 同旅行的媒体 ID 数组。0～20 项 |
| `recordedAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `status` | string | 是 | 否 | 待整理、处理中、已整理、部分失败、已入账。`pending` / `processing` / `organized` / `partial` / `booked` |
| `notes` | 数组&lt;string&gt; | 是 | 否 | 用户补充，不修改原文 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `messageId` | string | 否 | 否 | 原消息 ID |
| `location` | [Point](#m-point) | 否 | 否 | 用户明确附加的位置 |

<a id="m-recordpage"></a>
### RecordPage · 记录分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Record](#m-record)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-references"></a>
### References · 素材删除影响

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalIds` | 数组&lt;string&gt; | 是 | 否 | 引用作品 |
| `recordIds` | 数组&lt;string&gt; | 是 | 否 | 引用消息 |
| `postIds` | 数组&lt;string&gt; | 是 | 否 | 涉及公开快照 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-refresh"></a>
### Refresh · 续期凭证

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `refreshToken` | string | 是 | 否 | 当前刷新令牌 |

<a id="m-replaninput"></a>
### ReplanInput · 重排请求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 当前旅行 version。≥ 1 |
| `planVersion` | integer | 是 | 否 | 当前方案版本。≥ 1 |
| `mode` | string | 是 | 否 | 新的交通方式。`walk` / `drive` |
| `requirements` | [TripInput](#m-tripinput) | 否 | 否 | 改变偏好、日期、人数或天数时传整份需求，目的地不可改 |
| `schedule` | 数组&lt;[DayEdit](#m-dayedit)&gt; | 否 | 否 | 手动调整时传全部天，遗漏节点即删除。1～30 项 |

<a id="m-reply"></a>
### Reply · 助手处理结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `intent` | string | 是 | 否 | 识别的意图。`save` / `organize` / `expense` / `replan` / `navigate` / `generate` / `style` / `query` / `create_trip` / `recommend` / `clarify` |
| `message` | [Message](#m-message) | 是 | 否 | 服务端回执 |
| `replyStyle` | string | 是 | 否 | 暖心陪伴、理性节约、简洁客观。`warm` / `frugal` / `concise` |
| `pending` | [Pending](#m-pending) | 否 | 否 | 信息不全或操作需确认时返回 |
| `task` | [TaskAck](#m-taskack) | 否 | 否 | 已受理的异步任务 |
| `target` | string | 否 | 否 | 前端跳转目标。`home` / `materials` / `ledger` / `plan` / `navigation` / `journal` / `organization` / `recommendations` |
| `targetId` | string | 否 | 否 | 目标资源 ID，与 target 配套 |
| `recommendations` | [Choices](#m-choices) | 否 | 否 | 推荐目的地时返回 |
| `inputMessageId` | string | 是 | 否 | 本次已持久化的用户消息 ID，指令整理时作为 commandMessageId |
| `recordState` | string | 否 | 否 | 本次原始记录的状态。`pending` / `processing` / `organized` / `partial` / `booked` |

<a id="m-report"></a>
### Report · 举报理由

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `reason` | string | 是 | 否 | 具体原因。1～300 字符 |

<a id="m-review"></a>
### Review · 内容审核结果

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `result` | string | 是 | 否 | 通过、拒绝、下架。`approve` / `reject` / `hide` |
| `reason` | string | 条件 | 否 | 拒绝或下架时必填。1～300 字符 |
| `journalVersion` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |

<a id="m-routeinput"></a>
### RouteInput · 分段路线请求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `fromPoiId` | string | 是 | 否 | 起点 |
| `toPoiId` | string | 是 | 否 | 终点，与起点不同 |
| `mode` | string | 是 | 否 | 交通方式。`walk` / `drive` |

<a id="m-run"></a>
### Run · 行内富文本片段

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `text` | string | 是 | 否 | 纯文本，不接受 HTML。1～2000 字符 |
| `bold` | boolean | 否 | 否 | 加粗。默认 `false` |
| `italic` | boolean | 否 | 否 | 斜体。默认 `false` |
| `color` | string | 否 | 否 | 覆盖模板文字色。`^#[0-9A-Fa-f]{6}$` |

<a id="m-sample"></a>
### Sample · 轨迹采样

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `sampleId` | string | 是 | 否 | 端侧稳定采样编号 |
| `point` | [Point](#m-point) | 是 | 否 | GCJ02 采样点 |
| `sampledAt` | Long | 是 | 否 | 事件发生时间，Unix 秒 |
| `source` | string | 是 | 否 | 数据来源。`gps` / `navigation` / `checkin` / `manual` |
| `staySec` | integer | 是 | 否 | 停留秒数。≥ 0 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `added` | boolean | 否 | 否 | 临时新增点 |
| `navId` | string | 否 | 否 | 来源为导航时绑定会话 |

<a id="m-samples"></a>
### Samples · 批量采样上报

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `samples` | 数组&lt;[Sample](#m-sample)&gt; | 是 | 否 | 按时间升序，按账号、旅行与 sampleId 去重。1～500 项 |

<a id="m-segment"></a>
### Segment · 两点间路线

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `fromPoiId` | string | 是 | 否 | 起点景点 ID |
| `toPoiId` | string | 是 | 否 | 终点景点 ID |
| `mode` | string | 是 | 否 | 步行或驾车。`walk` / `drive` |
| `distanceM` | integer | 是 | 否 | 路线长度，米。≥ 0 |
| `durationSec` | integer | 是 | 否 | 预计通行时长，秒。≥ 0 |
| `coordinateSystem` | string | 是 | 否 | 折线坐标系。`GCJ02` |
| `polyline` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | 从起点到终点依序绘制。至少 2 项 |

<a id="m-sendcode"></a>
### SendCode · 验证码请求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `phone` | string | 是 | 否 | 带国家码的手机号，示例不可用。1～20 字符 |
| `purpose` | string | 是 | 否 | 使用目的。`login` / `delete_account` |

<a id="m-session"></a>
### Session · 会话

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `accountId` | string | 是 | 否 | 账号 ID |
| `role` | string | 是 | 否 | 账号类型。`user` / `guest` |
| `accessToken` | string | 是 | 否 | 业务访问令牌，仅示例 |
| `expireAt` | Long | 是 | 否 | 到期时间 |
| `refreshToken` | string | 是 | 是 | 正式用户续期凭证，游客为 null |
| `isNew` | boolean | 是 | 否 | 是否首次注册 |
| `refreshExpireAt` | Long | 否 | 是 | 正式账号刷新令牌过期时间，游客可省略 |

<a id="m-shareinput"></a>
### ShareInput · 导出设置

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `journalId` | string | 是 | 否 | 手帐 ID |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `format` | string | 是 | 否 | 长图、PDF、小红书图文、完整档案。`long_image` / `pdf` / `xiaohongshu` / `archive` |
| `includeArchive` | boolean | 是 | 否 | 是否另附音视频档案包 |

<a id="m-step"></a>
### Step · 导航步骤

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `instruction` | string | 是 | 否 | 道路或换乘提示 |
| `distanceM` | integer | 是 | 否 | 米。≥ 0 |
| `durationSec` | integer | 是 | 否 | 秒。≥ 0 |

<a id="m-stop"></a>
### Stop · 行程节点

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `stopId` | string | 是 | 否 | 单次到访 ID，重复到访同一景点也须不同 |
| `poi` | [Poi](#m-poi) | 是 | 否 | 景点快照 |
| `activity` | string | 是 | 否 | 活动说明 |
| `stayMin` | integer | 是 | 否 | 建议停留分钟数。≥ 1 |

<a id="m-stopedit"></a>
### StopEdit · 调整后的节点

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `stopId` | string | 否 | 否 | 原节点保留 ID，新增节点省略 |
| `poiId` | string | 是 | 否 | 已选景点，替换景点时按新增处理 |
| `activity` | string | 是 | 否 | 活动说明。1～120 字符 |
| `stayMin` | integer | 是 | 否 | 停留分钟数。1～1440 |

<a id="m-style"></a>
### Style · 可选风格

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `styleId` | string | 是 | 否 | 样式标识 |
| `name` | string | 是 | 否 | 样式名称 |
| `examplePrompt` | string | 是 | 否 | 给用户的可修改示例 |
| `modes` | 数组&lt;string&gt; | 是 | 否 | 该风格允许的输入模式。至少 1 项，每项 `text_to_image` / `image_to_image` |

<a id="m-styles"></a>
### Styles · 风格列表

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Style](#m-style)&gt; | 是 | 否 | 只列出当前可用项 |

<a id="m-summary"></a>
### Summary · 分享预览

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `title` | string | 是 | 否 | 手帐名称。1～60 字符 |
| `summary` | string | 是 | 否 | 可直接复制的文字摘要 |
| `imageCount` | integer | 是 | 否 | 图片数量。≥ 0 |
| `videoCount` | integer | 是 | 否 | 视频数量。≥ 0 |
| `audioCount` | integer | 是 | 否 | 录音数量。≥ 0 |
| `warning` | string | 是 | 否 | 静态导出差异提示 |

<a id="m-task"></a>
### Task · 异步任务详情

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `taskId` | string | 是 | 否 | 任务 ID |
| `tripId` | string | 是 | 是 | 个人数据导出时为 null，其余任务必为当前旅行 |
| `taskType` | string | 是 | 否 | 结果分支。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | string | 是 | 否 | queued 排队、running 处理中、succeeded 成功、failed 失败、timeout 超时、cancelled 已取消。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `progress` | integer | 是 | 否 | 百分比，只有成功为 100。0～100 |
| `errorCode` | integer | 是 | 是 | 失败、超时或取消时为对应业务码，其他为 null |
| `errorMessage` | string | 是 | 是 | 可展示的错误提示，正常为 null |
| `retryAfterSec` | integer | 是 | 是 | 限流后的建议等待秒数，否则为 null。≥ 0 |
| `result` | 对象 | 是 | 是 | 非成功一律 null，成功只含下方对应分支 |
| `createdAt` | Long | 是 | 否 | 创建时间 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `processed` | integer | 条件 | 否 | 整理任务必返，已处理记录数，包含已尝试的失败项。≥ 0 |
| `total` | integer | 条件 | 否 | 整理任务必返，锁定的记录总数。≥ 0 |
| `etaSec` | integer | 条件 | 是 | 整理任务必返，预计剩余秒数，未知为 null。≥ 0 |
| `retryOf` | string | 否 | 否 | 如由重试产生则关联原任务 |

| result 字段 | 结果结构 |
| --- | --- |
| `planResult` | [TripDetail](#m-tripdetail) |
| `imageResult` | [ImageResult](#m-imageresult) |
| `organizeResult` | [Organized](#m-organized) |
| `journalResult` | [DraftResult](#m-draftresult) |
| `trackResult` | [Track](#m-track) |
| `packageResult` | [PackageResult](#m-packageresult) |
| `account_exportResult` | [PackageResult](#m-packageresult) |

<a id="m-taskack"></a>
### TaskAck · 任务受理回执

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `taskId` | string | 是 | 否 | 用于查询或取消 |
| `taskType` | string | 是 | 否 | 标记结果类型。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | string | 是 | 否 | 首次受理为 queued。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |

<a id="m-taskshort"></a>
### TaskShort · 任务索引

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `taskId` | string | 是 | 否 | 任务 ID |
| `taskType` | string | 是 | 否 | 任务类型。`plan` / `replan` / `image` / `organize` / `journal` / `track` / `package` / `account_export` |
| `status` | string | 是 | 否 | 当前状态。`queued` / `running` / `succeeded` / `failed` / `timeout` / `cancelled` |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `sourceId` | string | 否 | 否 | 来源消息或草稿 ID |

<a id="m-taskshortpage"></a>
### TaskShortPage · 任务分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[TaskShort](#m-taskshort)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-template"></a>
### Template · 手帐排版模板

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `templateId` | string | 是 | 否 | 模板标识 |
| `templateVersion` | integer | 是 | 否 | 模板版本，与模板 ID 一起保存。≥ 1 |
| `name` | string | 是 | 否 | 展示名称 |
| `background` | string | 是 | 否 | 背景色。`^#[0-9A-Fa-f]{6}$` |
| `titleSize` | integer | 是 | 否 | 标题字号，逻辑 px。≥ 1 |
| `textSize` | integer | 是 | 否 | 正文字号，逻辑 px。≥ 1 |
| `textColor` | string | 是 | 否 | 默认文字色。`^#[0-9A-Fa-f]{6}$` |
| `gap` | integer | 是 | 否 | 块间距，逻辑 px。≥ 0 |
| `padding` | integer | 是 | 否 | 内容边距，逻辑 px。≥ 0 |

<a id="m-templatelist"></a>
### TemplateList · 可用模板

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Template](#m-template)&gt; | 是 | 否 | 当前可用模板版本 |

<a id="m-ticket"></a>
### Ticket · 直传凭证

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `uploadId` | string | 是 | 否 | 上传会话，绑定当前账号和旅行 |
| `key` | string | 是 | 否 | 服务端生成的对象键 |
| `mode` | string | 是 | 否 | 单文件也统一表示为一片。`single` / `multipart` |
| `expire` | Long | 是 | 否 | 上传地址失效时间 |
| `maxSize` | Long | 是 | 否 | 本类型允许的最大总字节数。≥ 1 |
| `parts` | 数组&lt;[Part](#m-part)&gt; | 是 | 否 | 仅含未上传的分片 |
| `completed` | 数组&lt;[PartReceipt](#m-partreceipt)&gt; | 是 | 否 | 服务端确认的已上传分片 |

<a id="m-track"></a>
### Track · 实际路线

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `trackId` | string | 是 | 否 | 轨迹 ID |
| `distanceM` | integer | 是 | 否 | 实际路线估算长度，米。≥ 0 |
| `stopCount` | integer | 是 | 否 | 停留点数量。≥ 0 |
| `addedCount` | integer | 是 | 否 | 临时新增点数量。≥ 0 |
| `points` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | 顺序点列。至少 2 项 |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |

<a id="m-trackbuild"></a>
### TrackBuild · 生成或重新生成实际路线

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `baseVersion` | integer | 是 | 否 | 首次为 0，重新生成必须提供当前版本。≥ 0 |
| `decision` | string | 是 | 否 | 用户已明确确认。`confirmed` |

<a id="m-trackedit"></a>
### TrackEdit · 手动调整路线

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `points` | 数组&lt;[Point](#m-point)&gt; | 是 | 否 | 按移动顺序提交，保留未经修改的原始采样。至少 2 项 |

<a id="m-transform"></a>
### Transform · 路线图片变换

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `x` | number | 是 | 否 | 相对块左上角水平位移，逻辑 px |
| `y` | number | 是 | 否 | 垂直位移，逻辑 px |
| `scale` | number | 是 | 否 | 等比缩放。0.1～10 |
| `rotation` | number | 是 | 否 | 顺时针角度。-360～360 |

<a id="m-trip"></a>
### Trip · 旅行档案

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 否 | 所属旅行 ID |
| `destination` | string | 是 | 否 | 目的地城市或地区。1～80 字符 |
| `startDate` | 日期 | 是 | 是 | 当地出发日期，未定可省略或传 null |
| `days` | integer | 是 | 否 | 行程天数。1～30 |
| `preferences` | 数组&lt;string&gt; | 是 | 否 | 偏好标签，默认空数组。0～10 项，每项 1～30 字符 |
| `travelers` | integer | 是 | 否 | 同行总人数，含本人。默认 `1`，1～99 |
| `endDate` | 日期 | 是 | 是 | 出发日加天数减一，日期未定时为 null |
| `version` | integer | 是 | 否 | 当前版本，从 1 起算。≥ 1 |
| `planVersion` | integer | 是 | 否 | 尚无方案为 0。≥ 0 |
| `createdAt` | Long | 是 | 否 | 创建时间 |
| `updatedAt` | Long | 是 | 否 | 最后更新时间 |
| `status` | string | 是 | 否 | 草稿、进行中、已结束、已成册或已归档。创建时 draft。。`draft` / `active` / `ended` / `journaled` / `archived` |
| `activeTaskId` | string | 否 | 是 | 正在运行的规划任务 ID，无则 null |
| `materialCount` | integer | 是 | 否 | 历史卡片素材数量。≥ 0 |
| `journalCount` | integer | 是 | 否 | 历史卡片手帐数量。≥ 0 |

<a id="m-tripcard"></a>
### TripCard · 工作台卡片

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `trip` | [Trip](#m-trip) | 是 | 否 | 旅行概要 |
| `materialCount` | integer | 是 | 否 | 素材总量。≥ 0 |
| `journalCount` | integer | 是 | 否 | 手帐数。≥ 0 |
| `spentMinor` | integer | 是 | 否 | 金额，币种最小单位，CNY 为分。≥ 0 |
| `currency` | string | 是 | 否 | 三位币种代码，本稿默认 CNY。`^[A-Z]{3}$` |

<a id="m-tripdetail"></a>
### TripDetail · 旅行和当前方案

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `trip` | [Trip](#m-trip) | 是 | 否 | 成功写入方案后旅行版本同步加 1 |
| `plan` | [Plan](#m-plan) | 否 | 否 | 尚未生成时省略，有方案时必返 |

<a id="m-tripinput"></a>
### TripInput · 旅行需求

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `destination` | string | 是 | 否 | 目的地城市或地区。1～80 字符 |
| `startDate` | 日期 | 否 | 是 | 当地出发日期，未定可省略或传 null |
| `days` | integer | 是 | 否 | 行程天数。1～30 |
| `preferences` | 数组&lt;string&gt; | 否 | 否 | 偏好标签，默认空数组。0～10 项，每项 1～30 字符 |
| `travelers` | integer | 否 | 否 | 含本人。已有流水时不得缩减至小于有效流水的最大分摊人数。默认 `1`，1～99 |

<a id="m-trippage"></a>
### TripPage · 旅行分页

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `list` | 数组&lt;[Trip](#m-trip)&gt; | 是 | 否 | 本页记录 |
| `total` | integer | 是 | 否 | 匹配总数。≥ 0 |
| `pageNum` | integer | 是 | 否 | 当前页。≥ 1 |
| `pageSize` | integer | 是 | 否 | 每页条数。1～50 |
| `pages` | integer | 是 | 否 | 总页数。≥ 0 |

<a id="m-tripstatus"></a>
### TripStatus · 旅行状态变更

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `version` | integer | 是 | 否 | 待修改资源的当前版本。≥ 1 |
| `status` | string | 是 | 否 | 目标状态。draft 仅在创建时赋值。`active` / `ended` / `journaled` / `archived` |

<a id="m-uploaddone"></a>
### UploadDone · 完成上传并登记素材

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 所属旅行 ID |
| `uploadId` | string | 是 | 否 | 上传会话，绑定当前账号和旅行 |
| `key` | string | 是 | 否 | 服务端生成的对象键 |
| `type` | string | 是 | 否 | 与申请一致。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `size` | Long | 是 | 否 | 总字节数。≥ 1 |
| `parts` | 数组&lt;[PartReceipt](#m-partreceipt)&gt; | 是 | 否 | 按编号升序回传全部分片回执。至少 1 项 |
| `poiId` | string | 否 | 是 | 景点 ID，null 代表未归类 |
| `tags` | 数组&lt;string&gt; | 否 | 否 | 打卡标签，默认 []。0～10 项，每项 1～30 字符 |
| `capturedAt` | Long | 否 | 是 | 拍摄或录音时间，未知留空 |

<a id="m-uploadinput"></a>
### UploadInput · 申请或续传

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `tripId` | string | 是 | 是 | 所属旅行 ID |
| `type` | string | 是 | 否 | 媒体类型。`image` / `video` / `audio` / `live_photo` / `live_photo` |
| `ext` | string | 是 | 否 | 小写后缀，不带点。`jpg` / `jpeg` / `png` / `webp` / `mp4` / `mov` / `m4a` / `mp3` / `wav` / `heic` |
| `mimeType` | string | 是 | 否 | 应与文件实际类型匹配 |
| `size` | Long | 是 | 否 | 原始文件总字节数。≥ 1 |
| `uploadId` | string | 否 | 否 | 续传或续签时带原会话 ID，首次省略 |
| `purpose` | string | 否 | 否 | 主动存素材、助手附件或头像。附件先进入暂存区。。`library` / `attachment` / `avatar`，默认 `library` |

<a id="m-uploadstate"></a>
### UploadState · 上传会话状态

| 字段 | 类型 | 必传/必返 | 可空 | 含义与约束 |
| --- | --- | --- | --- | --- |
| `uploadId` | string | 是 | 否 | 上传会话，绑定当前账号和旅行 |
| `status` | string | 是 | 否 | 上传中、待登记、已登记、已到期。`uploading` / `uploaded` / `registered` / `expired` |
| `completed` | 数组&lt;[PartReceipt](#m-partreceipt)&gt; | 是 | 否 | 已完成分片 |
| `materialId` | string | 是 | 是 | 登记完成后可用 |

<a id="tests"></a>
## 开发自测与验收

| 用例 | 测试步骤 | 通过条件 |
| --- | --- | --- |
| A-01 | 新建空账号，游客和正式用户分别调用 15.1 | 正式用户无旅行为空态，游客提示登录。 |
| A-02 | 4.1 使用同键发送两次，再换内容保留原键 | 只创建一条旅行，变更内容返回 10004。 |
| A-03 | 同时提交两个相同版本的 12.3 保存请求，使用不同操作键 | 一次成功，另一次 70002；草稿仍可恢复。 |
| A-04 | 连续发送同一 clientMessageId，再切换旅行 | 原始记录仅一份；旧会话不能出现在新旅行中。 |
| A-05 | 补记、修改并删除一笔 38 元的消费 | 人均、预算和分类金额同步重算，删除后不再计入。 |
| A-06 | 取消执行中任务，模拟延迟返回 | 取消成功后不写回结果；若先成功，则取消返回 60004。 |
| A-07 | 用户 B 读取用户 A 的旅行、任务、素材或账目 | 不能看到私人数据和签名地址。 |
| B-01 | 登录、续期、退出、复用旧令牌 | 正式登录可续期；退出后旧令牌不可继续访问。 |
| B-02 | 大文件传输中断后恢复，重复确认 | 仅补缺片且只生成一个素材编号。本地原件在确认前保留。 |
| B-03 | 普通消息后主动要求整理，模拟一项语音识别失败 | 先进入待整理，指令后分类，保留成功项和失败记录。 |
| B-04 | 生成手帐后取消覆盖，再选择另存 | 旧作品内容及版本保持不变，另存获得新 ID。 |
| B-05 | 模拟偏航再加入新点，分别导入计划图和实际图 | 节点与导航同步，实际图保留绕行，透明背景无文字。 |
| B-06 | 公开、审核、撤回，再用游客打开分享入口 | 仅审核通过后可见，撤回后不再分发。 |
| B-07 | 分别导出 PDF、长图、小红书图文和 ZIP | 摘要可复制，原件可读，不触发社区公开。 |
| 联合验收 | 记录设备、网络和首屏耗时；模拟接口超时、断网和用户拒绝权限 | 正常网络下首页、素材箱、社区在 2 秒内展示主要结构。异常保留用户内容并允许重试。 |

**交付记录**　每个模块提交负责端、接口编号、环境、测试账号代号、输入摘要、期望及实际结果、脱敏 traceId、复核人和日期。模拟通过、真实服务已接入、真机验收通过分别记录。不得把静态页面或示例响应标为已联调。
