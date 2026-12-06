import assert from 'node:assert/strict'
import {
  BONUS_ISRC,
  BONUS_SOUNDCLOUD,
  BONUS_YANDEX,
  BONUS_YT_SONG,
  BONUS_YT_VIDEO,
  BONUS_YT_WEB,
  isPlausibleCachedMatch,
  isYandexTrackRejected,
  matchCandidateScore,
  normalizeIsrc,
  popularYouTubeFallbackScore,
  resolveSpotifyPriorityBonuses,
  spotifyIdToHexGid,
} from '../src/lib/services/spotifyMatch.ts'

// 1. Gaming montages (like "unki, sly sheen - Jeff the Killer | VALORANT montage") must be rejected everywhere.
{
  const montageTitle = 'unki, sly sheen - Jeff the Killer | VALORANT montage'
  assert.equal(
    matchCandidateScore('Jeff the Killer', ['unki', 'sly sheen'], 103, montageTitle, 'desolated', 104, 15000, false, false),
    null,
    'YouTube strict should reject VALORANT montage',
  )
  assert.equal(
    matchCandidateScore('Jeff the Killer', ['unki', 'sly sheen'], 103, montageTitle, 'desolated', 104, 15000, true, false),
    null,
    'YouTube loose should reject VALORANT montage',
  )
  assert.equal(
    matchCandidateScore('Jeff the Killer', ['unki', 'sly sheen'], 103, montageTitle, 'desolated', 104, undefined, false, true),
    null,
    'SoundCloud with allowArtistMismatch should still reject VALORANT montage',
  )
  assert.equal(
    popularYouTubeFallbackScore('Jeff the Killer', ['unki', 'sly sheen'], 103, montageTitle, 'desolated', 104, 15000),
    null,
    'Popular YouTube fallback should reject VALORANT montage',
  )
}

// 2. SoundCloud uploader mismatch is allowed when title + duration match cleanly, while YouTube strict rejects it.
{
  const ytStrictScore = matchCandidateScore(
    'Jeff the Killer',
    ['unki', 'sly sheen'],
    103,
    'Jeff the Killer',
    'random_reuploader_99',
    103,
    undefined,
    false,
    false,
  )
  assert.equal(ytStrictScore, null, 'YouTube strict must still require matching artist')

  const scMismatchScore = matchCandidateScore(
    'Jeff the Killer',
    ['unki', 'sly sheen'],
    103,
    'Jeff the Killer',
    'random_reuploader_99',
    103,
    undefined,
    false,
    true,
  )
  assert.ok(scMismatchScore !== null && scMismatchScore > 0, 'SoundCloud must allow uploader mismatch')
  const prefixedScScore = matchCandidateScore(
    'Jeff the Killer',
    ['unki', 'sly sheen'],
    103,
    'archive - Jeff the Killer',
    'random_user',
    103,
    undefined,
    false,
    true,
  )
  assert.ok(prefixedScScore !== null && prefixedScScore > 0, 'SoundCloud must allow prefixed reupload titles')
}

// 3. Covers and slowed editions stay rejected on SoundCloud even when allowArtistMismatch = true.
{
  assert.equal(
    matchCandidateScore('Jeff the Killer', ['unki', 'sly sheen'], 103, 'Jeff the Killer (slowed)', 'reup', 103, undefined, false, true),
    null,
    'SoundCloud slowed edition mismatch must be rejected',
  )
  assert.equal(
    matchCandidateScore('Jeff the Killer', ['unki', 'sly sheen'], 103, 'Jeff the Killer guitar cover', 'reup', 103, undefined, false, true),
    null,
    'SoundCloud cover edition mismatch must be rejected',
  )
}

// 4. Source priority bonus ordering and disconnected-SoundCloud fallback.
{
  const scPref = resolveSpotifyPriorityBonuses('sc', true)
  assert.equal(scPref.preferSoundCloud, true)
  assert.ok(scPref.sc > scPref.ytSong, 'When SC prioritized and connected, SC bonus must beat YT')

  const scDisconnected = resolveSpotifyPriorityBonuses('sc', false)
  assert.equal(scDisconnected.preferSoundCloud, false)
  assert.ok(scDisconnected.ytSong > scDisconnected.sc, 'When SC disconnected, YT fallback bonus applies')
  assert.equal(BONUS_YANDEX, BONUS_YT_SONG, 'Yandex studio master bonus must equal YTM Songs')
  assert.ok(BONUS_ISRC > BONUS_YANDEX && BONUS_YANDEX > BONUS_YT_VIDEO && BONUS_YT_VIDEO > BONUS_YT_WEB && BONUS_YT_WEB > BONUS_SOUNDCLOUD)
}

