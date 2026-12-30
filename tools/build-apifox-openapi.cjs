#!/usr/bin/env node
/**
 * Build one Apifox-importable OpenAPI 3.0.3 document for the whole backend:
 *   - A基础接口 OpenAPI + B服务接入接口 OpenAPI (dedup sendCode/verifyLogin)
 *   - audit-only internal reviewPost is excluded (not implemented)
 *   - authoritative schemas from src/main/resources/contract.json
 *   - 5 direct binary endpoints (multipart PUT + short-lived media links)
 */
const fs = require("fs");
const path = require("path");

const ROOT = path.resolve(__dirname, "..");
const DOCS = path.join(ROOT, "AI旅行手帐开发文档");
const A_PATH = path.join(DOCS, "AI旅行手帐_P0_A基础接口_OpenAPI.json");
const B_PATH = path.join(DOCS, "AI旅行手帐_P0_B服务接入接口_OpenAPI.json");
const CONTRACT_PATH = path.join(ROOT, "src/main/resources/contract.json");
const OUT_PATH = path.join(DOCS, "AI旅行手帐_P0_全量接口_Apifox导入_OpenAPI3.json");

const A = JSON.parse(fs.readFileSync(A_PATH, "utf8"));
const B = JSON.parse(fs.readFileSync(B_PATH, "utf8"));
const C = JSON.parse(fs.readFileSync(CONTRACT_PATH, "utf8"));
const clone = (x) => JSON.parse(JSON.stringify(x));
const METHODS = ["get", "post", "put", "patch", "delete"];

const DIRECT_TAG = "文件与媒体直链（二进制）";
const tags = [];
const seenTags = new Set();
for (const t of [...A.tags, ...B.tags]) {
  if (!seenTags.has(t.name)) {
    seenTags.add(t.name);
    tags.push(clone(t));
  }
}
tags.push({
  name: DIRECT_TAG,
  description: "上传分片直传与短时媒体/导出下载直链：成功直接返回二进制或空响应，不走统一 JSON 包装；失败返回简化 JSON 错误。",
});

const paths = {};
const opSource = new Map();
function addPathItem(source, p, item, preferred) {
  if (!paths[p]) paths[p] = {};
  for (const method of METHODS) {
    if (!item[method]) continue;
    const op = clone(item[method]);
    if (paths[p][method]) {
      if (!preferred) continue;
      // Explicitly prefer A's locally-annotated sendCode/verifyLogin examples.
    }
    paths[p][method] = op;
    opSource.set(op.operationId, source + " " + method.toUpperCase() + " " + p);
  }
}

// A first (so its locally-annotated sendCode/verifyLogin and duplicate-free A ops win),
// then merge B; paths such as /materials/{id} keep PATCH from A and GET/DELETE from B.
for (const [p, item] of Object.entries(A.paths)) addPathItem("A", p, item, true);
for (const [p, item] of Object.entries(B.paths)) {
  if (p === "/internal/posts/{postId}/review") continue; // reviewPost is not implemented
  addPathItem("B", p, item, false);
}

// ---------- direct binary endpoints (not wrapped by Api.execute) ----------
const ts = 1797811200;
const rawErrorSchema = {
  type: "object",
  title: "直链简化错误",
  required: ["code", "message", "data"],
  properties: {
    code: { type: "integer", format: "int32", description: "业务错误码" },
    message: { type: "string", description: "错误描述" },
    data: { type: "object", nullable: true, description: "固定 null" },
  },
};
const rawError = (code, message) => ({
  description: `${code} ${message}`,
  content: {
    "application/json": {
      schema: clone(rawErrorSchema),
      example: { code, message: "请求失败", data: null },
    },
  },
});
const envelopeError = (codes, message) => ({
  description: codes.map((c) => `${c} ${C.errors[c]?.[1] || ""}`).join(" / ") || message,
  content: {
    "application/json": {
      schema: { $ref: "#/components/schemas/Error" },
      examples: Object.fromEntries(
        codes.map((c) => [
          "E" + c,
          {
            summary: `${c} ${C.errors[c]?.[1] || ""}`,
            value: {
              code: c,
              message: C.errors[c]?.[1] || "请求失败",
              data: null,
              traceId: "req_7b12",
              timestamp: ts,
            },
          },
        ])
      ),
    },
  },
});
const binaryResponse = (description, mediaType, headers) => ({
  description,
  headers: {
    "Content-Length": { description: "响应字节数", schema: { type: "string" } },
    "Cache-Control": { description: "固定 no-store", schema: { type: "string", example: "no-store" } },
    ...headers,
  },
  content: {
    [mediaType]: { schema: { type: "string", format: "binary" } },
  },
});
const query = (name, description, required, schema, example) => ({
  in: "query",
  name,
  required,
  description,
  schema,
  example,
});

