// Live DeepSeek integration checks for B4 text understanding.
// Requires the backend to be started with the DeepSeek key file (or DEEPSEEK_API_KEY).
const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const base = "http://127.0.0.1:8091";
const token = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local.access;
const idem = () => crypto.randomUUID().replaceAll("-", "");
const nowSec = () => Math.floor(Date.now() / 1000);

async function call(method, path, body, opts = {}) {
  const headers = { Authorization: "Bearer " + token, "X-Device-Id": "idea-local", "X-Client": "local-1", "X-Request-Id": idem(), "Content-Type": "application/json" };
  if (opts.idem) headers["Idempotency-Key"] = opts.idem;
  const res = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  return { status: res.status, ...(await res.json()) };
}
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> HTTP " + r.status + " " + JSON.stringify(r).slice(0, 500));
  return r.data;
};

(async () => {
  const trip = ok(await call("POST", "/trips", { destination: "大理", days: 2, preferences: ["慢游", "古城"], travelers: 4 }, { idem: idem() }), "createTrip");
  const tid = trip.tripId;
  console.log("TRIP", tid);

  // 1) Chinese-numeral amount is not parsed by the local regex, so a booked expense proves DeepSeek
  //    filled the missing amount explicitly stated by the user ("一百二十八块" = 12800 cents).
  const msg1 = { tripId: tid, clientMessageId: idem(), text: "记账：昨晚吃火锅，一共花了一百二十八块，我们四个人AA" };
  const r1 = ok(await call("POST", "/assistant/messages", msg1, { idem: idem() }), "deepseek expense extraction");
  console.log("reply1", JSON.stringify({ intent: r1.intent, recordState: r1.recordState, pending: r1.pending || null, text: r1.message.text }));
  assert.equal(r1.intent, "expense");
  assert.equal(r1.recordState, "booked", "DeepSeek should extract 12800 cents and book directly instead of asking for amount");
  assert.ok(r1.targetId);
  let exps = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses");
  assert.equal(exps.total, 1);
  let e1 = exps.list.find((e) => e.expenseId === r1.targetId);
  assert.equal(e1.amountMinor, 12800);
  assert.equal(e1.currency, "CNY");
  assert.equal(e1.category, "food");
  assert.equal(e1.splitMode, "equal");
  assert.equal(e1.splitCount, 4);
  const now = nowSec();
  assert.ok(e1.occurredAt > now - 3 * 86400 && e1.occurredAt < now - 6 * 3600, "昨晚 should resolve to roughly yesterday, got " + e1.occurredAt + " now=" + now);
  console.log("PASS DeepSeek analyze/extract -> booked 12800 CNY food equal/4, occurredAt resolved for 昨晚");

  // 2) Pending expense + supplementary text in Chinese numerals: local regex cannot get the amount,
  //    so only DeepSeek supplement extraction can complete the booking.
  const msg2 = { tripId: tid, clientMessageId: idem(), text: "记账：昨晚买纪念品" };
  const r2 = ok(await call("POST", "/assistant/messages", msg2, { idem: idem() }), "pending without amount");
  assert.equal(r2.recordState, "pending");
  assert.ok(r2.pending && r2.pending.commandId);
  assert.ok(r2.pending.missingFields.includes("amountMinor"));
  const cmdId = r2.pending.commandId;
  const dec = ok(await call("POST", `/assistant/commands/${cmdId}/decision`, { decision: "confirm", supplement: "一共一百二十八块，四个人均摊" }, { idem: idem() }), "supplement extraction");
  console.log("reply2", JSON.stringify({ intent: dec.intent, recordState: dec.recordState, pending: dec.pending || null, text: dec.message.text }));
  assert.equal(dec.intent, "expense");
  assert.equal(dec.recordState, "booked", "supplement should extract amount + split from natural Chinese");
  exps = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses2");
  assert.equal(exps.total, 2);
  const e2 = exps.list.find((e) => e.expenseId === dec.targetId);
  assert.equal(e2.amountMinor, 12800);
  assert.equal(e2.splitMode, "equal");
  assert.equal(e2.splitCount, 4);
  assert.equal(e2.source, "assistant");
  const led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger");
  assert.equal(led.totalMinor, 25600);
  console.log("PASS DeepSeek supplement extraction -> pending command booked 12800 CNY equal/4");

  // 3) Ambiguity guard: "AA" without a headcount must stay pending even if the model is chatty.
  const msg3 = { tripId: tid, clientMessageId: idem(), text: "记一笔：买水花了十二块，AA" };
  const r3 = ok(await call("POST", "/assistant/messages", msg3, { idem: idem() }), "ambiguous AA");
  assert.equal(r3.recordState, "pending");
  assert.ok(r3.pending.missingFields.includes("splitCount"), "missing count must be asked: " + JSON.stringify(r3.pending));
  console.log("PASS ambiguity guard -> AA without headcount remains pending (missing splitCount)");

  console.log("ALL DEEPSEEK TESTS PASSED trip=" + tid);
})().catch((e) => { console.error("FAIL", e.stack || e.message); process.exitCode = 1; });
