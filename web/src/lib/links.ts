// A track's page on its service, as friends' "now playing" and profile showcases carry it, turned
// back into something to play or open — as the app's SharedLinks opens shared links.

import { tr } from './i18n.svelte'
import * as soundcloud from './services/soundcloud'
import * as spotify from './services/spotify'
import * as yandex from './services/yandex'
import * as youtube from './services/youtube'
import { go, playQueue } from './state.svelte'
import { reason, toast } from './toast.svelte'

export function videoIdOf(url: URL): string | null {
  const host = url.hostname.replace(/^(www|m)\./, '')
  if (host === 'youtu.be') return url.pathname.slice(1, 12) || null
  if (host === 'youtube.com' || host === 'music.youtube.com') return url.searchParams.get('v')
  return null
}

/** Plays (or opens) what [link] points at; [context] names where it came from. */
export async function openLink(link: string, context = ''): Promise<void> {
  try {
    const normalized = link.startsWith('spotify:')
      ? (() => {
          const [, kind, id] = link.split(':')
          return kind && id ? `https://open.spotify.com/${kind}/${id}` : link
        })()
      : link
    const url = new URL(normalized)
    const host = url.hostname.replace(/^(www|m)\./, '')
    if (host === 'soundcloud.com' || host === 'on.soundcloud.com') {
      const found = await soundcloud.resolve(normalized)
      if (!found) throw new Error(tr('SoundCloud не узнал ссылку'))
      if (found.kind === 'track') playQueue([found.id], 0, context, null, { kind: 'related' })
      else go(`${found.kind === 'set' ? 'set' : 'artist'}/${found.id}`)
      return
    }
    if (host === 'open.spotify.com' || host === 'play.spotify.com') {
      const found = await spotify.resolve(normalized)
      if (!found) throw new Error(tr('Spotify не узнал ссылку'))
      if (found.kind === 'track') playQueue([found.id], 0, context, null, { kind: 'related' })
      else go(`${found.kind === 'set' ? 'set' : 'artist'}/${found.id}`)
      return
    }
    if (host.startsWith('music.yandex.')) {
      const track = url.pathname.match(/\/track\/(\d+)/)?.[1]
      const album = url.pathname.match(/\/album\/(\d+)/)?.[1]
      const artistId = url.pathname.match(/\/artist\/(\d+)/)?.[1]
      if (track) {
        const id = await yandex.trackByKey(album ? `${track}:${album}` : track)
        if (!id) throw new Error(tr('Яндекс не нашёл трек'))
        playQueue([id], 0, context)
      } else if (album) {
        go(`set/ya:al:${album}`)
      } else if (artistId) {
        go(`artist/ya:a:${artistId}`)
      } else {
        throw new Error(tr('ссылка Яндекса без трека'))
      }
      return
    }
    if ((host === 'youtube.com' || host === 'music.youtube.com') && url.pathname.startsWith('/channel/')) {
      const cid = url.pathname.slice('/channel/'.length).split('/')[0]
      if (cid) {
        go(`artist/yt:${cid}`)
        return
      }
    }
    if ((host === 'youtube.com' || host === 'music.youtube.com') && url.searchParams.get('list')) {
      const listId = url.searchParams.get('list')!
      go(`set/yt:${listId}`)
      return
    }
    const videoId = videoIdOf(url)
    if (videoId) {
      const id = await youtube.trackOf(videoId)
      if (!id) throw new Error(tr('YouTube не отдал трек'))
      playQueue([id], 0, context, null, { kind: 'related' })
      return
    }
    throw new Error(tr('ссылка на неизвестный сервис'))
  } catch (e) {
    toast(tr('Не получилось включить: %s', reason(e)))
  }
}
