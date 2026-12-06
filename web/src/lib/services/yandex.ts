// Yandex Music's API as the Android client calls it (the app's YandexMusicApi): OAuth token when
// signed in, no Origin. Yandex serves only listeners' own IPs, so these go through the extension
// (lib/net.ts routes them). Answers become catalog items (lib/catalog.ts).

import { tr } from '../i18n.svelte'
import { accounts, yaToken } from '../accounts.svelte'
import {
  artists as catalogArtists,
  colorFor,
  compact,
  countWords,
  defaultCatalog,
  putArtist,
  putSet,
  putTrack,
  sets,
  tracks as catalogTracks,
  type CatalogContext,
  type SetKind,
  type Track,
  type TrackSet,
} from '../catalog'

const fallbackCatalog: CatalogContext = defaultCatalog ?? {
  tracks: catalogTracks,
  sets,
  artists: catalogArtists,
  track: (id) => catalogTracks.get(id)!,
  set: (id) => sets.get(id)!,
  artist: (id) => catalogArtists.get(id)!,
  putTrack,
  putSet,
  putArtist,
}
import { md5 } from '../md5'
import { getJson, getText, HttpError, postForm, postJson } from '../net'
import type { ArtistPage, ResultPage, SearchResult, SearchSection } from '../live'

const API = 'https://api.music.yandex.net/'
const SALT = 'XGRlBW9FXlekgbPrRHuSiA'
// The Android app's key for signed requests (MarshalX/yandex-music-api, utils/sign_request.py).
const SIGN_KEY = 'p93jhgh689SBReK6ghtw62'

type Params = Record<string, string | number | boolean | undefined>

function apiUrl(path: string, params: Params = {}): string {
  const url = new URL(path, API)
  for (const [k, v] of Object.entries(params)) if (v !== undefined) url.searchParams.set(k, String(v))
  return url.href
}

const auth = (token = yaToken()): Record<string, string> => (token ? { authorization: `OAuth ${token}` } : {})

async function yaGet<T = any>(path: string, params: Params = {}, headers: Record<string, string> = {}): Promise<T> {
  return (await getJson<{ result: T }>(apiUrl(path, params), { headers: { ...auth(), ...headers } })).result
}

async function yaPostForm<T = any>(path: string, form: Record<string, string>): Promise<T> {
  return (await postForm<{ result: T }>(apiUrl(path), form, { headers: auth() })).result
}

async function yaPostJson<T = any>(path: string, body: unknown): Promise<T> {
  return (await postJson<{ result: T }>(apiUrl(path), body, { headers: auth() })).result
}

// ---------------------------------------------------------------------------------- shapes

interface YaArtist {
  id: number | string
  name: string
  cover?: { uri?: string }
  ogImage?: string
  counts?: { tracks?: number; directAlbums?: number }
  likesCount?: number
}

interface YaAlbum {
  id: number
  title: string
  type?: string
  year?: number
  coverUri?: string
  artists?: YaArtist[]
  trackCount?: number
  volumes?: YaTrack[][]
}

export interface YaTrack {
  id: string | number
  realId?: string
  title: string
  version?: string
  durationMs?: number
  coverUri?: string
  artists?: YaArtist[]
  albums?: YaAlbum[]
  available?: boolean
  contentWarning?: string
  /** 'UGC' for a file a listener uploaded themselves. */
  trackSource?: string
}

interface YaPlaylist {
  uid?: number
  kind: number
  title: string
  description?: string
  trackCount?: number
  cover?: { type?: string; uri?: string; itemsUri?: string[] }
  ogImage?: string
  owner?: { uid: number; login?: string; name?: string }
  tracks?: { id: number | string; track?: YaTrack; albumId?: number }[]
  generatedPlaylistType?: string
}

export const cover = (uri: string | undefined | null, size = '400x400') => (uri ? 'https://' + uri.replace('%%', size) : null)