// 5. Base62 -> 32-char lowercase hex GID & ISRC validation.
{
  assert.equal(spotifyIdToHexGid('0000000000000000000001'), '00000000000000000000000000000001')
  assert.equal(spotifyIdToHexGid('0000000000000000000010'), '0000000000000000000000000000003e')
  assert.equal(spotifyIdToHexGid('0000000000000000000100'), '00000000000000000000000000000f04')
  const rick = spotifyIdToHexGid('4uLU6hMCjMI75M1A2tKUQC')
  assert.ok(rick && /^[0-9a-f]{32}$/.test(rick), 'Valid Spotify ID converts to 32-char lowercase hex')
  assert.equal(spotifyIdToHexGid('short'), null)
  assert.equal(spotifyIdToHexGid('zzzzzzzzzzzzzzzzzzzzzz'), null, 'Overflowing 128-bit GID rejected')
  assert.equal(normalizeIsrc('us-rc1-76-07839'), 'USRC17607839')
  assert.equal(normalizeIsrc('INVALID'), null)
}

// 6. Removing bare \bbut\b regression + parody rejection.
{
  assert.ok(
    matchCandidateScore('Sad But True', ['Metallica'], 324, 'Metallica - Sad But True (Remastered)', 'Metallica', 324) !== null,
    '"Sad But True" must match cleanly',
  )
  assert.ok(
    matchCandidateScore('Amsterdam', ['Nothing But Thieves'], 243, 'Nothing But Thieves - Amsterdam (Official Video)', 'Nothing But Thieves', 243) !== null,
    '"Nothing But Thieves" must match cleanly',
  )
  assert.equal(
    matchCandidateScore('Sad But True', ['Metallica'], 324, "Sad But True but it's 1920s jazz", 'ParodyChannel', 324),
    null,
    'Parody "but it\'s ..." must be rejected',
  )
}

// 7. Yandex anti-cover guard + strict artists[] & <= 6s tolerance.
{
  assert.equal(isYandexTrackRejected('Instant Crush', { available: false }), true)
  assert.equal(
    isYandexTrackRejected('Instant Crush', { available: true, version: 'Originally Performed by Daft Punk; Single Version' }),
    true,
  )
  assert.equal(isYandexTrackRejected('Instant Crush', { available: true, version: 'Трибьют' }), true)
  assert.equal(isYandexTrackRejected('Instant Crush', { available: true, version: '2023 Remaster' }), false)
  assert.equal(
    matchCandidateScore('Instant Crush', ['Daft Punk'], 337, 'Daft Punk - Instant Crush', 'Hit Crew', 337, undefined, false, false, { isYandex: true }),
    null,
    'Yandex strict mode must require artist in artists[], not only in title',
  )
  assert.equal(
    matchCandidateScore('Instant Crush', ['Daft Punk'], 337, 'Instant Crush', 'Daft Punk', 346, undefined, false, false, { isYandex: true }),
    null,
    'Yandex strict mode enforces <= 6s duration tolerance',
  )
  assert.ok(
    matchCandidateScore('Instant Crush', ['Daft Punk'], 337, 'Instant Crush', 'Daft Punk', 342, undefined, false, false, { isYandex: true }) !== null,
  )
}

