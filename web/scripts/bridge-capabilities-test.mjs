import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import vm from 'node:vm'
import ts from 'typescript'

// Actual page-side bridge: old hosts must not advertise a write flow they cannot perform.
const source=readFileSync(new URL('../src/lib/extension.ts',import.meta.url),'utf8')
const compiled=ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText
const origin = 'https://youcloud.inkerror67.workers.dev'

function createBridge(helperVersion = '1.2.0') {
  const listeners = new Map()
  const exports = {}
  const page = {
    postMessage(msg) {
      if (msg?.yc === 'page' && msg.kind === 'call' && msg.name === 'helper') {
        queueMicrotask(() =>
          listeners.get('message')?.({
            source: page,
            origin,
            data: { yc: 'ext', kind: 'response', id: msg.id, value: helperVersion ? { version: helperVersion, os: 'windows' } : null },
          }),
        )
      }
    },
  }
  vm.runInNewContext(compiled, {
    exports,
    require: (id) => {
      if (id.includes('i18n')) return { tr: (s) => s }
      if (id.endsWith('manifest.json')) return { version: '0.11.0' }
      if (id.endsWith('version.json')) return { version: '1.2.0' }
      throw new Error(id)
    },
    addEventListener: (type, fn) => listeners.set(type, fn),
    window: page,
    location: { origin },
    document: { documentElement: { dataset: {} } },
    setTimeout,
    clearTimeout,
    Response,
    URL,
    Uint8Array,
  })
  const hello = (data, source = page, from = origin) =>
    listeners.get('message')({ source, origin: from, data: { yc: 'ext', kind: 'hello', ...data } })
  return { exports, hello }
}

const { exports, hello } = createBridge('1.2.0')
hello({ version: '0.8.0' })
assert.equal(exports.soundCloudWrites(), false)
assert.equal(exports.spotifySupported(), false)
assert.equal(await exports.hostVideoStreams(), false)
hello({ version: '0.9.2' })
assert.equal(exports.soundCloudWrites(), true, 'extension 0.9 implements same-page writes')
assert.equal(exports.spotifySupported(), false)
hello({ version: '0.10.0' })
assert.equal(exports.spotifySupported(), true, 'extension 0.10.0 supports Spotify auth')
assert.equal(await exports.hostVideoStreams(), false, 'extension 0.10.0 cannot pass video flag yet')
hello({ version: '0.10.0', host: 'masaki' })
assert.equal(exports.soundCloudWrites(), false, 'old Masaki has no page-write operation')
hello({ version: '0.11.0', host: 'masaki', capabilities: ['sc-page-writes'] })
assert.equal(exports.soundCloudWrites(), true, 'updated Masaki explicitly advertises the same contract')
assert.equal(exports.spotifySupported(), false, 'Masaki without sp-login capability does not advertise Spotify auth')
hello({ version: '0.12.0', host: 'masaki', capabilities: ['sc-page-writes', 'sp-login'] })
assert.equal(exports.spotifySupported(), true, 'Masaki 0.12.0 advertises sp-login capability')
assert.equal(await exports.hostVideoStreams(), false, 'Masaki 0.12.0 without yt-video capability does not advertise video streams')
hello({ version: '0.13.0', host: 'masaki', capabilities: ['sc-page-writes', 'sp-login', 'yt-video'] })
assert.equal(await exports.hostVideoStreams(), true, 'Masaki 0.13.0 advertises yt-video capability')
hello({ version: '0.11.0', host: 'masaki' })
assert.equal(exports.soundCloudWrites(), false, 'a version alone is not a capability declaration')
hello({ version: '0.11.0', host: 'masaki', capabilities: ['sc-page-writes', 'yt-video'] }, {}, origin)
assert.equal(exports.soundCloudWrites(), false, 'foreign sources cannot advertise a host capability')

// Extension 0.11.0 requires Helper >= 1.2.0 for yt-dlp video support.
const oldHelperBridge = createBridge('1.1.0')
oldHelperBridge.hello({ version: '0.11.0' })
assert.equal(await oldHelperBridge.exports.hostVideoStreams(), false, 'helper 1.1.0 lacks video flag')

const newHelperBridge = createBridge('1.2.0')
newHelperBridge.hello({ version: '0.11.0' })
assert.equal(await newHelperBridge.exports.hostVideoStreams(), true, 'extension 0.11.0 + helper 1.2.0 supports yt-dlp video streams')
console.log('Bridge capability negotiation: extension, helper, updated/old Masaki and foreign sources passed')