export function putYaTrack(t: YaTrack, cat: CatalogContext = fallbackCatalog): string {
  const trackId = String(t.realId ?? t.id).split(':')[0]
  const album = t.albums?.[0]
  const id = `ya:t:${trackId}`
  return cat.putTrack({
    id,
    service: 'ya',
    title: t.version ? `${t.title} (${t.version})` : t.title,
    artists: (t.artists ?? []).map((a) => ({ id: `ya:a:${a.id}`, name: a.name })),
    duration: Math.round((t.durationMs ?? 0) / 1000),
    cover: cover(t.coverUri ?? album?.coverUri),
    color: colorFor(id),
    album: album ? { id: `ya:al:${album.id}`, title: album.title } : undefined,
    explicit: t.contentWarning === 'explicit',
    link: album ? `https://music.yandex.ru/album/${album.id}/track/${trackId}` : `https://music.yandex.ru/track/${trackId}`,
    playable: t.available !== false,
    ya: {
      trackId,
      albumId: album ? String(album.id) : undefined,
      ugc: t.trackSource === 'UGC' || undefined,
    },
  })
}

function putYaAlbum(a: YaAlbum, cat: CatalogContext = fallbackCatalog): string {
  const id = `ya:al:${a.id}`
  const first = a.artists?.[0]
  return cat.putSet({
    id,
    kind: a.type === 'single' ? 'single' : 'album',
    service: 'ya',
    title: a.title,
    subtitle: (a.artists ?? []).map((x) => x.name).join(', '),
    cover: cover(a.coverUri),
    color: colorFor(id),
    tracks: [],
    total: a.trackCount,
    year: a.year,
    artist: first ? { id: `ya:a:${first.id}`, name: first.name } : undefined,
    link: `https://music.yandex.ru/album/${a.id}`,
  })
}

function putYaPlaylist(p: YaPlaylist, kind: SetKind = 'playlist', cat: CatalogContext = fallbackCatalog): string {
  const uid = p.uid ?? p.owner?.uid
  const id = `ya:pl:${uid}:${p.kind}`
  const pic = p.cover?.uri ?? p.cover?.itemsUri?.[0]
  return cat.putSet({
    id,
    kind: p.generatedPlaylistType ? 'personal' : kind,
    service: 'ya',
    title: p.title,
    subtitle: p.description?.replace(/\s+/g, ' ').slice(0, 90) || (p.trackCount != null ? `${p.trackCount} ${countWords(p.trackCount, 'трек', 'трека', 'треков')}` : p.owner?.name ?? ''),
    cover: cover(pic) ?? (p.ogImage ? cover(p.ogImage) : null),
    color: colorFor(id),
    tracks: [],
    total: p.trackCount,
    link: `https://music.yandex.ru/users/${p.owner?.login ?? uid}/playlists/${p.kind}`,
  })
}

function putYaArtist(a: YaArtist, cat: CatalogContext = fallbackCatalog): string {
  const id = `ya:a:${a.id}`
  const likes = a.likesCount
  return cat.putArtist({
    id,
    name: a.name,
    service: 'ya',
    image: cover(a.cover?.uri ?? a.ogImage, '1000x1000'),
    color: colorFor(id),
    followers: likes != null ? tr('%s в избранном', `${compact(likes)} ${countWords(likes, 'слушатель', 'слушателя', 'слушателей')}`) : undefined,
    albums: a.counts?.directAlbums,
    link: `https://music.yandex.ru/artist/${a.id}`,
  })
}

/** Full tracks for "id:albumId" ids, a hundred at a time. */
async function tracksById(ids: string[], cat: CatalogContext = fallbackCatalog): Promise<string[]> {
  const out: string[] = []
  for (let i = 0; i < ids.length; i += 100) {
    const chunk = await yaPostForm<YaTrack[]>('tracks', { 'track-ids': ids.slice(i, i + 100).join(',') })
    out.push(...chunk.map((t) => putYaTrack(t, cat)))
  }
  return out
}

