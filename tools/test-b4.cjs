const fs = require("fs");
const assert = require("assert/strict");
const crypto = require("crypto");
const base = "http://127.0.0.1:8091";
const env = JSON.parse(fs.readFileSync("http-client.private.env.json", "utf8")).local;
const token = env.access;
const device = "idea-local";
const idem = () => crypto.randomUUID().replaceAll("-", "");
const md5 = (b) => crypto.createHash("md5").update(b).digest("hex");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const nowSec = () => Math.floor(Date.now() / 1000);

async function call(method, path, body, opts = {}) {
  const headers = { Authorization: "Bearer " + token, "X-Device-Id": device, "X-Client": "local-1", "X-Request-Id": idem(), "Content-Type": "application/json" };
  if (opts.idem) headers["Idempotency-Key"] = opts.idem;
  const res = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const json = await res.json();
  return { status: res.status, ...json };
}
const ok = (r, label) => {
  assert.equal(r.code, 0, label + " -> HTTP " + r.status + " " + JSON.stringify(r).slice(0, 500));
  return r.data;
};
const expectCode = (r, code, label) => {
  assert.equal(r.code, code, label + " -> " + JSON.stringify(r).slice(0, 300));
  assert.notEqual(r.status, 200, label + " should be an error status");
  console.log("PASS", label, "-> HTTP " + r.status + " code " + r.code + " " + r.message);
};
async function poll(taskId, label) {
  for (let i = 0; i < 80; i++) {
    const t = ok(await call("GET", "/tasks/" + taskId), label + " getTask");
    if (["succeeded", "failed", "cancelled", "timeout"].includes(t.status)) return t;
    await sleep(250);
  }
  throw new Error(label + " timeout waiting task " + taskId);
}

// ---- tiny fixtures (same strategy as test-b3: real uploaded files) ----
const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==", "base64");
function mp4(size) {
  const b = Buffer.alloc(size);
  const head = Buffer.from([0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x6d, 0x70, 0x34, 0x32, 0, 0, 0, 0, 0x6d, 0x70, 0x34, 0x32, 0x69, 0x73, 0x6f, 0x6d]);
  head.copy(b, 0);
  for (let i = head.length; i < size; i++) b[i] = (i * 31 + 7) & 0xff;
  return b;
}
const MP3 = Buffer.concat([Buffer.from("ID3\x03\x00\x00\x00\x00\x00\x10", "binary"), Buffer.from(Array.from({ length: 96 }, (_, i) => (i * 13 + 5) & 0xff))]);
async function putPart(part, buf) {
  const res = await fetch(part.putUrl, { method: "PUT", headers: part.headers, body: buf });
  assert.equal(res.status, 200, "PUT part " + res.status);
  return res.headers.get("etag");
}
async function upload(tid, type, ext, mime, buf) {
  const tk = ok(await call("POST", "/material-uploads", { tripId: tid, type, ext, mimeType: mime, size: buf.length, purpose: "library" }, { idem: idem() }), "ticket " + ext);
  const receipts = [];
  for (const part of tk.parts) {
    const chunk = buf.subarray(part.offset, part.offset + part.size);
    receipts.push({ partNumber: part.partNumber, etag: await putPart(part, chunk) });
  }
  return ok(await call("POST", "/material-uploads/complete", { tripId: tid, uploadId: tk.uploadId, key: tk.key, type, size: buf.length, parts: receipts }, { idem: idem() }), "confirm " + ext);
}