// 8. Zero-overlap popularYouTubeFallbackScore kill + cross-script/anime survival.
{
  assert.equal(
    popularYouTubeFallbackScore('Midnight Signal', ['Hidden Artist'], 195, "Drake - God's Plan (Official Video)", 'Drake', 198, 1_500_000_000),
    null,
    'Zero-overlap unrelated video must be rejected for Spotify exclusives',
  )
  assert.equal(
    popularYouTubeFallbackScore('Love', ['Hidden Artist'], 180, 'Love', 'RandomChannel', 180, 10_000_000),
    null,
    'Generic 1-word title on unrelated channel must be rejected',
  )
  assert.equal(
    popularYouTubeFallbackScore('Midnight Signal', ['Hidden Artist'], 195, 'Hidden Artist - Midnight Signal (Slowed + Reverb)', 'Hidden Artist', 195, 5_000_000),
    null,
    'Slowed/reverb variant must be rejected in popular fallback',
  )
  const jpTetoris = popularYouTubeFallbackScore('Tetoris', ['Hiiragi Magnetite'], 142, 'テトリス / 重音テトSV', '柊マグネタイト', 142, 55_000_000)
  const overlapTetoris = popularYouTubeFallbackScore('Tetoris', ['Hiiragi Magnetite'], 142, 'Tetoris (テトリス)', '柊マグネタイト', 142, 5_000_000)
  assert.ok(jpTetoris !== null && overlapTetoris !== null && overlapTetoris > jpTetoris, 'Cross-script Tetoris survives and exact overlap ranks higher')
}

// 9. Transliteration, fuzzy spelling, CJK brackets, spaced/symbol artist, cross-script artist, RU/CJK editions, album/explicit, cache self-heal.
{
  assert.ok(matchCandidateScore('Цепи', ['Скриптонит'], 200, 'Tsepi', 'Skriptonit', 200) !== null)
  assert.ok(matchCandidateScore('True Color', ['Artist'], 190, 'True Colour', 'Artist', 190) !== null)
  assert.equal(matchCandidateScore('Idol', ['YOASOBI'], 213, 'Idol「Live」', 'YOASOBI', 213), null)
  assert.ok(matchCandidateScore('Idol', ['YOASOBI'], 213, 'Idol【Official MV】', 'YOASOBI', 213) !== null)
  assert.ok(matchCandidateScore('Idol', ['YOASOBI'], 213, 'Idol', '夜遊び', 214) !== null)
  assert.ok(matchCandidateScore('HDMI', ['B O N E S'], 139, 'HDMI', 'BONES', 139) !== null)
  assert.ok(matchCandidateScore('CARNIVAL', ['¥$'], 264, 'CARNIVAL', '¥$', 264) !== null)
  assert.ok(matchCandidateScore('After Dark (Sped Up)', ['Mr.Kitty'], 210, 'After Dark (Спидап)', 'Mr.Kitty', 210) !== null)
  assert.equal(matchCandidateScore('After Dark', ['Mr.Kitty'], 259, 'After Dark (замедленная)', 'Mr.Kitty', 259), null)
  assert.equal(matchCandidateScore('After Dark', ['Mr.Kitty'], 259, 'After Dark (кавер)', 'Mr.Kitty', 259), null)
  assert.equal(matchCandidateScore('After Dark', ['Mr.Kitty'], 259, 'After Dark (カバー)', 'Mr.Kitty', 259), null)

  const explicitAlbum = matchCandidateScore('Heartless', ['The Weeknd'], 198, 'Heartless', 'The Weeknd', 198, undefined, false, false, {
    targetAlbum: 'After Hours',
    candAlbum: 'After Hours',
    targetExplicit: true,
    candExplicit: true,
  })
  const cleanOther = matchCandidateScore('Heartless', ['The Weeknd'], 198, 'Heartless', 'The Weeknd', 198, undefined, false, false, {
    targetAlbum: 'After Hours',
    candAlbum: 'Greatest Hits',
    targetExplicit: true,
    candExplicit: false,
  })
  assert.ok(explicitAlbum !== null && cleanOther !== null && explicitAlbum > cleanOther)

  assert.equal(isPlausibleCachedMatch('After Dark', 259, { title: 'After Dark', durationSec: 259, matchMode: 'popular' }), false)
  assert.equal(isPlausibleCachedMatch('After Dark', 259, { title: 'Custom', durationSec: 259, matchMode: 'popular', isManualOverride: true }), true)
  assert.equal(isPlausibleCachedMatch('After Dark', 259, { title: 'After Dark', durationSec: 259, matchMode: 'isrc' }), true)
  assert.equal(isPlausibleCachedMatch('After Dark', 259, { title: 'After Dark', durationSec: 60, matchMode: 'strict' }), false)
}

console.log('spotify-match-test: all assertions passed!')