// ---------------------------------------------------------------------------------- pages

export interface Section {
  title: string
  sets: string[]
}

/**
 * Home: the playlists made for the listener (of the day, Дежавю, Премьера, Тайник…), new
 * releases and playlists — as the app's YandexLanding reads them — and the chart. Signed out,
 * Yandex gives only the chart.
 */
export async function home(cat: CatalogContext = fallbackCatalog): Promise<Section[]> {
  const signed = !!yaToken()
  const [feed, releases, playlists, chart] = await Promise.allSettled([
    signed ? yaGet<{ generatedPlaylists?: { ready?: boolean; data?: YaPlaylist }[] }>('feed') : Promise.resolve(null),
    signed ? yaGet<{ newReleases: number[] }>('landing3/new-releases') : Promise.resolve(null),
    signed ? yaGet<{ newPlaylists: { uid: number; kind: number }[] }>('landing3/new-playlists') : Promise.resolve(null),
    yaGet<{ chart?: YaPlaylist }>('landing3/chart'),
  ])
  const sections: Section[] = []
  if (feed.status === 'fulfilled' && feed.value) {
    const made = (feed.value.generatedPlaylists ?? []).flatMap((g) => (g.ready !== false && g.data ? [putYaPlaylist(g.data, 'personal', cat)] : []))
    if (made.length) sections.push({ title: tr('Собрано для тебя'), sets: made })
  }
  if (releases.status === 'fulfilled' && releases.value?.newReleases.length) {
    const albums = await yaPostForm<YaAlbum[]>('albums', { 'album-ids': releases.value.newReleases.slice(0, 40).join(',') }).catch(() => [])
    if (albums.length) sections.push({ title: tr('Новые релизы'), sets: albums.map((a) => putYaAlbum(a, cat)) })
  }
  if (playlists.status === 'fulfilled' && playlists.value?.newPlaylists.length) {
    const ids = playlists.value.newPlaylists.slice(0, 40).map((p) => `${p.uid}:${p.kind}`)
    const list = await yaPostForm<YaPlaylist[]>('playlists/list', { 'playlist-ids': ids.join(',') }).catch(() => [])
    if (list.length) sections.push({ title: tr('Новые плейлисты'), sets: list.map((p) => putYaPlaylist(p, 'playlist', cat)) })
  }
  if (chart.status === 'fulfilled' && chart.value.chart) {
    // The chart comes whole, tracks and all: the set is ready to play from home.
    const p = chart.value.chart
    const id = putYaPlaylist({ ...p, description: tr('Самое популярное в Яндекс Музыке') }, 'playlist', cat)
    finish(id, (p.tracks ?? []).filter((x) => x.track).map((x) => putYaTrack(x.track!, cat)), cat)
    sections.push({ title: tr('Чарт'), sets: [id] })
  }
  if (!sections.length) {
    const failure = [feed, releases, playlists, chart].find((r) => r.status === 'rejected')
    if (failure?.status === 'rejected') throw failure.reason
  }
  return sections
}

export async function loadSet(id: string, cat: CatalogContext = fallbackCatalog): Promise<TrackSet> {
  if (id.startsWith('ya:al:')) {
    const album = await yaGet<YaAlbum>(`albums/${id.slice('ya:al:'.length)}/with-tracks`)
    putYaAlbum(album, cat)
    return finish(id, (album.volumes ?? []).flat().map((t) => putYaTrack(t, cat)), cat)
  }
  if (id === 'ya:likes') {
    const uid = await myUid()
    const answer = await yaGet<{ library: { tracks: { id: string; albumId?: string }[] } }>(`users/${uid}/likes/tracks`)
    const ids = answer.library.tracks.slice(0, 500).map((t) => (t.albumId ? `${t.id}:${t.albumId}` : t.id))
    cat.putSet({ id, kind: 'liked', service: 'ya', title: tr('Мне нравится'), subtitle: tr('Яндекс Музыка'), color: '#ef5350', tracks: [], cover: null })
    return finish(id, await tracksById(ids, cat), cat)
  }
  const [, uid, kind] = id.slice('ya:'.length).split(':')
  const p = await yaGet<YaPlaylist>(`users/${uid}/playlists/${kind}`)
  putYaPlaylist(p, cat.sets.get(id)?.kind ?? 'playlist', cat)
  const full = (p.tracks ?? []).filter((x) => x.track).map((x) => putYaTrack(x.track!, cat))
  const ids = full.length ? full : await tracksById((p.tracks ?? []).map((x) => (x.albumId ? `${x.id}:${x.albumId}` : String(x.id))), cat)
  return finish(id, ids, cat)
}

