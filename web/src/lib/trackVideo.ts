// Moving backdrop video resolution for the full players, following the Android app's
// MusicViewModel / TrackVideo logic (horizontal backdrop videos):
// - Yandex Music: artist-clips 10s horizontal loop immediately while looking up a full official
//   YouTube clip if available, else YouTube search.
// - YouTube Music: paired music video + segmentMap (or the track itself if OMV/UGC), live HLS for
//   broadcasts, else official YouTube video search.
// - Spotify: resolved YouTube videoId from Spotify audio matcher -> YouTube clip.
// - SoundCloud: official music video search on YouTube Music.

import type { Track } from './catalog'
import * as spotify from './services/spotify'
import * as yandex from './services/yandex'
import * as youtube from './services/youtube'

export interface VideoSegment {
  trackStartMs: number
  videoStartMs: number
  durationMs: number
}

export interface TrackVideo {
  trackId: string
  url: string
  loop: boolean
  vertical: boolean
  hls: boolean
  bridge: boolean
  segments: VideoSegment[]
  source: 'yandex-clip' | 'youtube' | 'mock'
}

/** Where the video should be (in seconds) while the audio track is at [trackSec]. */
export function videoPositionFor(video: Pick<TrackVideo, 'segments'>, trackSec: number): number {
  const trackMs = Math.max(0, trackSec * 1000)
  if (!video.segments.length) return Math.max(0, trackSec)
  let segment = video.segments[0]
  for (const s of video.segments) {
    if (trackMs >= s.trackStartMs) segment = s
    else break
  }
  return Math.max(0, (segment.videoStartMs + (trackMs - segment.trackStartMs)) / 1000)
}

export interface VideoOptions {
  yandex: boolean
  youtube: boolean
}

const CACHE_MAX = 60
const cache = new Map<string, TrackVideo | null>()

function cacheGet(key: string): TrackVideo | null | undefined {
  if (!cache.has(key)) return undefined
  const val = cache.get(key)
  cache.delete(key)
  cache.set(key, val!)
  return val
}

function cacheSet(key: string, val: TrackVideo | null) {
  cache.delete(key)
  if (cache.size >= CACHE_MAX) {
    const oldest = cache.keys().next().value
    if (oldest) cache.delete(oldest)
  }
  cache.set(key, val)
}

async function resolveYouTubeVideo(t: Track, videoId: string | null): Promise<TrackVideo | null> {
  const artist = t.artists[0]?.name
  const mv = await youtube.musicVideo(videoId, t.title, artist, t.duration)
  if (!mv) return null
  const stream = await youtube.videoStream(mv.videoId, false)
  if (!stream) return null
  return {
    trackId: t.id,
    url: stream.url,
    // Paired clips (or OMV tracks themselves) stay synced 1:1 / via segmentMap; unpaired search hits loop gently.
    loop: !mv.paired,
    vertical: false,
    hls: stream.hls,
    bridge: stream.bridge,
    segments: mv.segments,
    source: 'youtube',
  }
}

/** Finds a background video for [t], calling [onPartial] if a quick loop arrives before a full clip. */
export async function resolveTrackVideo(
  t: Track,
  opts: VideoOptions,
  onPartial?: (video: TrackVideo) => void,
): Promise<TrackVideo | null> {
  // Optional test/dev hook so headless tests can inspect real video rendering on mock tracks.
  const mockOverride = (globalThis as { __ycMockVideo?: Partial<TrackVideo> | ((track: Track) => Partial<TrackVideo> | null) }).__ycMockVideo
  if (mockOverride) {
    const data = typeof mockOverride === 'function' ? mockOverride(t) : mockOverride
    if (data?.url) {
      return {
        trackId: t.id,
        url: data.url,
        loop: data.loop ?? true,
        vertical: data.vertical ?? false,
        hls: data.hls ?? false,
        bridge: data.bridge ?? false,
        segments: data.segments ?? [],
        source: 'mock',
      }
    }
  }

  // Stand-in design tracks without a live service have no remote video unless mocked above.
  if (!t.sc && !t.ya && !t.yt && !t.sp) return null
  if (!opts.yandex && !opts.youtube) return null

  const key = `${t.id}|ya:${opts.yandex ? 1 : 0}|yt:${opts.youtube ? 1 : 0}`
  const hit = cacheGet(key)
  if (hit !== undefined) return hit

  let result: TrackVideo | null = null
  try {
    if (t.service === 'ya' && t.ya) {
      const own = opts.yandex ? await yandex.trackVideo(t) : null
      if (own) {
        const clip: TrackVideo = {
          trackId: t.id,
          url: own.url,
          loop: true,
          vertical: false,
          hls: false,
          bridge: false,
          segments: [],
          source: own.source,
        }
        onPartial?.(clip)
        result = (opts.youtube ? await resolveYouTubeVideo(t, null) : null) ?? clip
      } else if (opts.youtube) {
        result = await resolveYouTubeVideo(t, null)
      }
    } else if (t.service === 'yt' && t.yt) {
      if (opts.youtube) {
        if (t.live) {
          const s = await youtube.videoStream(t.yt.videoId, true)
          if (s) {
            result = {
              trackId: t.id,
              url: s.url,
              loop: true,
              vertical: false,
              hls: s.hls,
              bridge: s.bridge,
              segments: [],
              source: 'youtube',
            }
          }
        } else {
          result = await resolveYouTubeVideo(t, t.yt.videoId)
        }
      }
    } else if (t.service === 'sp' && t.sp) {
      if (opts.youtube) {
        const ytId = await spotify.awaitYouTubeVideoId(t.id)
        result = await resolveYouTubeVideo(t, ytId)
      }
    } else if (t.service === 'sc') {
      if (opts.youtube) {
        result = await resolveYouTubeVideo(t, null)
      }
    }
  } catch {
    result = null
  }

  cacheSet(key, result)
  return result
}