(async () => {
  const trip = ok(await call("POST", "/trips", { destination: "大理", days: 2, preferences: ["慢游", "古城"], travelers: 2 }, { idem: idem() }), "createTrip");
  const tid = trip.tripId;
  console.log("TRIP", tid, "travelers=2 version=" + trip.version);
  const me0 = ok(await call("GET", "/me"), "me");
  assert.ok(["warm", "frugal", "concise"].includes(me0.replyStyle), "default replyStyle");
  let led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger0");
  assert.equal(led.totalMinor, 0);

  // ---------- 16.1 plain save stays save, never auto-books a spend ----------
  const saveReq = { tripId: tid, clientMessageId: idem(), text: "今天去了洱海，风很大，打车38元", recordedAt: nowSec() };
  const saveKey = idem();
  const sv = ok(await call("POST", "/assistant/messages", saveReq, { idem: saveKey }), "plain save");
  assert.equal(sv.intent, "save"); assert.equal(sv.recordState, "pending");
  assert.equal(sv.message.role, "assistant"); assert.equal(sv.message.intent, "save");
  assert.equal(sv.message.recordId, sv.message.recordId); assert.ok(sv.message.recordId);
  assert.ok(sv.inputMessageId && sv.replyStyle);
  const sv2 = ok(await call("POST", "/assistant/messages", saveReq, { idem: saveKey }), "save replay");
  assert.equal(sv2.message.messageId, sv.message.messageId);
  let ex = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses0");
  assert.equal(ex.total, 0, "plain record with a price must not create an expense");
  led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger1"); assert.equal(led.totalMinor, 0);
  console.log("PASS 16.1 plain save/replay -> save, pending record, ledger untouched (38元 not auto-booked)");

  // upload real media for visual/audio findings
  const img = await upload(tid, "image", "png", "image/png", PNG);
  const aud = await upload(tid, "audio", "mp3", "audio/mpeg", MP3);
  const r1 = sv.message.recordId;
  const r2resp = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "大理古城的夜晚很安静，适合慢慢走" }, { idem: idem() }), "save r2");
  const r2 = r2resp.message.recordId;
  const r3resp = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "录一段风声", mediaIds: [aud.materialId], recordedAt: nowSec() }, { idem: idem() }), "save r3 audio");
  const r3 = r3resp.message.recordId;
  const r4resp = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "拍了一张洱海边的照片", mediaIds: [img.materialId], recordedAt: nowSec() }, { idem: idem() }), "save r4 image");
  const r4 = r4resp.message.recordId;
  assert.equal(r3resp.intent, "save"); assert.equal(r4resp.intent, "save");
  console.log("PASS saved 4 records (text / text / audio / image) via sendMessage");

  // ---------- style intent ----------
  const st = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "以后请用简洁客观的风格回复我" }, { idem: idem() }), "style concise");
  assert.equal(st.intent, "style"); assert.equal(st.replyStyle, "concise"); assert.equal(st.message.intent, "style");
  let me = ok(await call("GET", "/me"), "me style"); assert.equal(me.replyStyle, "concise");
  const sf = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "切换成理性节约的风格" }, { idem: idem() }), "style frugal");
  assert.equal(sf.intent, "style"); assert.equal(sf.replyStyle, "frugal");
  const sw = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "还是用暖心陪伴的风格吧" }, { idem: idem() }), "style warm");
  assert.equal(sw.intent, "style"); assert.equal(sw.replyStyle, "warm");
  me = ok(await call("GET", "/me"), "me style2"); assert.equal(me.replyStyle, "warm");
  console.log("PASS 16.1 style -> concise / frugal / warm persisted in profile");

  // ---------- expense: pending -> confirm+supplement -> booked (one ledger row only) ----------
  const expReq = { tripId: tid, clientMessageId: idem(), text: "记账：今天打车38元" };
  const expKey = idem();
  const ep = ok(await call("POST", "/assistant/messages", expReq, { idem: expKey }), "expense pending");
  assert.equal(ep.intent, "expense"); assert.equal(ep.recordState, "pending");
  assert.ok(ep.pending && ep.pending.commandId, "pending commandId");
  assert.deepEqual(ep.pending.missingFields, ["splitMode"]);
  assert.ok(ep.message.text.includes("分摊") || ep.message.text.includes("个人承担"), "asks who splits: " + ep.message.text);
  assert.ok(Array.isArray(ep.message.mediaIds) && ep.message.role === "assistant");
  assert.equal(ep.pending.commandId, ok(await call("POST", "/assistant/messages", expReq, { idem: expKey }), "pending replay").pending.commandId);
  ex = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses pending");
  assert.equal(ex.total, 0, "pending command must not write an expense");
  console.log("PASS 16.1 expense pending", ep.pending.commandId, "missing=" + ep.pending.missingFields, "ask=" + ep.message.text);

  const cmd1 = ep.pending.commandId;
  const deKey = idem();
  const decBody = { decision: "confirm", supplement: "两人均摊" };
  const booked = ok(await call("POST", `/assistant/commands/${cmd1}/decision`, decBody, { idem: deKey }), "confirm expense");
  assert.equal(booked.intent, "expense"); assert.equal(booked.recordState, "booked");
  assert.equal(booked.target, "ledger"); assert.ok(booked.targetId); assert.ok(booked.inputMessageId);
  assert.equal(booked.message.role, "assistant"); assert.equal(booked.message.targetId, booked.targetId);
  assert.equal(booked.replyStyle, "warm");
  const replayDec = ok(await call("POST", `/assistant/commands/${cmd1}/decision`, decBody, { idem: deKey }), "confirm replay");
  assert.equal(replayDec.targetId, booked.targetId);
  ex = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses booked");
  assert.equal(ex.total, 1, "exactly one expense after confirm+replay");
  const e1 = ex.list[0];
  assert.equal(e1.expenseId, booked.targetId); assert.equal(e1.amountMinor, 3800); assert.equal(e1.currency, "CNY");
  assert.equal(e1.category, "transport"); assert.equal(e1.splitMode, "equal"); assert.equal(e1.splitCount, 2); assert.equal(e1.source, "assistant");
  led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger booked");
  assert.equal(led.totalMinor, 3800); assert.equal(led.perPersonMinor, 1900); assert.equal(led.travelers, 2);
  expectCode(await call("POST", `/assistant/commands/${cmd1}/decision`, decBody, { idem: idem() }), 61002, "confirm already-done command with new key");
  assert.equal(ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses after dup").total, 1);
  console.log("PASS 16.3 confirm+supplement -> booked", booked.targetId, "3800分 equal/2, replay idempotent, second confirm 61002");

  // ---------- expense: cancel has no side effect ----------
  const eb = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "记账：昨天住宿花了500元" }, { idem: idem() }), "expense pending B");
  assert.equal(eb.recordState, "pending"); assert.ok(eb.pending.commandId);
  const cb = ok(await call("POST", `/assistant/commands/${eb.pending.commandId}/decision`, { decision: "cancel" }, { idem: idem() }), "cancel expense");
  assert.equal(cb.intent, "expense"); assert.equal(cb.message.role, "assistant"); assert.ok(cb.inputMessageId);
  assert.notEqual(cb.recordState, "booked"); assert.ok(!cb.targetId);
  assert.equal(ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses after cancel").total, 1);
  led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger after cancel"); assert.equal(led.totalMinor, 3800);
  expectCode(await call("POST", `/assistant/commands/${eb.pending.commandId}/decision`, { decision: "confirm", supplement: "个人承担" }, { idem: idem() }), 61002, "confirm a cancelled command");
  console.log("PASS 16.3 cancel -> no ledger change, later confirm 61002");

  // ---------- expense: supplement still ambiguous -> ask again, still no write; then complete ----------
  const ec = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "记一笔：吃饭花了65元" }, { idem: idem() }), "expense pending C");
  assert.equal(ec.recordState, "pending"); assert.ok(ec.pending.commandId);
  const cmdC = ec.pending.commandId;
  const partial = ok(await call("POST", `/assistant/commands/${cmdC}/decision`, { decision: "confirm", supplement: "AA制吧" }, { idem: idem() }), "supplement still missing splitCount");
  assert.ok(partial.pending && partial.pending.commandId === cmdC, "same pending command");
  assert.deepEqual(partial.pending.missingFields, ["splitCount"]);
  assert.notEqual(partial.recordState, "booked");
  assert.ok(partial.message.text.includes("几人"), "asks how many people: " + partial.message.text);
  assert.equal(ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses still 1").total, 1, "ambiguous supplement must not book");
  const finalBook = ok(await call("POST", `/assistant/commands/${cmdC}/decision`, { decision: "confirm", supplement: "我们两个人均摊" }, { idem: idem() }), "supplement complete");
  assert.equal(finalBook.recordState, "booked"); assert.ok(finalBook.targetId);
  ex = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses 2");
  assert.equal(ex.total, 2);
  const e2 = ex.list.find((x) => x.expenseId === finalBook.targetId);
  assert.equal(e2.amountMinor, 6500); assert.equal(e2.category, "food"); assert.equal(e2.splitMode, "equal"); assert.equal(e2.splitCount, 2);
  led = ok(await call("GET", `/trips/${tid}/ledger`), "ledger 2"); assert.equal(led.totalMinor, 10300); assert.equal(led.perPersonMinor, 5150);
  expectCode(await call("POST", `/assistant/commands/${cmdC}/decision`, { decision: "confirm" }, { idem: idem() }), 61002, "confirm third command again");
  console.log("PASS 16.3 ambiguous supplement keeps pending + re-asks; full supplement books once", finalBook.targetId, "ledger total=" + led.totalMinor);

  // ---------- 17.1 organize via assistant command ----------
  const orgReq = { tripId: tid, clientMessageId: idem(), text: "帮我整理今天的记录" };
  const orgReply = ok(await call("POST", "/assistant/messages", orgReq, { idem: idem() }), "organize intent");
  assert.equal(orgReply.intent, "organize"); assert.equal(orgReply.recordState, "processing");
  assert.equal(orgReply.target, "organization"); assert.ok(orgReply.task && orgReply.task.taskId);
  assert.ok(orgReply.message.taskId === orgReply.task.taskId);
  const orgTaskId = orgReply.task.taskId;
  const cmId = orgReply.inputMessageId;
  // duplicate commandMessageId on 17.1 returns the same task, even before polling
  const dupAck = ok(await call("POST", `/trips/${tid}/organizations`, { commandMessageId: cmId, scope: "trip" }, { idem: idem() }), "organize dedupe by commandMessageId");
  assert.equal(dupAck.taskId, orgTaskId); assert.equal(dupAck.taskType, "organize");
  const ot = await poll(orgTaskId, "organize");
  assert.equal(ot.status, "succeeded", JSON.stringify(ot).slice(0, 500));
  assert.equal(ot.progress, 100); assert.equal(ot.processed, 4); assert.equal(ot.total, 4); assert.equal(ot.etaSec, 0); assert.equal(ot.errorCode, null);
  const org = ot.result.organizeResult;
  assert.ok(org.batchId); assert.equal(org.status, "complete"); assert.equal(org.version, 1); assert.deepEqual(org.failures, []);
  assert.equal(org.groups.length, 5);
  const counts = Object.fromEntries(org.groups.map((g) => [g.category, g.count]));
  assert.deepEqual(counts, { places: 3, observations: 4, audio: 1, visual: 1, expenses: 1 });
  console.log("PASS 17.1 organize task", orgTaskId, "batch=" + org.batchId, JSON.stringify(counts));
  const batch = ok(await call("GET", `/organizations/${org.batchId}`), "getBatch");
  assert.equal(batch.batchId, org.batchId); assert.equal(batch.status, "complete"); assert.equal(batch.version, 1); assert.deepEqual(batch.failures, []);
  assert.deepEqual(Object.fromEntries(batch.groups.map((g) => [g.category, g.count])), counts);
  // source records kept, pending expense never auto-booked
  const recs = ok(await call("GET", `/trips/${tid}/records?pageSize=50`), "records after organize");
  assert.equal(recs.total, 4);
  for (const rid of [r1, r2, r3, r4]) {
    const rec = recs.list.find((x) => x.recordId === rid);
    assert.ok(rec, "record kept " + rid); assert.equal(rec.status, "organized"); assert.equal(rec.version, 1);
  }
  ex = ok(await call("GET", `/trips/${tid}/expenses?pageSize=20`), "expenses after organize");
  assert.equal(ex.total, 2, "organize must not post the pending taxi finding into ledger");
  const items = ok(await call("GET", `/organizations/${org.batchId}/items?pageSize=50`), "findings");
  assert.equal(items.total, 10);
  const expFinding = items.list.find((f) => f.category === "expenses");
  assert.ok(expFinding.pending && expFinding.pending.commandId, "expense finding stays pending"); assert.ok(!expFinding.expenseId);
  const audioFinding = items.list.find((f) => f.category === "audio");
  assert.deepEqual(audioFinding.mediaIds, [aud.materialId]);
  const visualFinding = items.list.find((f) => f.category === "visual");
  assert.deepEqual(visualFinding.mediaIds, [img.materialId]);
  assert.ok(items.list.some((f) => f.category === "places" && f.poiId), "place finding links a POI");
  console.log("PASS 17.2 getBatch/items consistent; records kept; audio/visual linked; pending expense not booked");

  // organize errors
  const ordinaryMsg = await call("GET", `/trips/${tid}/messages?pageSize=50`);
  const ordinary = ok(ordinaryMsg, "history").list.find((m) => m.role === "user" && m.text.startsWith("今天去了洱海"));
  assert.ok(ordinary, "ordinary user message exists");
  expectCode(await call("POST", `/trips/${tid}/organizations`, { commandMessageId: ordinary.messageId, scope: "trip" }, { idem: idem() }), 61001, "organize without explicit instruction");
  console.log("PASS 17.1 errors 61001");

  // ---------- 61004: organizing an empty trip fails the task without side effects ----------
  const trip2 = ok(await call("POST", "/trips", { destination: "丽江", days: 1, preferences: ["慢游"], travelers: 1 }, { idem: idem() }), "createTrip2");
  const tid2 = trip2.tripId;
  const clr = ok(await call("POST", "/assistant/messages", { tripId: tid2, clientMessageId: idem(), text: "帮我写手帐" }, { idem: idem() }), "generate before organize");
  assert.equal(clr.intent, "clarify"); assert.ok(clr.message.text.includes("整理"), "guides to organize first: " + clr.message.text);
  expectCode(await call("POST", "/assistant/messages", { tripId: tid2, clientMessageId: idem(), text: "帮我整理一下" }, { idem: idem() }), 61004, "organize on empty trip");
  assert.equal(ok(await call("GET", `/trips/${tid2}/records`), "empty records").total, 0);
  console.log("PASS 16.1 generate before any batch -> clarify; 17.1 organize with no matching records -> 61004, no task created");

  // generate intent after a succeeded organize batch exists -> guides to generation page
  const genFromChat = ok(await call("POST", "/assistant/messages", { tripId: tid, clientMessageId: idem(), text: "帮我写手帐" }, { idem: idem() }), "generate intent");
  assert.equal(genFromChat.intent, "generate"); assert.equal(genFromChat.target, "journal"); assert.equal(genFromChat.recordState, "organized");
  assert.ok(genFromChat.message.text.includes("生成"), "points to generation step: " + genFromChat.message.text);
  console.log("PASS 16.1 generate after batch -> intent generate, target journal, recordState organized");

  // ---------- 18.1 previewDraft -> 18.2 generateDraft ----------
  const pvReq = { batchId: org.batchId, version: 1, includeExpenses: true, templateId: "tpl_clean", templateVersion: 1 };
  const draft = ok(await call("POST", `/trips/${tid}/journal-previews`, pvReq, { idem: idem() }), "previewDraft");
  assert.ok(draft.draftId); assert.ok(draft.expireAt > nowSec()); assert.ok(Array.isArray(draft.sourceBatchIds) && draft.sourceBatchIds.includes(org.batchId));
  assert.equal(draft.content.tripId, tid); assert.equal(draft.content.templateId, "tpl_clean"); assert.ok(Array.isArray(draft.content.blocks) && draft.content.blocks.length > 4);
  assert.ok(draft.content.blocks.some((b) => b.type === "image" && b.materialId === img.materialId));
  assert.ok(draft.content.blocks.some((b) => b.type === "audio" && b.materialId === aud.materialId));
  assert.ok(draft.content.blocks.some((b) => b.type === "expense"));
  console.log("PASS 18.1 previewDraft", draft.draftId, "blocks=" + draft.content.blocks.length);

  const genBody = { draftId: draft.draftId, decision: "confirmed" };
  const genKey = idem();
  const gAck = ok(await call("POST", `/trips/${tid}/journal-generations`, genBody, { idem: genKey }), "generateDraft");
  assert.equal(gAck.taskType, "journal"); assert.ok(gAck.taskId);
  const gReplay = ok(await call("POST", `/trips/${tid}/journal-generations`, genBody, { idem: genKey }), "generateDraft replay");
  assert.equal(gReplay.taskId, gAck.taskId);
  const gDup = ok(await call("POST", `/trips/${tid}/journal-generations`, genBody, { idem: idem() }), "generateDraft dedupe draftId");
  assert.equal(gDup.taskId, gAck.taskId, "same draft never starts a second journal task");
  const gt = await poll(gAck.taskId, "journal");
  assert.equal(gt.status, "succeeded", JSON.stringify(gt).slice(0, 500));
  assert.equal(gt.progress, 100); assert.equal(gt.processed, 1); assert.equal(gt.total, 1); assert.equal(gt.etaSec, 0); assert.equal(gt.errorCode, null);
  const jr = gt.result.journalResult;
  assert.ok(jr.draftId && jr.draftId !== draft.draftId, "new final draftId");
  assert.equal(jr.content.draftId, jr.draftId); assert.equal(jr.content.tripId, tid);
  // DeepSeek may polish the title/observation text in place; structure must stay the same.
  assert.ok(typeof jr.content.title === "string" && jr.content.title.trim().length > 0);
  assert.deepEqual(jr.content.blocks.map((b) => [b.blockId, b.type]), draft.content.blocks.map((b) => [b.blockId, b.type]));
  assert.equal(jr.content.blocks.length, draft.content.blocks.length); assert.ok(jr.expireAt > nowSec());
  assert.deepEqual(jr.sourceBatchIds, draft.sourceBatchIds);
  console.log("PASS 18.2 generateDraft task", gAck.taskId, "-> final draftId", jr.draftId, "title=" + jr.content.title);

  // Save the generated content through 12.2 as a brand new journal
  const savedJournal = ok(await call("POST", "/journals", jr.content, { idem: idem() }), "createJournal from journalResult.content");
  assert.ok(savedJournal.journalId); assert.equal(savedJournal.version, 1); assert.equal(savedJournal.blockCount, jr.content.blocks.length);
  const gj = ok(await call("GET", `/journals/${savedJournal.journalId}`), "getJournal");
  assert.equal(gj.journalId, savedJournal.journalId); assert.equal(gj.version, 1); assert.equal(gj.blocks.length, jr.content.blocks.length);
  assert.equal(gj.title, jr.content.title);
  console.log("PASS 12.2 saved journal from journalResult", savedJournal.journalId, "blocks=" + savedJournal.blockCount);

  expectCode(await call("POST", `/trips/${tid}/journal-generations`, { draftId: draft.draftId, decision: "maybe" }, { idem: idem() }), 10001, "generateDraft invalid decision");

  // ---------- stale source version: edit an expense after preview -> journal task fails 61003 ----------
  const preview2 = ok(await call("POST", `/trips/${tid}/journal-previews`, pvReq, { idem: idem() }), "previewDraft again");
  const staleDraft = preview2.draftId;
  const editBody = { amountMinor: e1.amountMinor, currency: e1.currency, category: e1.category, occurredAt: e1.occurredAt, note: e1.note + "（改）", splitMode: e1.splitMode, splitCount: e1.splitCount, version: e1.version };
  const edited = ok(await call("PUT", `/expenses/${e1.expenseId}`, editBody, { idem: idem() }), "editExpense bumps source version");
  assert.equal(edited.version, e1.version + 1);
  // editing an expense invalidates the preview draft -> 18.2 reports source version stale (61003)
  expectCode(await call("POST", `/trips/${tid}/journal-generations`, { draftId: staleDraft, decision: "confirmed" }, { idem: idem() }), 61003, "generateDraft after source edit invalidated the draft");
  expectCode(await call("POST", `/trips/${tid}/journal-generations`, { draftId: "draft_does_not_exist", decision: "confirmed" }, { idem: idem() }), 61003, "generateDraft unknown draft");
  console.log("PASS 18.2 stale/invalidated or unknown draft -> 61003, no journal task");

  // fresh preview after the edit works again
  const preview3 = ok(await call("POST", `/trips/${tid}/journal-previews`, pvReq, { idem: idem() }), "fresh preview after edit");
  const g3 = ok(await call("POST", `/trips/${tid}/journal-generations`, { draftId: preview3.draftId, decision: "confirmed" }, { idem: idem() }), "generate from fresh draft");
  const g3t = await poll(g3.taskId, "fresh journal");
  assert.equal(g3t.status, "succeeded", JSON.stringify(g3t).slice(0, 400));
  assert.ok(g3t.result.journalResult.draftId !== preview3.draftId);
  console.log("PASS 18.2 fresh preview after edit succeeds ->", g3t.result.journalResult.draftId);

  console.log("ALL B4 TESTS PASSED trip=" + tid);
})().catch((e) => { console.error("FAIL", e.stack || e.message); process.exitCode = 1; });