function finish(id: string, tracks: string[], cat: CatalogContext = fallbackCatalog): TrackSet {
  const done = { ...cat.sets.get(id)!, tracks, loaded: true, total: tracks.length }
  cat.putSet(done)
  return done
}

type YaArtistTrack = YaTrack | string | number | { id: string | number; albumId?: string | number }

async function artistTrackIds(items: YaArtistTrack[]): Promise<string[]> {
  const keys = items.map((item) => typeof item === 'object' ? ('albumId' in item && item.albumId ? `${item.id}:${item.albumId}` : String(item.id)) : String(item))
  const missing = items.flatMap((item, index) => typeof item === 'object' && 'title' in item && item.title ? [] : [keys[index]])
  const hydrated = new Map((await tracksById(missing)).map((id) => [id.slice('ya:t:'.length), id]))
  return items.flatMap((item, index) => {
    if (typeof item === 'object' && 'title' in item && item.title) return [putYaTrack(item)]
    const id = hydrated.get(keys[index].split(':')[0])
    if (!id) throw new Error(tr('Яндекс не отдал треки артиста'))
    return [id]
  })
}

interface YaPager {
  page?: number
  perPage?: number
  total?: number
}

async function artistTracks(artistId: string, page = 0, total?: number): Promise<ResultPage> {
  const pageSize = 50
  const r = await yaGet<{ tracks?: YaArtistTrack[]; pager?: YaPager }>(`artists/${artistId}/tracks`, { page, 'page-size': pageSize })
  if (!Array.isArray(r.tracks)) throw new Error(tr('Яндекс не отдал треки артиста'))
  const current = r.pager?.page ?? page
  const perPage = r.pager?.perPage ?? pageSize
  const count = r.pager?.total ?? total
  return {
    items: await artistTrackIds(r.tracks),
    next: r.tracks.length > 0 && count != null && (current + 1) * perPage < count
      ? () => artistTracks(artistId, current + 1, count) : undefined,
  }
}

export async function loadArtist(id: string): Promise<ArtistPage> {
  const artistId = id.slice('ya:a:'.length)
  const info = await yaGet<{ artist: YaArtist; popularTracks?: YaArtistTrack[]; tracks?: YaArtistTrack[]; albums?: YaAlbum[]; alsoAlbums?: YaAlbum[]; similarArtists?: YaArtist[]; playlists?: YaPlaylist[] }>(
    `artists/${artistId}/brief-info`,
  )
  putYaArtist(info.artist)
  const popular = await artistTrackIds(info.popularTracks?.length ? info.popularTracks : info.tracks ?? [])
  // brief-info is only a highlight reel; fetch the first full page even when it supplied songs.
  const page = await artistTracks(artistId, 0, info.artist.counts?.tracks)
  return {
    artist: id,
    top: [...new Set([...popular, ...page.items])],
    moreTop: page.next,
    releases: [...(info.albums ?? []), ...(info.alsoAlbums ?? [])].map((a) => putYaAlbum(a)),
    playlists: (info.playlists ?? []).map((p) => putYaPlaylist(p)),
    similar: (info.similarArtists ?? []).map((a) => putYaArtist(a)),
  }
}

