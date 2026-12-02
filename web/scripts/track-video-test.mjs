// Unit tests for track video selection/parsing and headless Chromium E2E verification of
// Settings video/blur persistence + PlayerBackdrop across all 4 fullscreen player layouts.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'
import ts from 'typescript'
import { chromium } from 'playwright-core'
import { svelte } from '@sveltejs/vite-plugin-svelte'
import { createServer } from 'vite'

const rootDir = fileURLToPath(new URL('..', import.meta.url))

// ---------------------------------------------------------------------------------- Part A: Unit tests (VM)

function loadVideoModules(overrides = {}) {
  const tr = (s, ...args) => {
    let i = 0
    return String(s).replace(/%s/g, () => String(args[i++] ?? ''))
  }
  const netStub = {
    HttpError: class HttpError extends Error {
      constructor(status, body = '', url = '') {
        super(`HTTP ${status}`)
        this.status = status
        this.body = body
        this.url = url
      }
    },
    getJson: async (url) => (overrides.getJson ? overrides.getJson(url) : {}),
    getText: async () => '',
    postJson: async () => ({}),
    postForm: async () => ({}),
    request: async () => new Response('{}', { status: 200 }),
    at(value, ...path) {
      let current = value
      for (const step of path) {
        if (current == null) return undefined
        current = current[step]
      }
      return current
    },
  }
  const catalogStub = {
    artists: new Map(),
    sets: new Map(),
    tracks: new Map(),
    colorFor: () => '#888888',
    compact: (s) => s,
    putArtist: () => '',
    putSet: () => '',
    putTrack: () => '',
    set: () => null,
    track: () => null,
    artist: () => null,
  }
  const extStub = {
    extension: async () => null,
    extensionCall: async () => null,
    extensionHost: () => null,
    hostStream: async () => {
      throw new Error('unused')
    },
    hostStreams: async () => false,
    hostVideoStreams: async () => false,
    hostVideoStream: async () => {
      throw new Error('unused')
    },
    mediaRelay: () => true,
    ...overrides.extension,
  }
  const loaded = new Map()
  const transpile = (rel) => {
    const src = readFileSync(new URL(rel, import.meta.url), 'utf8').replace(/\bimport\.meta\.env\b/g, '({ DEV: false })')
    return ts.transpileModule(src, {
      fileName: rel,
      compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
    }).outputText
  }
  const run = (rel, extra = {}) => {
    if (loaded.has(rel)) return loaded.get(rel)
    const exports = {}
    const mod = { exports }
    const ctx = {
      exports,
      module: mod,
      console,
      URL,
      URLSearchParams,
      Response,
      Map,
      Set,
      Promise,
      setTimeout,
      clearTimeout,
      fetch: async () => new Response('{}', { status: 200 }),
      require: (id) => {
        if (id in extra) return extra[id]
        if (id.endsWith('/i18n.svelte') || id === './i18n.svelte') return { tr, i18n: { lang: 'ru' } }
        if (id.endsWith('/accounts.svelte') || id === './accounts.svelte') {
          return { accounts: { ya: null, yt: false, sc: null, sp: null }, yaToken: () => null }
        }
        if (id.endsWith('/catalog') || id === './catalog') return catalogStub
        if (id.endsWith('/net') || id === './net') return netStub
        if (id.endsWith('/extension') || id === './extension') return extStub
        if (id.endsWith('/md5') || id === './md5') return { md5: () => '0' }
        if (id === 'youtubei.js/web') return { Innertube: { create: async () => ({}) } }
        throw new Error(`Unexpected import ${id} in ${rel}`)
      },
    }
    vm.runInNewContext(transpile(rel), ctx, { filename: rel })
    loaded.set(rel, mod.exports)
    return mod.exports
  }

  const ya = run('../src/lib/services/yandex.ts')
  const yt = run('../src/lib/services/youtube.ts')
  const tv = run('../src/lib/trackVideo.ts', {
    './catalog': catalogStub,
    './services/spotify': { awaitYouTubeVideoId: async () => null },
    './services/yandex': ya,
    './services/youtube': yt,
  })
  return { ya, yt, tv }
}