paths["/material-uploads/{uploadId}/parts/{n}"] = {
  put: {
    tags: [DIRECT_TAG],
    summary: "分片直传（使用 8.1 返回的签名 putUrl）",
    operationId: "putUploadPart",
    description:
      "把 8.1 getUploadTicket 返回的 parts[].putUrl 当作完整地址，用 PUT 直接提交该分片二进制。请求头按 parts[].headers 透传（Content-Type）；不需要公共 JSON 请求头、Bearer 或 Idempotency-Key。\n\n" +
      "成功：HTTP 200，响应体为空，响应头 ETag 为该分片 MD5（十六进制，无引号），把 etag 按分片顺序回传 8.2 confirmUpload。\n" +
      "失败：53003 上传会话无效/已过期/文件不匹配；53004 分片编号越界或分片大小不符合约定。超过 500MB 或类型不符等由 8.1/8.2 处理。",
    security: [],
    parameters: [
      { in: "path", name: "uploadId", required: true, description: "上传会话 ID", schema: { type: "string", minLength: 1, maxLength: 128 }, example: "up_01" },
      { in: "path", name: "n", required: true, description: "分片编号，从 1 开始", schema: { type: "integer", format: "int32", minimum: 1 }, example: 1 },
      query("owner", "账号 ID（由 parts[].putUrl 带入）", true, { type: "string", minLength: 1 }, "idea_demo"),
      query("token", "上传会话签名 token（由 parts[].putUrl 带入）", true, { type: "string", minLength: 1 }, "signed-token"),
    ],
    requestBody: {
      required: true,
      description: "该分片的原始二进制内容（大小见 parts[].size）",
      content: { "application/octet-stream": { schema: { type: "string", format: "binary" } } },
    },
    responses: {
      "200": {
        description: "分片写入成功；响应体为空，etag 见响应头 ETag",
        headers: {
          ETag: {
            description: "该分片的 MD5（十六进制小写），confirmUpload 时原样提交",
            schema: { type: "string", example: "d41d8cd98f00b204e9800998ecf8427e" },
          },
          "Content-Length": { description: "固定 0", schema: { type: "string", example: "0" } },
        },
      },
      "409": envelopeError([53003, 53004], "上传会话无效或分片校验失败（统一 JSON 错误包装）"),
      "500": envelopeError([10500], "服务内部错误"),
    },
  },
};

paths["/media/{materialId}"] = {
  get: {
    tags: [DIRECT_TAG],
    summary: "9.3 下载私有素材原件（短时直链）",
    operationId: "getMediaMaterial",
    description:
      "直接访问 9.3 getMaterial 或素材创建响应返回的 url / thumbnailUrl（thumbnailUrl 带 variant=thumb）。" +
      "成功后返回素材原件的真实 MIME 二进制（如 image/png、video/mp4、audio/mpeg），不走统一 JSON 包装。\n\n" +
      "链接绑定 owner + token；过期（expireAt / expires）返回 410/53007，不存在、token 错误或文件缺失返回 404/53007。" +
      "其他账号无法凭猜测访问；需要新链接时重新调用 GET /materials/{id}。",
    security: [],
    parameters: [
      { in: "path", name: "materialId", required: true, description: "素材 ID", schema: { type: "string", minLength: 1, maxLength: 128 }, example: "m_01" },
      query("owner", "账号 ID（由 url 带入）", true, { type: "string", minLength: 1 }, "idea_demo"),
      query("token", "素材短链访问令牌（由 url 带入）", true, { type: "string", minLength: 1 }, "signed-token"),
      query("expires", "链接过期 Unix 秒（可选；若提供不得晚于素材本身的 expireAt）", false, { type: "integer", format: "int64" }, 1797813000),
    ],
    responses: {
      "200": binaryResponse("素材二进制内容；Content-Type 为素材 MIME 类型", "*/*", {
        "Content-Type": { description: "素材 MIME，如 image/png / video/mp4 / audio/mpeg", schema: { type: "string" } },
      }),
      "404": rawError(53007, "素材不存在或短链无效"),
      "410": rawError(53007, "素材短链已过期"),
    },
  },
};