interface YaSearchGroup<T> extends YaPager {
  results?: T[]
}

interface YaSearch {
  best?: { type: string; result: any }
  tracks?: YaSearchGroup<YaTrack>
  artists?: YaSearchGroup<YaArtist>
  albums?: YaSearchGroup<YaAlbum>
  playlists?: YaSearchGroup<YaPlaylist>
}

const searchTypes: Record<SearchSection, string> = { tracks: 'track', artists: 'artist', albums: 'album', playlists: 'playlist' }
const searchPut = {
  tracks: (t: YaTrack) => putYaTrack(t),
  artists: (a: YaArtist) => putYaArtist(a),
  albums: (a: YaAlbum) => putYaAlbum(a),
  playlists: (p: YaPlaylist) => putYaPlaylist(p),
}

function searchPage(r: YaSearch, section: SearchSection, text: string, page: number): ResultPage {
  const group = r[section]
  const results = group?.results ?? []
  const current = group?.page ?? page
  const perPage = group?.perPage
  return {
    items: results.map((item) => (searchPut[section] as (item: any) => string)(item)),
    next: results.length > 0 && group?.total != null && perPage != null && perPage > 0 && (current + 1) * perPage < group.total
      ? async () => searchPage(await yaGet<YaSearch>('search', { text, type: searchTypes[section], page: current + 1, nocorrect: false }), section, text, current + 1)
      : undefined,
  }
}

/** Lightweight track-only search (`type=track`) preserving `version` & `available` for Spotify matching. */
export async function searchTrackCandidates(text: string): Promise<{ track: Track; raw: YaTrack }[]> {
  const r = await yaGet<YaSearch>('search', { text, type: 'track', page: 0, nocorrect: false })
  const results = r.tracks?.results ?? []
  const out: { track: Track; raw: YaTrack }[] = []
  for (const raw of results.slice(0, 12)) {
    if (raw.available === false) continue
    const id = putYaTrack(raw)
    const track = catalogTracks.get(id)
    if (track && track.playable !== false) out.push({ track, raw })
  }
  return out
}

export async function search(text: string): Promise<SearchResult> {
  const r = await yaGet<YaSearch>('search', { text, type: 'all', page: 0, nocorrect: false, 'playlist-in-best': true })
  let best: SearchResult['best']
  if (r.best?.result) {
    if (r.best.type === 'artist') best = { type: 'artist', id: putYaArtist(r.best.result) }
    else if (r.best.type === 'track') best = { type: 'track', id: putYaTrack(r.best.result) }
    else if (r.best.type === 'album') best = { type: 'album', id: putYaAlbum(r.best.result) }
    else if (r.best.type === 'playlist') best = { type: 'playlist', id: putYaPlaylist(r.best.result) }
  }
  const tracks = searchPage(r, 'tracks', text, 0)
  const artists = searchPage(r, 'artists', text, 0)
  const albums = searchPage(r, 'albums', text, 0)
  const playlists = searchPage(r, 'playlists', text, 0)
  return {
    best,
    tracks: tracks.items,
    artists: artists.items,
    albums: albums.items,
    playlists: playlists.items,
    more: { tracks: tracks.next, artists: artists.next, albums: albums.next, playlists: playlists.next },
  }
}

// ---------------------------------------------------------------------------------- account

export interface AccountStatus {
  uid: number
  name: string
  plus: boolean
}

export async function account(token = yaToken()): Promise<AccountStatus> {
  const r = await getJson<{ result: { account: { uid?: number; displayName?: string; login?: string; fullName?: string }; plus?: { hasPlus?: boolean } } }>(
    apiUrl('account/status'),
    { headers: auth(token) },
  )
  const a = r.result.account
  if (!a.uid) throw new Error(tr('Яндекс не узнал этот токен'))
  return { uid: a.uid, name: a.displayName || a.fullName || a.login || tr('Яндекс'), plus: !!r.result.plus?.hasPlus }
}

