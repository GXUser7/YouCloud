import assert from 'node:assert/strict'
import {
  buildWaveTasteProfile,
  interleaveByRank,
  MultiWaveEngine,
  waveHygienePenalty,
  waveLeadArtistKey,
  waveShapeForServices,
  waveTrackFingerprint,
} from '../src/lib/multiWave.ts'

function seededRandom(seed) {
  let s = seed >>> 0
  return () => {
    s = (Math.imul(1664525, s) + 1013904223) >>> 0
    return s / 0x100000000
  }
}

const mk = (id, service, title, artist, duration = 180) => ({
  id,
  service,
  title,
  artists: [{ id: `${service}:a:${artist}`, name: artist }],
  duration,
  color: '#DDAE7A',
})

function run(name, fn) {
  fn()
  console.log(`  ok  ${name}`)
}

console.log('Testing Web Multi-Wave v2 (multiWave.ts)...')

run('deduplicates same song across Yandex, YouTube, Spotify and SoundCloud reposts', () => {
  const ya = mk('ya:t:1', 'ya', 'Зависим', 'Heronwater')
  const yt = mk('yt:t:1', 'yt', 'Heronwater - Зависим (Official Audio)', 'Heronwater - Topic')
  const sp = mk('sp:t:1', 'sp', 'Зависим [Explicit]', 'Heronwater')
  const scRepost = mk('sc:t:9001', 'sc', 'GONE.Fludd - КОД ГИАС (Sped Up)', 'phonk_archive')
  const spOrig = mk('sp:t:9002', 'sp', 'КОД ГИАС', 'GONE.Fludd')

  assert.equal(waveTrackFingerprint(ya), waveTrackFingerprint(yt))
  assert.equal(waveTrackFingerprint(ya), waveTrackFingerprint(sp))
  assert.equal(waveTrackFingerprint(scRepost), waveTrackFingerprint(spOrig))
})

run('preserves native rank and boosts cross-service consensus', () => {
  const engine = new MultiWaveEngine({ random: seededRandom(9) })
  const topRank = mk('sc:1', 'sc', 'Best Match', 'Artist Top')
  const filler = Array.from({ length: 14 }, (_, i) => mk(`sc:${i + 2}`, 'sc', `Mid ${i}`, `MidArt ${i}`))
  const consensusSc = mk('sc:99', 'sc', 'Shared Gem', 'Shared Artist')
  const consensusSp = mk('sp:99', 'sp', 'Shared Gem', 'Shared Artist')
  const spOther = mk('sp:100', 'sp', 'Other Sp', 'Other Artist')

  const mixed = engine.mix(
    new Map([
      ['sc', [topRank, ...filler, consensusSc]],
      ['sp', [spOther, consensusSp]],
    ]),
    3,
  )
  assert.equal(mixed.length, 3)
  assert.ok(mixed.some((t) => t.id === topRank.id))
  assert.ok(mixed.some((t) => waveLeadArtistKey(t) === 'shared artist'))
})

run('filters noisy sped-up / snippet / 1-hour uploads unless anchor matches', () => {
  const clean = mk('sc:10', 'sc', 'Midnight City', 'M83', 240)
  const spedUp = mk('sc:11', 'sc', 'Midnight City (Sped Up)', 'TikTokEdits', 150)
  const snippet = mk('sc:12', 'sc', 'Intro Snippet', 'SmallClip', 28)
  const oneHour = mk('sc:13', 'sc', 'Chill Beats 1 Hour Loop', 'LoopChannel', 3600)
  const slowed = mk('sc:14', 'sc', 'Night Drive (Slowed + Reverb)', 'PhonkLab', 210)

  const engine = new MultiWaveEngine({ random: seededRandom(5) })
  const mixed = engine.mix(new Map([['sc', [spedUp, snippet, oneHour, slowed, clean]]]), 1)
  assert.deepEqual(
    mixed.map((t) => t.id),
    [clean.id],
  )

  const slowedAnchor = mk('sc:15', 'sc', 'Phonk Drift (Slowed)', 'PhonkKing', 190)
  assert.ok(waveHygienePenalty(slowed, null) >= 0.6)
  assert.equal(waveHygienePenalty(slowed, slowedAnchor), 0)
})

run('reacts to early skips, bridges positive anchors, and triggers Vibe Pivot after 3 skips', () => {
  const engine = new MultiWaveEngine({ random: seededRandom(17) })
  const anchor = mk('ya:1', 'ya', 'Anchor Song', 'Anchor Artist')
  engine.setSessionAnchor(anchor, ['ya', 'sc', 'sp'])
  assert.equal(engine.consumeCrossBridgeAnchor('sp')?.id, anchor.id)
  assert.equal(engine.consumeCrossBridgeAnchor('sc')?.id, anchor.id)
  assert.equal(engine.consumeCrossBridgeAnchor('ya'), null)

  const s1 = engine.recordSkip(mk('sc:101', 'sc', 'Bad 1', 'Skip1'), 4, 200)
  assert.equal(s1.earlySkip, true)
  assert.equal(s1.vibePivot, false)
  assert.equal(s1.purgeArtist, 'skip1')

  const s2 = engine.recordSkip(mk('sc:102', 'sc', 'Bad 2', 'Skip2'), 6, 200)
  assert.equal(s2.vibePivot, false)

  const s3 = engine.recordSkip(mk('sc:103', 'sc', 'Bad 3', 'Skip3'), 5, 200)
  assert.equal(s3.vibePivot, true)
  assert.equal(engine.currentAnchor, null)

  const spGood = mk('sp:201', 'sp', 'Loved Track', 'SpHero')
  for (let i = 0; i < 4; i++) engine.recordPositive(spGood, 1.5, ['ya', 'sc', 'sp'])
  const means = engine.serviceBanditMeans(['sp', 'sc'])
  assert.ok(means.sp > means.sc + 0.25)
})

run('builds time-decayed PlayLog profile and caps comfort favorites to ~20%', () => {
  const now = 1_750_000_000_000
  const profile = buildWaveTasteProfile(
    [
      { id: 'sc:1', artist: 'Recent Hero', at: now - 86_400_000, sec: 200 },
      { id: 'sc:2', artist: 'Old Artist', at: now - 90 * 86_400_000, sec: 180 },
    ],
    [],
    [],
    now,
  )
  assert.ok((profile.artistAffinity.get('recent hero') ?? 0) > (profile.artistAffinity.get('old artist') ?? 0) * 5)

  const favs = Array.from({ length: 6 }, (_, i) => mk(`sc:f${i}`, 'sc', `Fav ${i}`, `FavArt ${i}`))
  const fresh = Array.from({ length: 8 }, (_, i) => mk(`sc:n${i}`, 'sc', `Fresh ${i}`, `FreshArt ${i}`))
  const engine = new MultiWaveEngine({ random: seededRandom(13) })
  const mixed = engine.mix(new Map([['sc', [...favs, ...fresh]]]), 8, new Set(favs.map((f) => f.id)))
  const favCount = mixed.filter((t) => favs.some((f) => f.id === t.id)).length
  assert.ok(favCount >= 1 && favCount <= 2, `Expected 1..2 comfort favorites, got ${favCount}`)
})

run('interleaves multi-seed results by rank and computes dynamic wave shapes', () => {
  assert.deepEqual(interleaveByRank([[1, 2], [3, 4]]), [1, 3, 2, 4])
  assert.equal(waveShapeForServices(['ya']).lobes, 8)
  assert.equal(waveShapeForServices(['ya', 'sc', 'yt', 'sp']).lobes, 12)
})

console.log('All Web Multi-Wave v2 tests passed!')
