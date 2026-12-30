// 将 B 组接口定义合并进 contract.json（幂等，可重复执行）
const fs = require('fs');
const contractPath = 'src/main/resources/contract.json';
const c = JSON.parse(fs.readFileSync(contractPath, 'utf8'));
const ops = JSON.parse(fs.readFileSync('target/bops/ops.json', 'utf8'));
// schemas
const raw = fs.readFileSync('target/bops/schemasB.txt', 'utf8');
const parts = raw.split(/^### /m).slice(1);
let added = 0;
for (const part of parts) {
  const nl = part.indexOf('\n');
  const name = part.slice(0, nl).trim();
  const json = part.slice(nl + 1).trim().split(/\n### /)[0];
  try {
    const s = JSON.parse(json);
    if (!(name in c.schemas)) { c.schemas[name] = s; added++; }
  } catch (e) { console.error('schema parse fail', name, e.message); }
}
const noKey = new Set(['searchPois','nearbyPois','getRoute','recommend','getUploadState','getMaterial','previewNav','readNav']);
for (const [op, o] of Object.entries(ops)) {
  const ext = o.ext || {};
  const rule = { params: (o.params || []).filter(p => p.in !== 'path').map(p => ({in:'query',name:p.name,required:!!p.required,schema:p.schema,description:p.description||'',example:p.example})), write: !noKey.has(op) && ['POST','PUT','DELETE','PATCH'].includes(o.method), access: ext['x-access'] || '正式用户令牌', method:o.method, path:o.path, summary:o.summary };
  if (o.rb) rule.schema = typeof o.rb === 'string' ? JSON.parse(o.rb) : o.rb;
  c[op] = rule;
}
fs.writeFileSync(contractPath, JSON.stringify(c, null, 2));
console.log('merged schemas added', added, 'ops', Object.keys(ops).length, 'total keys', Object.keys(c).length);