paths["/media/previews/{previewId}"] = {
  get: {
    tags: [DIRECT_TAG],
    summary: "21.5 下载透明路线预览 PNG（短时直链）",
    operationId: "getMediaPreview",
    description:
      "访问 21.5 routePreview 返回的 url（或服务端返回的透明底路线预览地址）。" +
      "成功返回 image/png 二进制：800×600、透明背景，只含路线折线与节点圆点；不写素材箱或手帐。\n\n" +
      "token 错误/预览不存在 404/71004；过期 410/71004。需要新地址时重新调用 routePreview。",
    security: [],
    parameters: [
      { in: "path", name: "previewId", required: true, description: "路线预览 ID", schema: { type: "string", minLength: 1, maxLength: 128 }, example: "prev_01" },
      query("owner", "账号 ID（由 url 带入）", true, { type: "string", minLength: 1 }, "idea_demo"),
      query("token", "预览访问令牌（由 url 带入）", true, { type: "string", minLength: 1 }, "signed-token"),
      query("expires", "链接过期 Unix 秒（可选）", false, { type: "integer", format: "int64" }, 1797813000),
    ],
    responses: {
      "200": binaryResponse("透明背景路线预览 PNG", "image/png", {}),
      "404": rawError(71004, "路线预览不存在或链接无效"),
      "410": rawError(71004, "路线预览已过期"),
    },
  },
};

paths["/media/exports/{taskId}/{index}"] = {
  get: {
    tags: [DIRECT_TAG],
    summary: "7.2 下载分享包 / 个人数据导出产物（短时直链）",
    operationId: "getMediaExport",
    description:
      "访问 packageResult / account_exportResult 的 files[].url。异步分享包（long_image/pdf/xiaohongshu/archive）" +
      "与个人数据导出（account zip）的下载都走此直链；响应为对应文件二进制（如 image/png、application/pdf、application/zip），" +
      "并在 Content-Disposition 中给出文件名，不走统一 JSON 包装。\n\n" +
      "index 从 0 开始，与返回 files 数组顺序一致。token 错误/任务不存在/文件不存在 404/71004；过期 410/71004；任务被取消或无产物也返回 71004。",
    security: [],
    parameters: [
      { in: "path", name: "taskId", required: true, description: "异步任务 ID（分享包或 account_export）", schema: { type: "string", minLength: 1, maxLength: 128 }, example: "task_01" },
      { in: "path", name: "index", required: true, description: "产物下标，从 0 开始", schema: { type: "integer", format: "int32", minimum: 0 }, example: 0 },
      query("owner", "账号 ID（由 url 带入）", true, { type: "string", minLength: 1 }, "idea_demo"),
      query("token", "导出访问令牌（由 url 带入）", true, { type: "string", minLength: 1 }, "signed-token"),
      query("expires", "链接过期 Unix 秒（可选）", false, { type: "integer", format: "int64" }, 1797814800),
    ],
    responses: {
      "200": binaryResponse("导出文件二进制（PNG/PDF/ZIP 等）", "*/*", {
        "Content-Type": { description: "实际 MIME 类型", schema: { type: "string", example: "application/zip" } },
        "Content-Disposition": {
          description: "附件下载文件名（含 UTF-8 filename*）",
          schema: { type: "string", example: "attachment; filename=\"export\"; filename*=UTF-8''example.zip" },
        },
      }),
      "404": rawError(71004, "导出任务/产物不存在或链接无效"),
      "410": rawError(71004, "导出文件下载地址已过期"),
    },
  },
};

paths["/media/public/{postId}/{name}"] = {
  get: {
    tags: [DIRECT_TAG],
    summary: "22.4 下载公开手帐快照的公开媒体（短时直链）",
    operationId: "getMediaPublic",
    description:
      "访问 22.3/22.4 公开快照返回的封面与公开媒体地址（/media/public/{postId}/{name}?token=...&expires=...）。" +
      "只提供已发布且未撤回作品的脱敏公开副本，不访问作者私有素材；作品撤回后立即失效（71003）。\n\n" +
      "token 错误、name 不在快照文件清单、expires 缺失或非正：404/71004；过期：410/71004；postId 不存在或已撤回：404/71003。成功返回实际媒体 MIME 二进制。",
    security: [],
    parameters: [
      { in: "path", name: "postId", required: true, description: "公开作品 ID", schema: { type: "string", minLength: 1, maxLength: 128 }, example: "post_01" },
      { in: "path", name: "name", required: true, description: "快照内的公开文件名", schema: { type: "string", pattern: "^[A-Za-z0-9._-]+$" }, example: "cover.png" },
      query("token", "公开快照访问令牌（由快照 url 带入）", true, { type: "string", minLength: 1 }, "signed-token"),
      query("expires", "链接过期 Unix 秒（必传）", true, { type: "integer", format: "int64" }, 1797814800),
    ],
    responses: {
      "200": binaryResponse("公开快照媒体二进制（实际 MIME）", "*/*", {
        "Content-Type": { description: "实际 MIME 类型", schema: { type: "string", example: "image/png" } },
      }),
      "404": {
        description: "71003 作品未公开或已撤回 / 71004 公开媒体链接无效",
        content: {
          "application/json": {
            schema: clone(rawErrorSchema),
            examples: {
              E71003: { value: { code: 71003, message: "请求失败", data: null } },
              E71004: { value: { code: 71004, message: "请求失败", data: null } },
            },
          },
        },
      },
      "410": rawError(71004, "公开媒体链接已过期"),
    },
  },
};