async function myUid(): Promise<number> {
  // An account may change without reloading the site.
  return accounts.ya?.uid ?? (await account()).uid
}

/** The same artist-like endpoints the Android app uses. */
export async function artistFollowing(id: string): Promise<boolean> {
  const native = id.slice('ya:a:'.length)
  const result = await yaGet<(YaArtist | { artist: YaArtist })[]>(`users/${await myUid()}/likes/artists`, { 'with-timestamps': false })
  return result.some((entry) => String('artist' in entry ? entry.artist.id : entry.id) === native)
}

export async function setArtistFollowing(id: string, following: boolean): Promise<void> {
  await yaPostForm(`users/${await myUid()}/likes/artists/${following ? 'add-multiple' : 'remove'}`, { 'artist-ids': id.slice('ya:a:'.length) })
}

export interface Library {
  liked: string
  likedIds: string[]
  playlists: string[]
  artists: string[]
}

export async function library(cat: CatalogContext = fallbackCatalog, opts: { strict?: boolean; onPartial?: () => void } = {}): Promise<Library> {
  const uid = await myUid()
  const likes = await loadSet('ya:likes', cat)
  const [playlists, artists] = await Promise.allSettled([
    yaGet<YaPlaylist[]>(`users/${uid}/playlists/list`),
    yaGet<YaArtist[]>(`users/${uid}/likes/artists`, { 'with-timestamps': false }),
  ])
  if (playlists.status === 'rejected') {
    if (opts.strict) throw playlists.reason
    opts.onPartial?.()
  }
  if (artists.status === 'rejected') {
    if (opts.strict) throw artists.reason
    opts.onPartial?.()
  }
  return {
    liked: likes.id,
    likedIds: likes.tracks,
    playlists: playlists.status === 'fulfilled' ? playlists.value.map((p) => putYaPlaylist(p, 'playlist', cat)) : [],
    artists: artists.status === 'fulfilled' ? artists.value.map((a) => putYaArtist(a, cat)) : [],
  }
}

const trackKey = (t: Track) => (t.ya?.albumId ? `${t.ya.trackId}:${t.ya.albumId}` : t.ya!.trackId)

export async function setLiked(track: Track, liked: boolean): Promise<void> {
  const uid = await myUid()
  await yaPostForm(`users/${uid}/likes/tracks/${liked ? 'add-multiple' : 'remove'}`, { 'track-ids': trackKey(track) })
}

/** «Не рекомендовать»: the track is kept out of the wave and the radio from now on. */
export async function dislike(track: Track): Promise<void> {
  const uid = await myUid()
  await yaPostForm(`users/${uid}/dislikes/tracks/add-multiple`, { 'track-ids': trackKey(track) })
}

// ---------------------------------------------------------------------------------- radio

/**
 * Rotor: Yandex Music's radio. A session starts from seeds — "user:onyourwave" for «Моя волна»,
 * tuned by a mood and a mode, or "track:123" for a track's radio — and hands out batches; what is
 * heard, skipped or finished goes back to it and steers what comes next.
 */
export interface RadioBatch {
  sessionId: string
  batchId?: string
  tracks: string[]
}

interface RotorAnswer {
  radioSessionId?: string
  batchId?: string
  sequence?: { track?: YaTrack }[]
}

const batchOf = (r: RotorAnswer): RadioBatch => ({
  sessionId: r.radioSessionId ?? '',
  batchId: r.batchId,
  tracks: (r.sequence ?? []).flatMap((x) => (x.track && x.track.available !== false ? [putYaTrack(x.track)] : [])),
})

export async function radioStart(seeds: string[], heard: string[] = []): Promise<RadioBatch> {
  const r = await yaPostJson<RotorAnswer>('rotor/session/new', { seeds, queue: heard, includeTracksInResponse: true })
  if (!r.radioSessionId) throw new Error(tr('радио не запустилось'))
  return batchOf(r)
}

