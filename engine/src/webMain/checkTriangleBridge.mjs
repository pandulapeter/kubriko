/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
// Dependency-free, deterministic checks for the JavaScript embedded in WasmTriangleBridge.kt:
// exact byte transfer, counts, untextured batches, memory growth, allocation failure and fallback.
// Run with: node engine/src/webMain/checkTriangleBridge.mjs
// See README.md beside this file for when to run it and what it cannot catch.
// This is not a substitute for visual testing on real GPU drivers.
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import vm from 'node:vm';

const kotlinSource = name => readFile(new URL(`./kotlin/com/pandulapeter/kubriko/implementation/${name}.kt`, import.meta.url), 'utf8');
// The bodies interpolate the Kotlin constant naming the module's memory, so substitute its value as the compiler does.
const memoryDeclaration = (await kotlinSource('KotlinWasmMemory')).match(/KOTLIN_WASM_MEMORY_JS\s*=\s*((?:"[^"]*"\s*\+?\s*)+)/);
assert.ok(memoryDeclaration);
const memoryExpression = [...memoryDeclaration[1].matchAll(/"([^"]*)"/g)].map(m => m[1]).join('');
const functions = [...(await kotlinSource('WasmTriangleBridge')).matchAll(/@JsFun\("""([\s\S]*?)"""\)/g)]
  .map(m => m[1].replaceAll('$KOTLIN_WASM_MEMORY_JS', memoryExpression));
assert.equal(functions.length, 2);
assert.ok(functions.every(f => !f.includes('$')));
const sourceMemory = new WebAssembly.Memory({initial: 32});
const targetMemory = new WebAssembly.Memory({initial: 32});
let hide, drawArgs, frees = 0, allocations = 0, failAllocation = false;
const warnings = [];
const fakeConsole = {warn: message => warnings.push(message)};
const context = vm.createContext({console: fakeConsole, wasmExports: {memory: sourceMemory}, globalThis: {
  addEventListener: (name, callback) => { assert.equal(name, 'pagehide'); hide = callback; },
}});
const create = vm.runInContext(`(${functions[0]})`, context);
const draw = vm.runInContext(`(${functions[1]})`, context);
assert.equal(create({}), null);
assert.match(warnings.pop(), /Skiko module/);
const native = {
  memory: targetMemory,
  malloc: () => { allocations++; return failAllocation ? 0 : 64; },
  free: () => { frees++; },
  org_jetbrains_skia_Canvas__1nDrawVertices: (canvas, mode, vertices, positions, colors, texture, indices, indexOffset, blendMode, paint) => {
    drawArgs = [canvas, mode, vertices, positions, colors, texture, indices, indexOffset, blendMode, paint];
  },
};
assert.equal(create({wasmExports: {...native, org_jetbrains_skia_Canvas__1nDrawVertices: () => {}}}), null);
assert.match(warnings.pop(), /drawVertices/);
context.globalThis.__kubrikoLegacyVertices = true;
assert.equal(create({wasmExports: native}), null);
assert.equal(warnings.length, 0);
delete context.globalThis.__kubrikoLegacyVertices;
const bridge = create({wasmExports: native});
assert.equal(warnings.length, 0);
for (const [vertices, indices, textured] of [[3,3,false],[37,69,true],[65535,65535,true],[3,3,false]]) {
  const colors = vertices * 8, texture = colors + vertices * 4;
  const indexOffset = texture + (textured ? vertices * 8 : 0);
  const bytes = indexOffset + indices * 2;
  const expected = new Uint8Array(bytes);
  for (let i = 0; i < bytes; i++) expected[i] = (i * 131 + 193) & 255;
  new Uint8Array(sourceMemory.buffer).set(expected, 128);
  assert.equal(draw(bridge,128,bytes,11,22,vertices,colors,textured?texture:-1,indices,indexOffset,13), true);
  assert.deepEqual(drawArgs, [11,0,vertices,64,64+colors,textured?64+texture:0,indices,64+indexOffset,13,22]);
  assert.deepEqual(new Uint8Array(targetMemory.buffer,64,bytes), expected);
  // Both memories can grow between draws; old typed-array views must not survive.
  sourceMemory.grow(1); targetMemory.grow(1);
}
assert.equal(allocations, 2);
hide();
assert.equal(bridge.pointer, 0);
failAllocation = true;
assert.equal(draw(bridge,128,42,11,22,3,24,-1,3,36,13), false);
failAllocation = false;
assert.equal(draw(bridge,128,42,11,22,3,24,-1,3,36,13), true);
assert.equal(frees, 2);

// Kotlin 2.5 imports the module's memory from importObject.intrinsics instead of exporting it through wasmExports.
const importedMemory = new WebAssembly.Memory({initial: 32});
const importContext = vm.createContext({importObject: {intrinsics: {memory: importedMemory}}, globalThis: {addEventListener: () => {}}});
const importedBridge = vm.runInContext(`(${functions[0]})`, importContext)({wasmExports: native});
new Uint8Array(importedMemory.buffer).set([1, 2, 3, 4, 5, 6], 256);
assert.equal(vm.runInContext(`(${functions[1]})`, importContext)(importedBridge,256,6,11,22,3,24,-1,3,0,13), true);
assert.deepEqual([...new Uint8Array(targetMemory.buffer,64,6)], [1, 2, 3, 4, 5, 6]);
// Without either layout there is no memory to copy from, so setup leaves drawing on the fallback.
assert.equal(vm.runInContext(`(${functions[0]})`, vm.createContext({console: fakeConsole, globalThis: {}}))({wasmExports: native}), null);
assert.match(warnings.pop(), /Kotlin module/);

console.log('PASS: WasmTriangleBridge byte/count/lifetime/fallback checks. Not full GPU equivalence.');