// Security schemes actually referenced after removing reviewPost.
const usedSchemes = new Set();
for (const item of Object.values(paths)) {
  for (const m of METHODS) {
    if (!item[m]) continue;
    for (const req of item[m].security || []) {
      for (const k of Object.keys(req)) usedSchemes.add(k);
    }
  }
}
const securitySchemes = {};
for (const src of [A.components.securitySchemes, B.components.securitySchemes]) {
  for (const [k, v] of Object.entries(src)) {
    if (usedSchemes.has(k) && !securitySchemes[k]) securitySchemes[k] = clone(v);
  }
}

const info = {
  title: "AI旅行手帐 P0 · 全量接口（Apifox 导入版）",
  version: "2.2.0",
  description:
    "AI旅行手帐 P0 全量接口，可直接导入 Apifox（OpenAPI 3.0.3）。\n\n" +
    "覆盖范围：全部 86 个业务接口（A 基础接口 + B1–B6 已实现接口；B 中重复的验证码/登录接口已去重；未实现的内部审核接口 reviewPost 不收录），" +
    "另含 5 个上传分片与媒体短链直连接口，共 91 个操作。\n\n" +
    "联调说明：\n" +
    "1. 默认服务地址为本地联调环境 http://127.0.0.1:8091，可在 Apifox 环境中按需修改。\n" +
    "2. 业务接口都返回统一外壳 { code, message, data, traceId, timestamp }；成功 HTTP 200 且 code=0。必须携带公共请求头 X-Client、X-Request-Id、X-Device-Id，写操作还必须带 Idempotency-Key（同一次重试保持不变）。\n" +
    "3. 登录联调：POST /auth/challenges 申请验证码（purpose=login；本地联调验证码来自服务端 AUTH_DEV_FIXED_CODE 配置）→ POST /auth/sessions 获取 accessToken，再在 Apifox 的 Auth 中选择 Bearer Token 或填写 Authorization: Bearer <accessToken>。游客会话用 POST /auth/guests（部分社区接口允许 UserToken 或 GuestToken）。\n" +
    "4. 写操作是业务请求，需 Idempotency-Key；媒体/导出直链（标签「文件与媒体直链（二进制）」）直接返回二进制或空响应，不走统一 JSON 包装，失败返回简化 JSON 错误。\n" +
    "5. 异步任务（规划、生图、整理、手帐生成、路线预览后的分享包、相册导出、个人数据导出）返回 taskId；一般任务用 GET /tasks/{id} 轮询，相册导出用 GET /album-exports/{exportId}。\n" +
    "6. 当前实现：社区发布后直接为 published（未接人工审核队列）；账号注销 done=true 仅表示已受理，后台异步物理清理；个人数据导出为 account_export 任务，tripId 为 null。\n" +
    "7. 接口响应中的示例值是字段结构示例，示例域名/令牌不是真实可用地址；路径参数与 query 参数请按实际返回数据填写。",
};

const doc = {
  openapi: "3.0.3",
  info,
  servers: [
    { url: "http://127.0.0.1:8091", description: "本地联调环境（Spring Boot 默认端口）" },
  ],
  security: [{ UserToken: [] }],
  tags,
  paths,
  components: {
    securitySchemes,
    parameters: clone(A.components.parameters),
    schemas: clone(C.schemas),
  },
};

// ---------- integrity checks before writing ----------
const errorsFound = [];
const contractOps = Object.keys(C).filter((k) => !["schemas", "errors", "policies"].includes(k));
const expectedOps = new Set([...contractOps, "policies"]);
const DIRECT_OPS = ["putUploadPart", "getMediaMaterial", "getMediaPreview", "getMediaExport", "getMediaPublic"];
for (const o of DIRECT_OPS) expectedOps.add(o);