export async function radioMore(sessionId: string, heard: string[]): Promise<RadioBatch> {
  return batchOf(await yaPostJson<RotorAnswer>(`rotor/session/${sessionId}/tracks`, { queue: heard }))
}

// Web My Wave attribution used by session Rotor clients (yamusic-tui and YaMusic).
export const WAVE_FROM = 'web-home-rup_main-radio-default'
export type RadioEvent = 'radioStarted' | 'trackStarted' | 'trackFinished' | 'skip' | 'like' | 'unlike' | 'dislike'

export function radioFeedback(sessionId: string, batchId: string | undefined, type: RadioEvent, track?: Track, played?: number, timestamp = new Date().toISOString()) {
  const event: Record<string, unknown> = { type, timestamp }
  if (track) event.trackId = trackKey(track)
  if (played != null) event.totalPlayedSeconds = played
  return yaPostJson(`rotor/session/${sessionId}/feedback`, { event, batchId, from: WAVE_FROM })
}

export interface PlayReport {
  trackId: string
  albumId?: string
  from: string
  playId: string
  timestamp: string
  totalPlayedSeconds: number
  endPositionSeconds: number
  trackLengthSeconds: number
}

/** /plays is JSON/camelCase, unlike the older form-encoded /play-audio endpoint. */
export async function plays(play: PlayReport): Promise<void> {
  await postJson(apiUrl('plays', { 'client-now': new Date().toISOString() }), { plays: [{ ...play, fromCache: false }] }, { headers: auth() })
}

export const yaKey = (track: Track) => trackKey(track)

// ---------------------------------------------------------------------------------- playback

/** A direct link to the track's MP3, signed as Yandex's own player signs it. */
export async function stream(track: Track): Promise<string> {
  let infos: { codec: string; bitrateInKbps: number; downloadInfoUrl: string; preview?: boolean }[]
  try {
    infos = await yaGet(`tracks/${track.ya!.trackId}/download-info`)
  } catch (e) {
    // A friend's own upload (or a track Yandex holds back from this account): said plainly.
    if (e instanceof HttpError && e.status === 403 && e.body.includes('no-rights')) {
      throw new Error(
        track.ya!.ugc
          ? tr('это файл, который владелец сам загрузил в Яндекс Музыку, — Яндекс даёт слушать его только ему')
          : tr('Яндекс не даёт слушать этот трек с твоего аккаунта — похоже, это чужая загрузка или трек закрыт'),
      )
    }
    throw e
  }
  const best = infos.filter((i) => i.codec === 'mp3').sort((a, b) => b.bitrateInKbps - a.bitrateInKbps)[0] ?? infos[0]
  if (!best) throw new Error(tr('Яндекс не даёт этот трек'))
  const xml = await getText(best.downloadInfoUrl, { headers: auth() })
  const tag = (name: string) => xml.match(new RegExp(`<${name}>(.*?)</${name}>`))?.[1] ?? ''
  const [host, path, ts, s] = ['host', 'path', 'ts', 's'].map(tag)
  if (!host || !path) throw new Error(tr('Яндекс не дал ссылку на трек'))
  return `https://${host}/get-mp3/${md5(SALT + path.slice(1) + s)}/${ts}${path}`
}

// ---------------------------------------------------------------------------------- lyrics

async function lyricsSign(trackId: string, timestamp: number): Promise<string> {
  const key = await crypto.subtle.importKey('raw', new TextEncoder().encode(SIGN_KEY), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign'])
  const digest = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(`${trackId}${timestamp}`))
  return btoa(String.fromCharCode(...new Uint8Array(digest)))
}