{
  const { ya, yt, tv } = loadVideoModules()

  // 1. videoPositionFor
  assert.equal(tv.videoPositionFor({ segments: [] }, 42.5), 42.5)
  assert.equal(tv.videoPositionFor({ segments: [] }, -3), 0)
  const segs = [
    { trackStartMs: 5_000, videoStartMs: 12_000, durationMs: 20_000 },
    { trackStartMs: 30_000, videoStartMs: 40_000, durationMs: 15_000 },
  ]
  assert.equal(tv.videoPositionFor({ segments: segs }, 2), 9)
  assert.equal(tv.videoPositionFor({ segments: segs }, 10), 17)
  assert.equal(tv.videoPositionFor({ segments: segs }, 35), 45)

  // 2. yandexClipsIn
  const yaPayload = {
    blocks: [
      { entities: [{ clip: { id: 101, title: 'Neon', cover: { videoUrl: 'https://ya/1.mp4' } } }] },
      { nested: [{ clip: { id: 101, title: 'Neon Duplicate', cover: { videoUrl: 'https://ya/1.mp4' } } }, { clip: { id: 202, title: 'Drive', cover: { videoUrl: 'https://ya/2.mp4' } } }] },
    ],
  }
  const clips = ya.yandexClipsIn(yaPayload)
  assert.equal(clips.length, 2)
  assert.deepEqual(
    Array.from(clips, (c) => c.id),
    [101, 202],
  )

  // 3. pickVideoFormat
  const picked = yt.pickVideoFormat([
    { mimeType: 'audio/mp4; codecs="mp4a.40.2"', url: 'https://audio-only' },
    { mimeType: 'video/mp4; codecs="avc1.640028"', height: 1080, bitrate: 3_000_000, url: 'https://1080' },
    { mimeType: 'video/webm; codecs="vp9"', height: 720, bitrate: 1_800_000, url: 'https://720-webm' },
    { mimeType: 'video/mp4; codecs="avc1.4d401f"', height: 720, bitrate: 1_500_000, url: 'https://720-mp4' },
  ])
  assert.equal(picked?.url, 'https://720-mp4', 'Must prefer <= 720p MP4 format and skip audio-only')

  const noSmallMp4 = yt.pickVideoFormat([
    { mimeType: 'audio/webm', url: 'https://audio' },
    { mimeType: 'video/webm', height: 1080, url: 'https://1080-webm' },
  ])
  assert.equal(noSmallMp4?.url, 'https://1080-webm')
  assert.equal(yt.pickVideoFormat([{ mimeType: 'audio/mp4', url: 'https://audio' }]), null)

  // 4. parseMusicVideoFromNext (self OMV & paired wrapper + segmentMap)
  const selfOmv = yt.parseMusicVideoFromNext(
    {
      a: {
        playlistPanelVideoRenderer: {
          videoId: 'vid-omv',
          navigationEndpoint: {
            watchEndpoint: { watchEndpointMusicSupportedConfigs: { watchEndpointMusicConfig: { musicVideoType: 'MUSIC_VIDEO_TYPE_OMV' } } },
          },
        },
      },
    },
    'vid-omv',
  )
  assert.deepEqual(JSON.parse(JSON.stringify(selfOmv)), { videoId: 'vid-omv', segments: [], paired: true, itself: true })

  const paired = yt.parseMusicVideoFromNext(
    {
      wrap: {
        playlistPanelVideoWrapperRenderer: {
          primaryRenderer: { playlistPanelVideoRenderer: { videoId: 'song-1' } },
          counterpart: [
            {
              counterpartRenderer: { playlistPanelVideoRenderer: { videoId: 'mv-1' } },
              segmentMap: {
                segment: [{ primaryVideoStartTimeMilliseconds: '0', counterpartVideoStartTimeMilliseconds: '8500', durationMilliseconds: '180000' }],
              },
            },
          ],
        },
      },
    },
    'song-1',
  )
  assert.equal(paired?.videoId, 'mv-1')
  assert.equal(paired?.paired, true)
  assert.deepEqual(JSON.parse(JSON.stringify(paired?.segments)), [{ trackStartMs: 0, videoStartMs: 8500, durationMs: 180000 }])

  // 5. parseOfficialVideoFromSearch
  const row = (id, text, dur, mvType = 'MUSIC_VIDEO_TYPE_OMV') => ({
    musicResponsiveListItemRenderer: {
      playlistItemData: { videoId: id },
      overlay: {
        musicItemThumbnailOverlayRenderer: {
          content: {
            musicPlayButtonRenderer: {
              playNavigationEndpoint: {
                watchEndpoint: { watchEndpointMusicSupportedConfigs: { watchEndpointMusicConfig: { musicVideoType: mvType } } },
              },
            },
          },
        },
      },
      flexColumns: [
        { musicResponsiveListItemFlexColumnRenderer: { text: { runs: [{ text }] } } },
        { musicResponsiveListItemFlexColumnRenderer: { text: { runs: [{ text: `Artist · ${dur}` }] } } },
      ],
    },
  })
  const searchPayload = {
    contents: {
      tabbedSearchResultsRenderer: {
        tabs: [
          {
            tabRenderer: {
              content: {
                sectionListRenderer: {
                  contents: [
                    {
                      musicShelfRenderer: {
                        contents: [
                          row('bad-audio', 'Neon Horizon Official Audio', '3:20'),
                          row('bad-dur', 'Neon Horizon (Official Video)', '9:50'),
                          row('bad-type', 'Neon Horizon', '3:22', 'MUSIC_VIDEO_TYPE_ATV'),
                          row('good-mv', 'Neon Horizon (Official Music Video)', '3:25'),
                        ],
                      },
                    },
                  ],
                },
              },
            },
          },
        ],
      },
    },
  }
  const official = yt.parseOfficialVideoFromSearch(searchPayload, 'Neon Horizon', 200)
  assert.deepEqual(JSON.parse(JSON.stringify(official)), { videoId: 'good-mv', segments: [], paired: false })

  // 6. Yandex trackVideo skips 9:16 videoshots and uses horizontal artist-clips only
  {
    const mods = loadVideoModules({
      getJson: async (url) => {
        if (String(url).includes('artists/55/blocks/artist-clips')) {
          return { result: { blocks: [{ entities: [{ clip: { id: 303, title: 'Neon', cover: { videoUrl: 'https://ya/clip.mp4' } } }] }] } }
        }
        return {}
      },
    })
    const yaRes = await mods.ya.trackVideo({
      id: 'ya:t:1',
      service: 'ya',
      title: 'Neon',
      artists: [{ id: 'ya:a:55', name: 'A' }],
      duration: 180,
      color: '#000',
      ya: { trackId: '1', backgroundVideoUri: 'https://ya/vertical-9x16.mp4' },
    })
    assert.deepEqual(JSON.parse(JSON.stringify(yaRes)), { url: 'https://ya/clip.mp4', vertical: false, source: 'yandex-clip' })
  }

  // 7. YouTube videoStream resolves via hostVideoStream (yt-dlp) when supported
  {
    let asked = null
    const mods = loadVideoModules({
      extension: {
        extension: async () => '0.11.0',
        hostVideoStreams: async () => true,
        hostVideoStream: async (id, live) => {
          asked = { id, live }
          return { url: 'https://rr1---sn-ytdlp/videoplayback?expire=1999999999', expire: Date.now() + 3600_000, live: false }
        },
      },
    })
    const vs = await mods.yt.videoStream('ytdlp-vid-1', false)
    assert.deepEqual(asked, { id: 'ytdlp-vid-1', live: false })
    assert.deepEqual(JSON.parse(JSON.stringify(vs)), {
      url: 'https://rr1---sn-ytdlp/videoplayback?expire=1999999999',
      hls: false,
      bridge: false,
    })
  }

  console.log('Unit: videoPositionFor, yandexClipsIn, trackVideo horizontal clips, pickVideoFormat, parseMusicVideoFromNext, parseOfficialVideoFromSearch, hostVideoStream passed')
}