const seenOpIds = new Set();
const definedTagNames = new Set(tags.map((t) => t.name));
let opCount = 0;
for (const [p, item] of Object.entries(doc.paths)) {
  const templateParams = [...p.matchAll(/\{([^}]+)\}/g)].map((m) => m[1]);
  for (const m of METHODS) {
    const op = item[m];
    if (!op) continue;
    opCount++;
    if (!op.operationId) errorsFound.push(`missing operationId: ${m} ${p}`);
    else if (seenOpIds.has(op.operationId)) errorsFound.push(`duplicate operationId: ${op.operationId}`);
    seenOpIds.add(op.operationId);
    if (!op.responses || !Object.keys(op.responses).length) errorsFound.push(`no responses: ${op.operationId}`);
    for (const t of op.tags || []) if (!definedTagNames.has(t)) errorsFound.push(`undefined tag ${t} on ${op.operationId}`);
    for (const req of op.security || []) for (const k of Object.keys(req)) if (!doc.components.securitySchemes[k]) errorsFound.push(`undefined security scheme ${k} on ${op.operationId}`);
    const params = [...(item.parameters || []), ...(op.parameters || [])].map((x) =>
      x.$ref ? x.$ref.slice("#/components/parameters/".length) : x
    ).map((x) => (typeof x === "string" ? JSON.parse(JSON.stringify(doc.components.parameters[x])) : x));
    const pathParams = params.filter((x) => x.in === "path");
    for (const name of templateParams) {
      if (!pathParams.some((x) => x.name === name)) errorsFound.push(`missing path param ${name} on ${op.operationId}`);
    }
    for (const x of pathParams) {
      if (!templateParams.includes(x.name)) errorsFound.push(`extra path param ${x.name} on ${op.operationId}`);
      if (x.required !== true) errorsFound.push(`path param not required ${x.name} on ${op.operationId}`);
    }
    const names = params.map((x) => x.in + ":" + x.name);
    if (new Set(names).size !== names.length) errorsFound.push(`duplicate parameter on ${op.operationId}`);
  }
}
for (const op of expectedOps) if (!seenOpIds.has(op)) errorsFound.push(`missing expected op: ${op}`);
for (const op of seenOpIds) if (!expectedOps.has(op)) errorsFound.push(`unexpected op: ${op}`);

// Resolve every local $ref.
function checkRefs(node, at) {
  if (!node || typeof node !== "object") return;
  if (Array.isArray(node)) {
    node.forEach((v, i) => checkRefs(v, at + "/" + i));
    return;
  }
  if (typeof node.$ref === "string" && node.$ref.startsWith("#/")) {
    let cur = doc;
    for (const part of node.$ref.slice(2).split("/")) {
      cur = cur && cur[part];
      if (!cur) {
        errorsFound.push(`unresolved $ref ${node.$ref} at ${at}`);
        break;
      }
    }
  }
  for (const [k, v] of Object.entries(node)) if (k !== "$ref") checkRefs(v, at + "/" + k);
}
checkRefs(doc, "#");

if (JSON.stringify(doc.components.schemas) !== JSON.stringify(C.schemas)) errorsFound.push("schemas differ from contract.json");
if (seenOpIds.has("reviewPost")) errorsFound.push("reviewPost should not be included");
if (opCount !== 91) errorsFound.push(`expected 91 operations, got ${opCount}`);

if (errorsFound.length) {
  console.error("OpenAPI build failed:");
  for (const e of errorsFound) console.error(" - " + e);
  process.exit(1);
}

fs.writeFileSync(OUT_PATH, JSON.stringify(doc, null, 2) + "\n", "utf8");
const size = fs.statSync(OUT_PATH).size;
console.log(`Wrote ${OUT_PATH}`);
console.log(`operations=${opCount} paths=${Object.keys(doc.paths).length} schemas=${Object.keys(doc.components.schemas).length} parameters=${Object.keys(doc.components.parameters).length} tags=${doc.tags.length} bytes=${size}`);
console.log("operations by tag:");
const byTag = {};
for (const item of Object.values(doc.paths)) for (const m of METHODS) if (item[m]) for (const t of item[m].tags) byTag[t] = (byTag[t] || 0) + 1;
for (const [t, n] of Object.entries(byTag)) console.log(`  ${t}: ${n}`);