/** The track's synced lyrics as LRC, or null when Yandex has none. Needs a token. */
export async function lyrics(track: Track): Promise<string | null> {
  if (!yaToken() || !track.ya) return null
  const ts = Math.floor(Date.now() / 1000)
  try {
    const r = await yaGet<{ downloadUrl?: string }>(
      `tracks/${track.ya.trackId}/lyrics`,
      { format: 'LRC', timeStamp: ts, sign: await lyricsSign(track.ya.trackId, ts) },
      // The signature is only checked for the Android client, so the request says it is one.
      { 'x-yandex-music-client': 'YandexMusicAndroid/24023621' },
    )
    return r.downloadUrl ? await getText(r.downloadUrl) : null
  } catch {
    return null
  }
}

/** A track by its id, "id:albumId" when the album is known. */
export async function trackByKey(key: string): Promise<string | null> {
  return (await tracksById([key]))[0] ?? null
}

// Kept for the connection check in Settings.
export async function searchTracks(text: string): Promise<{ title: string; artists: { name: string }[] }[]> {
  const r = await yaGet<{ tracks?: { results: YaTrack[] } }>('search', { text, type: 'track', page: 0 })
  return (r.tracks?.results ?? []).map((t) => ({ title: t.title, artists: t.artists ?? [] }))
}

// ---------------------------------------------------------------------------------- video & clips

export interface YaClip {
  id?: number
  title?: string
  duration?: number
  cover?: { uri?: string; videoUrl?: string }
}

/** Walks an `artists/{id}/blocks/artist-clips` answer and extracts unique `clip` objects. */
export function yandexClipsIn(json: unknown): YaClip[] {
  const found: YaClip[] = []
  const seen = new Set<string | number>()
  const walk = (node: unknown) => {
    if (!node || typeof node !== 'object') return
    if (Array.isArray(node)) {
      for (const item of node) walk(item)
      return
    }
    for (const [k, v] of Object.entries(node)) {
      if (k === 'clip' && v && typeof v === 'object' && !Array.isArray(v)) {
        const clip = v as YaClip
        const key = clip.id ?? clip.cover?.videoUrl ?? clip.title ?? found.length
        if (!seen.has(key)) {
          seen.add(key)
          found.push(clip)
        }
      } else {
        walk(v)
      }
    }
  }
  walk(json)
  return found
}

const comparableTitle = (s: string | undefined | null) =>
  (s ?? '').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').trim()

const artistClipsCache = new Map<string, YaClip[]>()

export interface YaTrackVideo {
  url: string
  vertical: boolean
  source: 'yandex-clip'
}

/** Yandex's 10s horizontal artist-clip loop for [t] (vertical 9:16 videoshots are skipped). */
export async function trackVideo(t: Track): Promise<YaTrackVideo | null> {
  if (!t.ya) return null
  let artistIdRaw = t.artists.find((a) => a.id.startsWith('ya:a:'))?.id.slice('ya:a:'.length)
  if (!artistIdRaw) {
    try {
      const list = await yaPostForm<YaTrack[]>('tracks', { 'track-ids': trackKey(t) })
      const raw = list?.[0]?.artists?.[0]?.id
      if (raw != null) artistIdRaw = String(raw)
    } catch {
      artistIdRaw = undefined
    }
  }
  if (!artistIdRaw) return null
  let clips = artistClipsCache.get(artistIdRaw)
  if (!clips) {
    try {
      const raw = await yaGet(`artists/${artistIdRaw}/blocks/artist-clips`)
      clips = yandexClipsIn(raw)
      if (artistClipsCache.size > 60) artistClipsCache.clear()
      artistClipsCache.set(artistIdRaw, clips)
    } catch {
      clips = []
    }
  }
  const wanted = comparableTitle(t.title)
  if (!wanted) return null
  const clip = clips.find((c) => {
    const title = comparableTitle(c.title)
    return title && (title === wanted || title.startsWith(`${wanted} `)) && !!c.cover?.videoUrl
  })
  return clip?.cover?.videoUrl ? { url: clip.cover.videoUrl, vertical: false, source: 'yandex-clip' } : null
}
