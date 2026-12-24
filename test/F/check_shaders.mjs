// Validates the dumped GLSL ES 3.00 shaders with Khronos glslang (WebAssembly build, npm glslang-wasm).
// usage: node check_shaders.mjs <dir>   (needs: npm i glslang-wasm; GLSLANG_DIR may point to a folder that holds its node_modules)
import { createRequire } from 'module';
import fs from 'fs';
const dir = process.argv[2] || '/tmp/njf_shaders';
const { createGlslang } = await import((process.env.GLSLANG_DIR || '.') + '/node_modules/glslang-wasm/dist/index.js').catch(async () => await import('glslang-wasm'));
const g = await createGlslang();
let bad = 0;
for (const line of fs.readFileSync(dir + '/list.txt', 'utf8').trim().split('\n')) {
  const [name, stage] = line.split(' ');
  const src = fs.readFileSync(dir + '/' + name, 'utf8');
  const r = await g.check(src, { stage, name, client: 'none' });
  const errs = (r.diagnostics || []).filter(d => d.severity === 'error');
  console.log((errs.length ? 'FAIL ' : 'ok   ') + name + (r.diagnostics?.length ? '  ' + JSON.stringify(r.diagnostics) : ''));
  if (errs.length) bad++;
}
console.log(bad ? `${bad} shader(s) failed` : 'all shaders valid (GLSL ES 3.00, glslang 16.6.0)');
process.exit(bad ? 1 : 0);
