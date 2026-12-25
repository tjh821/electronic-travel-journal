const fs = require("fs"),
  assert = require("assert/strict"),
  crypto = require("crypto"),
  a = require("../a.json"),
  contract = require("../src/main/resources/contract.json"),
  exec = require("child_process").execFileSync;
const uid = () => crypto.randomUUID().replaceAll("-", ""),
  sha = (x) => crypto.createHash("sha256").update(x).digest("hex");
const cp = fs.readFileSync("target/cp", "utf8").trim(),
  user = "test_" + uid(),
  device = uid(),
  other = uid(),
  post = uid(),
  refresh = uid(),
  otherRefresh = uid(),
  keys = [],
  ops = {},
  passed = new Set();
let token = uid(),
  trip = "",
  guest;
function sql(s) {
  fs.writeFileSync("target/check.sql", "USE travel_journal_p0;\n" + s);
  exec("java", [
    "-Dfile.encoding=UTF-8",
    "-cp",
    cp,
    "tools/Database.java",
    "target/check.sql",
  ]);
}
for (let [path, p] of Object.entries(a.paths))
  for (let [method, o] of Object.entries(p))
    ops[o.operationId] = { path, method, ...o };
// B 组登录接口：仅本地联调启用固定验证码时由本脚本验证
const wrap = (dataRef) => ({
  "x-access": "免登录",
  responses: {
    200: {
      content: {
        "application/json": {
          schema: {
            type: "object",
            required: ["code", "message", "data", "traceId", "timestamp"],
            properties: {
              code: { type: "integer", format: "int32", enum: [0] },
              message: { type: "string" },
              data: { $ref: dataRef },
              traceId: { type: "string" },
              timestamp: { type: "integer", format: "int64" },
            },
          },
        },
      },
    },
  },
});
ops.sendCode = {
  path: "/auth/challenges",
  method: "post",
  ...wrap("#/components/schemas/Challenge"),
  requestBody: {
    content: {
      "application/json": {
        example: { phone: "+8600000000000", purpose: "login" },
      },
    },
  },
};
ops.verifyLogin = {
  path: "/auth/sessions",
  method: "post",
  ...wrap("#/components/schemas/Session"),
  requestBody: {
    content: {
      "application/json": {
        example: {
          challengeId: "",
          code: "",
          consent: {
            termsVersion: "terms-v1",
            privacyVersion: "privacy-v1",
            decision: "confirmed",
          },
        },
      },
    },
  },
};
let loginPhone = "",
  loginAccounts = [],
  loginDevices = [];
const example = (op) =>
  ops[op].responses[200].content["application/json"].examples.success.value
    .data;
function insert(table, key, value, t = trip, owner = user) {
  return (
    "insert into tj_" +
    table +
    "(owner_id,entity_id,trip_id,body) values('" +
    owner +
    "','" +
    key +
    "','" +
    t +
    "',convert(0x" +
    Buffer.from(JSON.stringify(value)).toString("hex") +
    " using utf8mb4));\n"
  );
}
const session = (id, key, ref) =>
  "insert into tj_session values(sha2('" +
  key +
  "',256),sha2('" +
  ref +
  "',256),'" +
  id +
  "','" +
  device +
  "','user',unix_timestamp()+3600,unix_timestamp()+86400);";