// ---------------------------------------------------------------------------------- Part B: Chromium E2E

const server = await createServer({
  configFile: false,
  root: rootDir,
  plugins: [svelte()],
  logLevel: 'error',
  server: { host: '127.0.0.1', port: 0 },
})
let browser
try {
  await server.listen()
  const address = server.httpServer.address()
  assert.ok(address && typeof address === 'object')
  const BASE = `http://127.0.0.1:${address.port}`

  browser = await chromium.launch({ headless: true })
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, reducedMotion: 'reduce' })
  await page.route('**/x/**', (route) => route.fulfill({ status: 200, contentType: 'application/json', body: '{}' }))
  await page.route('**/*supabase*/**', (route) => route.fulfill({ status: 200, contentType: 'application/json', body: '[]' }))
  await page.route('**/lrclib.net/**', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify([
        {
          syncedLyrics: [
            "[00:01.00] 'Cause what the fuck is going on?",
            '[00:05.00] She says I am too much at all',
            '[00:10.00] i dont like me either right now',
            '[00:15.00] Neon lights across the midnight floor',
            '[00:22.00] Driving fast through rain and chrome',
            '[00:30.00] No overlap between lyrics and poster title',
          ].join('\n'),
        },
      ]),
    }),
  )

  await page.goto(`${BASE}/#/settings`, { waitUntil: 'domcontentloaded' })
  await page.locator('[data-sec="look"]').waitFor({ timeout: 5000 })

  // Settings: video toggle, blur presets & source switches persistence across reload
  const videoSwitch = page.getByRole('switch', { name: 'Видео на фоне плеера' })
  await videoSwitch.scrollIntoViewIfNeeded()
  assert.equal(await videoSwitch.getAttribute('aria-checked'), 'true')
  assert.equal((await page.locator('.blur-badge').textContent())?.trim(), '14 px')

  await page.getByRole('button', { name: /Чётко · 0 px/ }).click()
  assert.equal((await page.locator('.blur-badge').textContent())?.trim(), '0 px')
  assert.equal(await page.evaluate(() => localStorage.getItem('yc.playerVideoBlur')), '0')

  const yaSwitch = page.getByRole('switch', { name: 'Клипы и отрывки Яндекс Музыки' })
  const ytSwitch = page.getByRole('switch', { name: 'Клипы с YouTube Music' })
  await yaSwitch.click()
  await ytSwitch.click()
  assert.equal(await page.evaluate(() => localStorage.getItem('yc.videoYandex')), 'false')
  assert.equal(await page.evaluate(() => localStorage.getItem('yc.videoYouTube')), 'false')
  await yaSwitch.click()
  await ytSwitch.click()

  await page.getByRole('button', { name: /Атмосфера · 30 px/ }).click()
  assert.equal(await page.evaluate(() => localStorage.getItem('yc.playerVideoBlur')), '30')

  await page.reload({ waitUntil: 'domcontentloaded' })
  await page.locator('.blur-badge').waitFor({ timeout: 5000 })
  assert.equal((await page.locator('.blur-badge').textContent())?.trim(), '30 px')

  // Generate offline playable WebM blob for real <video> rendering checks
  const blobOk = await page.evaluate(async () => {
    const canvas = document.createElement('canvas')
    canvas.width = 320
    canvas.height = 180
    canvas.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0.01;pointer-events:none'
    document.body.appendChild(canvas)
    const ctx = canvas.getContext('2d')
    const stream = canvas.captureStream(0)
    const track = stream.getVideoTracks()[0]
    const mime = ['video/webm;codecs=vp8', 'video/webm'].find((m) => MediaRecorder.isTypeSupported(m))
    const rec = mime ? new MediaRecorder(stream, { mimeType: mime }) : new MediaRecorder(stream)
    const chunks = []
    rec.ondataavailable = (e) => {
      if (e.data?.size) chunks.push(e.data)
    }
    const done = new Promise((res) => {
      rec.onstop = () => res()
    })
    rec.start()
    for (let i = 0; i < 10; i++) {
      ctx.fillStyle = i % 2 ? '#12406a' : '#7a2565'
      ctx.fillRect(0, 0, 320, 180)
      ctx.fillStyle = '#3ef2ff'
      ctx.fillRect(30 + i * 20, 40, 60, 90)
      track?.requestFrame?.()
      await new Promise((r) => setTimeout(r, 35))
    }
    rec.stop()
    await done
    canvas.remove()
    const blob = new Blob(chunks, { type: mime || 'video/webm' })
    window.__ycMockVideo = { url: URL.createObjectURL(blob), loop: true }
    return blob.size > 0
  })
  assert.ok(blobOk)

  // Verify PlayerBackdrop across all 4 layouts & 4 combinations (video+wave, video-only, wave-only, off)
  for (const look of ['classic', 'poster', 'carousel', 'shape']) {
    await page.evaluate(async (l) => {
      const { app, player } = await import('/src/lib/state.svelte.ts')
      player.queue = ['sc1', 'sc2']
      player.index = 0
      player.playing = true
      app.playerLook = l
      app.playerVideo = true
      app.playerWave = true
      app.playerVideoBlur = 14
      app.nowPlaying = true
    }, look)

    const dialog = page.getByRole('dialog', { name: 'Сейчас играет', exact: true })
    await dialog.locator('.backdrop-stage.has-video .video-layer.ready video').waitFor({ timeout: 5000 })
    const filter14 = await dialog.locator('.backdrop-stage video').evaluate((v) => v.style.filter)
    assert.equal(filter14, 'blur(14px)', `${look}: blur(14px) expected`)
    assert.equal(await dialog.locator('.backdrop-stage .scrim.strong').count(), 0, `${look}: normal scrim at 14px`)
    assert.equal(await dialog.locator('.backdrop-stage .wave.overlay').count(), 1, `${look}: wave overlay expected`)

    // Video only, 0px blur -> strong scrim, no wave
    await page.evaluate(async () => {
      const { app } = await import('/src/lib/state.svelte.ts')
      app.playerWave = false
      app.playerVideoBlur = 0
    })
    await dialog.locator('.backdrop-stage .scrim.strong').waitFor({ timeout: 3000 })
    const filter0 = await dialog.locator('.backdrop-stage video').evaluate((v) => v.style.filter)
    assert.equal(filter0, 'blur(0px)', `${look}: blur(0px) expected`)
    assert.equal(await dialog.locator('.backdrop-stage .wave').count(), 0, `${look}: wave must unmount`)

    // Wave only -> no video, non-overlay wave
    await page.evaluate(async () => {
      const { app } = await import('/src/lib/state.svelte.ts')
      app.playerVideo = false
      app.playerWave = true
    })
    await dialog.locator('.backdrop-stage .wave').waitFor({ timeout: 3000 })
    assert.equal(await dialog.locator('.backdrop-stage video').count(), 0, `${look}: video must unmount`)
    assert.equal(await dialog.locator('.backdrop-stage .wave.overlay').count(), 0, `${look}: wave must drop overlay class`)

    // Both off -> empty
    await page.evaluate(async () => {
      const { app } = await import('/src/lib/state.svelte.ts')
      app.playerVideo = false
      app.playerWave = false
    })
    assert.equal(await dialog.locator('.backdrop-stage').count(), 0, `${look}: stage unmounts when video and wave are off`)
  }

  // PosterPlayer regressions:
  // 1) Title height recalculates cleanly on next track (short -> long 2-line title) so lyrics never overlap title.
  // 2) Last queue item scrolls into view and receives pointer clicks cleanly without being occluded by bottom bar.
  // 3) Decluttered 4-player footers keep Радио/Повтор inside TrackMenu (inPlayer) and friend share visible.
  await page.evaluate(async () => {
    const [{ app, player }, { putTrack, putArtist }] = await Promise.all([
      import('/src/lib/state.svelte.ts'),
      import('/src/lib/catalog.ts'),
    ])
    const aid = putArtist({ id: 'sc:a:test', service: 'sc', name: 'Lina Nova', color: '#8a5fd6' })
    const makeTrack = (id, title) =>
      putTrack({
        id,
        service: 'sc',
        title,
        artists: [{ id: aid, name: 'Lina Nova' }],
        duration: 210,
        color: '#6b4f3a',
        link: `https://soundcloud.com/test/${id}`,
      })
    makeTrack('sc1', 'Pulse')
    makeTrack('poster-long', 'i dont like me either across two very long poster title lines')
    makeTrack('sc2', 'Midnight Glass')
    makeTrack('sc3', 'Chrome Rain')
    makeTrack('sc4', 'Velvet Horizon')
    makeTrack('sc5', 'Пират - что?')
    player.queue = ['sc1', 'poster-long', 'sc2', 'sc3', 'sc4', 'sc5']
    player.index = 0
    player.playing = false
    app.playerLook = 'poster'
    app.playerVideo = true
    app.playerWave = true
    app.nowPlaying = true
  })

  const dialog = page.getByRole('dialog', { name: 'Сейчас играет', exact: true })
  await dialog.locator('.title').waitFor({ timeout: 5000 })
  const lyricsBtn = dialog.getByRole('button', { name: 'Текст', exact: true })
  if ((await lyricsBtn.getAttribute('aria-pressed')) !== 'true') await lyricsBtn.click()
  await dialog.locator('.words button.line').first().waitFor({ timeout: 5000 })
  await page.waitForTimeout(250)

  const shortBox = await dialog.locator('.title').boundingBox()
  assert.ok(shortBox && shortBox.height > 0, 'Short poster title must have positive height')

  await page.evaluate(async () => {
    const { jump } = await import('/src/lib/state.svelte.ts')
    jump(1)
  })
  await dialog.locator('.title', { hasText: 'i dont like me either' }).waitFor({ timeout: 5000 })
  await dialog.locator('.words button.line').first().waitFor({ timeout: 5000 })
  await page.evaluate(
    () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))),
  )
  await page.waitForTimeout(280)

  const geom = await dialog.evaluate((el) => {
    const words = el.querySelector('.words')?.getBoundingClientRect()
    const title = el.querySelector('.title')?.getBoundingClientRect()
    const main = el.querySelector('.main')?.getBoundingClientRect()
    return {
      wordsBottom: words?.bottom ?? 0,
      wordsHeight: words?.height ?? 0,
      titleTop: title?.top ?? 0,
      titleHeight: title?.height ?? 0,
      mainBottom: main?.bottom ?? 0,
    }
  })
  assert.ok(geom.titleHeight > 0 && geom.wordsHeight > 0, `Unexpected empty Poster bounds: ${JSON.stringify(geom)}`)
  assert.ok(
    geom.wordsBottom <= geom.titleTop + 1,
    `Poster lyrics overflow into title! wordsBottom=${geom.wordsBottom} > titleTop=${geom.titleTop}`,
  )
  assert.ok(
    geom.mainBottom <= geom.titleTop + 1,
    `Poster .main container overlaps .title! mainBottom=${geom.mainBottom} > titleTop=${geom.titleTop}`,
  )

  await dialog.getByRole('button', { name: 'Очередь', exact: true }).click()
  const queueButtons = dialog.locator('.list li button')
  assert.ok((await queueButtons.count()) >= 5, 'Expected upcoming queue rows in Poster queue')
  await dialog.locator('.list').evaluate((el) => {
    el.scrollTop = el.scrollHeight
  })
  await page.waitForTimeout(150)
  await queueButtons.last().click()
  const jumpedIndex = await page.evaluate(async () => {
    const { player } = await import('/src/lib/state.svelte.ts')
    return player.index
  })
  assert.equal(jumpedIndex, 5, 'Expected last queue item in PosterPlayer to be clickable and select final track')

  // Verify decluttered footers + TrackMenu inPlayer across all 4 players
  for (const look of ['classic', 'poster', 'carousel', 'shape']) {
    await page.evaluate(async (l) => {
      const { app } = await import('/src/lib/state.svelte.ts')
      app.playerLook = l
    }, look)
    await page.waitForTimeout(150)
    assert.equal(
      await dialog.locator('button[aria-label^="Повтор"], button[aria-label^="Радио"]').count(),
      0,
      `${look}: standalone Повтор/Радио buttons must stay moved into TrackMenu`,
    )
    const moreBtn = dialog.getByRole('button', { name: 'Ещё', exact: true })
    await moreBtn.click()
    const menu = page.getByRole('menu', { name: 'Действия с треком' })
    await menu.waitFor({ timeout: 3000 })
    assert.equal(await menu.getByRole('menuitem', { name: /Повтор:/ }).count(), 1, `${look}: Repeat missing from TrackMenu`)
    assert.equal(await menu.getByRole('menuitem', { name: 'Отправить другу' }).count(), 1, `${look}: Share missing from TrackMenu`)
    await page.keyboard.press('Escape')
    await menu.waitFor({ state: 'hidden', timeout: 3000 })
  }

  console.log('E2E: Settings persistence, all 4 player video backdrops, PosterPlayer height/queue & TrackMenu checks passed')
} finally {
  if (browser) await browser.close()
  await server.close()
}
