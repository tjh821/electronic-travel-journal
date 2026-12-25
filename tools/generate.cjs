// 一次性脚手架生成器：仅用于最初搭建。重跑会覆盖已手工扩展的认证接口、contract.json 与 schema.sql，勿直接执行。
const fs = require("fs"),
  a = require("../a.json"),
  root = "src/main/java/com/traveljournal/",
  res = "src/main/resources/";
const tables =
  "profile consent trip budget expense message record receipt journal task material batch finding draft sample track publication post reaction report plan poi".split(
    " ",
  );
let sql =
  "CREATE DATABASE IF NOT EXISTS travel_journal_p0 CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;\nUSE travel_journal_p0;\n";
for (let t of tables)
  sql += `
CREATE TABLE IF NOT EXISTS tj_${t} (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;
`;
sql += `CREATE TABLE IF NOT EXISTS tj_session (
 access_hash CHAR(64) PRIMARY KEY, refresh_hash CHAR(64) UNIQUE, account_id VARCHAR(128) NOT NULL,
 device VARCHAR(128) NOT NULL, identity_type VARCHAR(12) NOT NULL, expires BIGINT, refresh_expires BIGINT);
CREATE TABLE IF NOT EXISTS tj_idempotency (
 key_hash CHAR(64) PRIMARY KEY, fingerprint CHAR(64) NOT NULL, response JSON, expires BIGINT NOT NULL);
`;
fs.writeFileSync(res + "db/schema.sql", sql);
let groups = {},
  spec = { schemas: a.components.schemas, errors: {} };
for (let [, code, status, msg] of fs
  .readFileSync("tools/spec.md", "utf8")
  .matchAll(/^\| (\d{5}) \| (\d+) \| ([^|]+)\|/gm))
  spec.errors[code] = [+status, msg.trim()];
let i = 0;
for (let [path, p] of Object.entries(a.paths))
  for (let [m, o] of Object.entries(p)) {
    let group = [
      "user",
      "trip",
      "assistant",
      "ledger",
      "notebook",
      "task",
      "upload",
      "organization",
      "guide",
      "community",
    ][[7, 15, 20, 26, 32, 35, 40, 45, 49, 52].findIndex((n) => i < n)];
    i++;
    let name = group[0].toUpperCase() + group.slice(1),
      op = o.operationId;
    spec[op] = {
      schema: o.requestBody?.content["application/json"].schema,
      params: o.parameters.filter((x) => x.in === "query"),
      write: o.parameters.some((x) => x.$ref?.endsWith("Idempotency-Key")),
      access: o["x-access"],
    };
    (groups[group] ??= []).push(`/** ${o.summary} */
@RequestMapping(path="${path}",method=RequestMethod.${m.toUpperCase()})
public Object ${op}(HttpServletRequest request,@PathVariable Map<String,String> path,@RequestBody(required=false) JsonNode body){
return api.execute("${op}",request,path,body,c->new ${name}Service(c${group === "user" ? ", sessions" : ""}).${op}());
}`);
  }
for (let [group, methods] of Object.entries(groups)) {
  let name = group[0].toUpperCase() + group.slice(1);
  fs.mkdirSync(root + group + "/controller", { recursive: true });
  fs.mkdirSync(root + group + "/service", { recursive: true });
  fs.writeFileSync(
    root + group + "/controller/" + name + "Controller.java",
    `package com.traveljournal.${group}.controller;
import com.traveljournal.common.Api;
import com.traveljournal.${group}.service.${name}Service;
${group === "user" ? "import com.traveljournal.user.service.SessionService;" : ""}
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
@RestController public class ${name}Controller{
private final Api api;
${group === "user" ? "private final SessionService sessions; public UserController(Api api, SessionService sessions){this.api=api;this.sessions=sessions;}" : `public ${name}Controller(Api api){this.api=api;}`}
${methods.join("\n")}
}`,
  );
}
fs.writeFileSync(res + "contract.json", JSON.stringify(spec, null, 2));