const profile = (id) => ({ ...example("me"), accountId: id });
function validate(schema, data, path) {
  if (schema.$ref) schema = contract.schemas[schema.$ref.split("/").pop()];
  if (schema.nullable && data === null) return;
  for (let s of schema.allOf || []) validate(s, data, path);
  if (schema.enum) assert(schema.enum.includes(data), path + " enum");
  if (schema.type === "object") {
    assert(data && typeof data === "object", path);
    for (let key of schema.required || [])
      assert(key in data, path + "." + key);
    for (let k in data)
      if (schema.properties?.[k])
        validate(schema.properties[k], data[k], path + "." + k);
  } else if (schema.type === "array") {
    assert(Array.isArray(data), path);
    data.forEach((v) => validate(schema.items, v, path));
  } else if (schema.type)
    assert(
      schema.type === "integer"
        ? Number.isInteger(data)
        : typeof data === schema.type,
      path + " " + data,
    );
}
async function call(
  op,
  patch = {},
  id = "",
  expected = 0,
  key = uid(),
  auth = token,
  dev = device,
) {
  let o = ops[op],
    j = o.requestBody?.content["application/json"],
    body = j
      ? { ...(j.example || Object.values(j.examples)[0].value), ...patch }
      : undefined;
  let path = o.path.replace("{tripId}", trip).replace(/\{\w+\}/, id);
  if (!body && Object.keys(patch).length)
    path += "?" + new URLSearchParams(patch);
  let owner = o["x-access"] === "免登录" || op === "logout" ? dev : user;
  keys.push(
    sha(
      JSON.stringify({
        owner,
        path: path.split("?")[0],
        op,
        session: op === "logout" ? sha(auth) : "",
        key,
      }),
    ),
  );
  let r = await fetch(
    "http://127.0.0.1:" + (process.env.TEST_PORT || "8091") + path,
    {
      method: o.method.toUpperCase(),
      headers: {
        "X-Client": "local-1",
        "X-Request-Id": uid(),
        "X-Device-Id": dev,
        "Idempotency-Key": key,
        Authorization: "Bearer " + auth,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(body),
    },
  );
  let v = await r.json();
  assert.equal(
    v.code,
    expected,
    op + " " + r.status + " " + v.message + " " + v.code,
  );
  if (!expected) {
    validate(o.responses[200].content["application/json"].schema, v, op);
    passed.add(op);
  }
  return v.data;
}
async function run() {
  sql(
    insert("profile", user, profile(user)) +
      session(user, token, refresh) +
      insert("profile", other, profile(other), "", other) +
      session(other, other, otherRefresh),
  );
  await call("policies");
  let g = await call("guest");
  guest = g.accountId;
  assert.equal(g.accessToken.split(".").length, 3);
  await call("me", {}, "", 40005, uid(), g.accessToken);
  await call("logout", {}, "", 0, uid(), g.accessToken);
  await call("me", {}, "", 10401, uid(), g.accessToken);
  // An opaque legacy token must be refused even if a matching database row exists.
  await call("me", {}, "", 10401);
  let refreshKey = uid();
  let fresh = await call(
    "refresh",
    { refreshToken: refresh },
    "",
    0,
    refreshKey,
  );
  assert.equal(fresh.accessToken.split(".").length, 3);
  assert.equal(
    (await call("refresh", { refreshToken: refresh }, "", 0, refreshKey))
      .accessToken,
    fresh.accessToken,
  );
  await call("refresh", { refreshToken: refresh }, "", 40003);
  token = fresh.accessToken;
  await call("me");
  let rotated = await call("refresh", { refreshToken: fresh.refreshToken });
  await call("me", {}, "", 10401);
  token = rotated.accessToken;
  await call("me", {}, "", 10401, uid(), rotated.refreshToken);
  const second = await call("refresh", { refreshToken: otherRefresh });
  await call("acceptPolicy");
  await call("updateMe", { version: (await call("me")).version });
  let key = uid(),
    t = await call("createTrip", {}, "", 0, key);
  trip = t.tripId;
  assert.equal((await call("createTrip", {}, "", 0, key)).tripId, trip);
  await call("createTrip", { days: 3 }, "", 10004, key);
  await call("getTrip", {}, "", 52001, uid(), second.accessToken);
  await call("listTrips");
  await call("getTrip");
  await call("editTrip");
  await call("editTrip", {}, "", 52002);
  await call("chooseTrip", { tripId: trip });
  await call("dashboard");
  await call("changeTripState", { version: 2 });
  let msg = await call("sendMessage", { tripId: trip });
  let rec = msg.message.recordId;
  assert.equal((await call("history")).list[0].role, "user");
  await call("records");
  await call("appendNote", {}, rec);
  await call("budget");
  let ex = await call("createExpense");
  assert.equal((await call("ledger")).perPersonMinor, 1900);
  await call("editExpense", {}, ex.expenseId);
  assert.equal((await call("ledger")).totalMinor, 4200);
  await call("expenses");
  await call("listTemplates");
  let j = (await call("createJournal", { tripId: trip })).journalId;
  await call("saveJournal", { tripId: trip }, j);
  await call("listJournals");
  await call("getJournal", {}, j);
  await call("sharePreview", { journalId: j, version: 2 });
  await call("publication", {}, j);
  sql(
    insert("material", "m_01", {
      ...example("listMaterials").list[0],
      tripId: trip,
    }) +
      insert("poi", "poi_01", { tripId: trip, poiName: "大理" }) +
      insert("batch", "batch_01", { ...example("getBatch"), tripId: trip }) +
      insert("finding", "item_01", {
        ...example("findings").list[0],
        tripId: trip,
        recordId: rec,
        batchId: "batch_01",
      }) +
      insert("post", post, { ...example("reaction"), postId: post }),
  );
  await call("materialGroups");
  await call("listMaterials");
  await call("tagMaterial", {}, "m_01");
  await call("getUses", {}, "m_01");
  await call("getImageStyles");
  await call("findings", {}, "batch_01");
  await call("correctItem", {}, "item_01");
  await call("getBatch", {}, "batch_01");
  await call("previewDraft", { version: 2 });
  await call("getTrack", {}, "", 63003);
  await call("addSamples");
  let task = await call("buildTrack");
  await call("cancelTask", {}, task.taskId);
  task = await call("buildTrack");
  await call("recentTasks");
  for (let i = 0; i < 12; i++) {
    await new Promise((r) => setTimeout(r, 500));
    if ((await call("getTask", {}, task.taskId)).status === "succeeded") break;
  }
  await call("getTrack");
  await call("editTrack");
  await call("reaction", {}, post);
  await call("flagPost", {}, post);
  let del = { version: 2, decision: "confirmed" };
  await call("deleteExpense", del, ex.expenseId);
  await call("removeRecord", del, rec);
  await call("removeJournal", del, j);
  await call("eraseTrip", { ...del, version: 3 });
  assert.equal((await call("listTrips")).total, 0);
  await call("logout");
  await call("me", {}, "", 10401);
  await call("refresh", { refreshToken: rotated.refreshToken }, "", 40003);
  // 14.2 / 14.3 正式账号登录：本地固定验证码 123456
  const digits = BigInt("0x" + sha(uid()).slice(0, 15))
    .toString()
    .padStart(19, "0");
  loginPhone = "+86" + digits.slice(-11);
  const loginDevice = uid(),
    otherLoginDevice = uid();
  loginDevices.push(loginDevice, otherLoginDevice);
  const consent = {
    termsVersion: "terms-v1",
    privacyVersion: "privacy-v1",
    decision: "confirmed",
  };
  let sendKey = uid();
  let sent = await call(
    "sendCode",
    { phone: loginPhone, purpose: "login" },
    "",
    0,
    sendKey,
    "unused",
    loginDevice,
  );
  assert.ok(sent.challengeId && sent.retryAfterSec >= 1);
  assert.ok(sent.expireAt > Date.now() / 1000);
  // 同键重试返回同一流水；紧接着换键重发触发 60 秒冷却
  assert.equal(
    (
      await call(
        "sendCode",
        { phone: loginPhone, purpose: "login" },
        "",
        0,
        sendKey,
        "unused",
        loginDevice,
      )
    ).challengeId,
    sent.challengeId,
  );
  await call(
    "sendCode",
    { phone: loginPhone, purpose: "login" },
    "",
    10003,
    uid(),
    "unused",
    loginDevice,
  );
  await call(
    "sendCode",
    { phone: "13800138000", purpose: "login" },
    "",
    10001,
    uid(),
    "unused",
    loginDevice,
  );
  await call(
    "sendCode",
    { phone: loginPhone, purpose: "delete_account" },
    "",
    0,
    uid(),
    "unused",
    loginDevice,
  );
  // 错误验证码不消费流水；旧协议版本返回 40002 且不消费
  await call(
    "verifyLogin",
    { challengeId: sent.challengeId, code: "000000", consent },
    "",
    40001,
    uid(),
    "unused",
    loginDevice,
  );
  await call(
    "verifyLogin",
    {
      challengeId: sent.challengeId,
      code: "123456",
      consent: { ...consent, termsVersion: "terms-v0" },
    },
    "",
    40002,
    uid(),
    "unused",
    loginDevice,
  );
  let loginKey = uid();
  let loginPatch = {
    challengeId: sent.challengeId,
    code: "123456",
    consent,
  };
  let firstLogin = await call(
    "verifyLogin",
    loginPatch,
    "",
    0,
    loginKey,
    "unused",
    loginDevice,
  );
  assert.equal(firstLogin.role, "user");
  assert.equal(firstLogin.isNew, true);
  assert.ok(firstLogin.refreshToken);
  assert.equal(firstLogin.accessToken.split(".").length, 3);
  loginAccounts.push(firstLogin.accountId);
  // 同键重放返回同一会话；换键再次使用已消费流水失败
  assert.equal(
    (
      await call(
        "verifyLogin",
        loginPatch,
        "",
        0,
        loginKey,
        "unused",
        loginDevice,
      )
    ).accessToken,
    firstLogin.accessToken,
  );
  await call(
    "verifyLogin",
    loginPatch,
    "",
    40001,
    uid(),
    "unused",
    loginDevice,
  );
  let loginMe = await call(
    "me",
    {},
    "",
    0,
    uid(),
    firstLogin.accessToken,
    loginDevice,
  );
  assert.equal(loginMe.accountId, firstLogin.accountId);
  assert.equal(loginMe.termsVersion, "terms-v1");
  assert.equal(loginMe.version, 1);
  // 回拨测试流水创建时间，避开冷却后在同一手机号上二次登录
  sql(
    "update tj_challenge set created_at=created_at-61 where phone='" +
      loginPhone +
      "' and purpose='login';\n",
  );
  let sent2 = await call(
    "sendCode",
    { phone: loginPhone, purpose: "login" },
    "",
    0,
    uid(),
    "unused",
    otherLoginDevice,
  );
  let secondLogin = await call(
    "verifyLogin",
    { challengeId: sent2.challengeId, code: "123456", consent },
    "",
    0,
    uid(),
    "unused",
    otherLoginDevice,
  );
  assert.equal(secondLogin.accountId, firstLogin.accountId);
  assert.equal(secondLogin.isNew, false);
  await call(
    "me",
    {},
    "",
    0,
    uid(),
    secondLogin.accessToken,
    otherLoginDevice,
  );
  // 第二设备退出不影响第一设备；第一设备刷新后旧令牌失效
  await call(
    "logout",
    {},
    "",
    0,
    uid(),
    secondLogin.accessToken,
    otherLoginDevice,
  );
  await call(
    "me",
    {},
    "",
    10401,
    uid(),
    secondLogin.accessToken,
    otherLoginDevice,
  );
  await call(
    "me",
    {},
    "",
    0,
    uid(),
    firstLogin.accessToken,
    loginDevice,
  );
  let loginRotated = await call(
    "refresh",
    { refreshToken: firstLogin.refreshToken },
    "",
    0,
    uid(),
    "unused",
    loginDevice,
  );
  await call(
    "me",
    {},
    "",
    10401,
    uid(),
    firstLogin.accessToken,
    loginDevice,
  );
  await call("me", {}, "", 0, uid(), loginRotated.accessToken, loginDevice);
  assert.equal(passed.size, 54);
}
run()
  .finally(() => {
    console.log(passed.size, "operations passed");
    let tables = [
      ...fs
        .readFileSync("src/main/resources/db/schema.sql", "utf8")
        .matchAll(/CREATE TABLE IF NOT EXISTS (tj_\w+) \(/g),
    ]
      .map((x) => x[1])
      .filter(
        (x) =>
          !["tj_session", "tj_idempotency", "tj_account", "tj_challenge"].includes(
            x,
          ),
      );
    const owners = [user, other, guest, ...loginAccounts]
      .filter(Boolean)
      .map((x) => "'" + x + "'")
      .join(",");
    const devices = [device, ...loginDevices]
      .filter(Boolean)
      .map((x) => "'" + x + "'")
      .join(",");
    sql(
      tables
        .map(
          (t) =>
            "delete from " +
            t +
            " where owner_id in (" +
            owners +
            ");",
        )
        .join("") +
        "delete from tj_session where device in (" +
        devices +
        ");" +
        (loginPhone
          ? "delete from tj_account where phone='" +
            loginPhone +
            "';delete from tj_challenge where phone='" +
            loginPhone +
            "';"
          : "") +
        "delete from tj_challenge where device in (" +
        devices +
        ");" +
        "delete from tj_idempotency where key_hash in ('" +
        keys.join("','") +
        "');",
    );
    fs.unlinkSync("target/check.sql");
  })
  .catch((e) => {
    console.error(e.message);
    process.exitCode = 1;
  });
