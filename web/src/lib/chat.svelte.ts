// Music chat between YouCloud friends (supabase/migrations/20261121150000_music_chat.sql):
// friends send playable tracks & albums with reactions (emoji) and 1–5 ratings.

import { untrack } from 'svelte'
import { tr } from './i18n.svelte'
import type { RealtimeChannel } from '@supabase/supabase-js'
import { artistNames, type Service, type Track, type TrackSet } from './catalog'
import { social } from './social.svelte'
import { app, openPanel } from './state.svelte'
import { supabase } from './supabase'
import { toast } from './toast.svelte'

export interface ChatReaction {
  user_id: string
  emoji?: string | null
  rating?: number | null
  updated_at?: string | null
}

export interface ChatMessage {
  id: string
  sender_id: string
  recipient_id?: string | null
  kind: 'track' | 'album'
  service: string
  item_url: string
  title: string
  artist: string
  cover_url?: string | null
  duration_ms?: number | null
  track_count?: number | null
  read_at?: string | null
  created_at?: string | null
  reactions?: ChatReaction[]
  sender_nick?: string | null
  sender_name?: string | null
  sender_color?: string | null
  sender_avatar_v?: number
}

export interface ChatThreadSummary {
  peer_id: string
  nick: string
  name?: string | null
  color?: string | null
  avatar_v: number
  unread_count: number
  last_message?: ChatMessage | null
}

export interface ChatInbox {
  unread_total: number
  new_items: ChatMessage[]
  threads: ChatThreadSummary[]
}

export interface ChatSharePayload {
  kind: 'track' | 'album'
  service: 'soundcloud' | 'yandex' | 'youtube' | 'spotify'
  itemUrl: string
  title: string
  artist: string
  coverUrl: string | null
  durationMs: number | null
  trackCount: number | null
}

export const QUICK_EMOJIS = ['👍', '👎', '💩', '🤡', '❤️', '🔥', '😂'] as const

export interface RatingOption {
  score: 1 | 2 | 3 | 4 | 5
  label: string
  color: string | null
}

export const RATING_OPTIONS: RatingOption[] = [
  { score: 1, label: 'мимо', color: '#6b7280' },
  { score: 2, label: 'вяло', color: '#5c7c99' },
  { score: 3, label: 'норм', color: '#9c8c5e' },
  { score: 4, label: 'качает', color: '#d47c48' },
  { score: 5, label: 'топ', color: null },
]

export const DB_SERVICE_MAP: Record<Service, 'soundcloud' | 'yandex' | 'youtube' | 'spotify'> = {
  sc: 'soundcloud',
  ya: 'yandex',
  yt: 'youtube',
  sp: 'spotify',
}

export const WEB_SERVICE_MAP: Record<string, Service> = {
  soundcloud: 'sc',
  yandex: 'ya',
  youtube: 'yt',
  spotify: 'sp',
}

export const chat = $state({
  inbox: { unread_total: 0, new_items: [], threads: [] } as ChatInbox,
  loaded: false,
  activePeerId: null as string | null,
  modalOpen: false,
  messages: {} as Record<string, ChatMessage[]>,
  loadingPeer: null as string | null,
  shareTarget: null as ChatSharePayload | null,
})

function canonicalTrackUrl(t: Track): string | null {
  if (t.link?.startsWith('http')) return t.link
  if (t.ya) {
    return t.ya.albumId
      ? `https://music.yandex.ru/album/${t.ya.albumId}/track/${t.ya.trackId}`
      : `https://music.yandex.ru/track/${t.ya.trackId}`
  }
  if (t.yt?.videoId) return `https://music.youtube.com/watch?v=${t.yt.videoId}`
  if (t.sp?.id) return `https://open.spotify.com/track/${t.sp.id}`
  return null
}

function canonicalSetUrl(s: TrackSet): string | null {
  if (s.link?.startsWith('http')) return s.link
  if (s.id.startsWith('ya:al:')) return `https://music.yandex.ru/album/${s.id.slice('ya:al:'.length)}`
  if (s.id.startsWith('sp:al:')) return `https://open.spotify.com/album/${s.id.slice('sp:al:'.length)}`
  if (s.id.startsWith('yt:')) return `https://music.youtube.com/playlist?list=${s.id.slice('yt:'.length)}`
  return null
}

export function sharePayloadFromTrack(t: Track | null | undefined): ChatSharePayload | null {
  if (!t || t.live) return null
  const itemUrl = canonicalTrackUrl(t)
  if (!itemUrl) return null
  return {
    kind: 'track',
    service: DB_SERVICE_MAP[t.service],
    itemUrl,
    title: t.title,
    artist: artistNames(t),
    coverUrl: t.cover?.startsWith('http') ? t.cover : null,
    durationMs: t.duration > 0 ? Math.round(t.duration * 1000) : null,
    trackCount: null,
  }
}

export function sharePayloadFromSet(s: TrackSet | null | undefined): ChatSharePayload | null {
  if (!s || s.kind === 'liked' || s.kind === 'station' || s.kind === 'personal') return null
  const itemUrl = canonicalSetUrl(s)
  if (!itemUrl) return null
  return {
    kind: 'album',
    service: DB_SERVICE_MAP[s.service],
    itemUrl,
    title: s.title,
    artist: s.artist?.name || s.subtitle || '',
    coverUrl: s.cover?.startsWith('http') ? s.cover : null,
    durationMs: null,
    trackCount: s.tracks.length > 0 ? s.tracks.length : null,
  }
}

export interface GroupedEmojiReaction {
  emoji: string
  count: number
  mine: boolean
}

export function groupedReactions(reactions: ChatReaction[] | undefined, myUserId: string | undefined | null): GroupedEmojiReaction[] {
  if (!reactions?.length) return []
  const counts = new Map<string, number>()
  const mine = new Set<string>()
  for (const r of reactions) {
    const emoji = r.emoji?.trim()
    if (!emoji) continue
    counts.set(emoji, (counts.get(emoji) ?? 0) + 1)
    if (myUserId && r.user_id === myUserId) mine.add(emoji)
  }
  return [...counts.entries()].map(([emoji, count]) => ({ emoji, count, mine: mine.has(emoji) }))
}

export function displayRatingOf(reactions: ChatReaction[] | undefined, myUserId: string | undefined | null): number | null {
  const valid = (reactions ?? []).filter((r) => typeof r.rating === 'number' && r.rating >= 1 && r.rating <= 5)
  if (!valid.length) return null
  const peer = myUserId ? valid.find((r) => r.user_id !== myUserId)?.rating : null
  return peer ?? valid[0].rating ?? null
}

export function peerUnreadCount(peerId: string): number {
  return chat.inbox.threads.find((t) => t.peer_id === peerId)?.unread_count ?? 0
}

export async function loadInbox() {
  if (!social.me) return
  const { data, error } = await supabase.rpc('chat_inbox')
  if (error) throw error
  if (data) {
    const raw = data as Partial<ChatInbox>
    chat.inbox = {
      unread_total: raw.unread_total ?? 0,
      new_items: Array.isArray(raw.new_items) ? raw.new_items : [],
      threads: Array.isArray(raw.threads) ? raw.threads : [],
    }
    chat.loaded = true
  }
}

export async function loadThread(peerId: string) {
  if (!social.me || !peerId) return
  chat.loadingPeer = peerId
  try {
    const { data, error } = await supabase.rpc('chat_messages_with', { peer: peerId, p_limit: 80 })
    if (error) throw error
    chat.messages = { ...chat.messages, [peerId]: Array.isArray(data) ? (data as ChatMessage[]) : [] }
  } finally {
    if (chat.loadingPeer === peerId) chat.loadingPeer = null
  }
}

export async function markRead(peerId: string) {
  const me = untrack(() => social.me)
  if (!me || !peerId) return
  // Optimistically zero unread locally so badges feel immediate.
  const inbox = untrack(() => chat.inbox)
  const thread = inbox.threads.find((t) => t.peer_id === peerId)
  if (thread && thread.unread_count > 0) {
    const drop = thread.unread_count
    chat.inbox = {
      unread_total: Math.max(0, inbox.unread_total - drop),
      new_items: inbox.new_items.map((m) => (m.sender_id === peerId && !m.read_at ? { ...m, read_at: new Date().toISOString() } : m)),
      threads: inbox.threads.map((t) => (t.peer_id === peerId ? { ...t, unread_count: 0 } : t)),
    }
  }
  await supabase.rpc('mark_chat_read', { peer: peerId }).then(
    () => {},
    () => {},
  )
}

export async function sendToFriends(recipients: string[], payload: ChatSharePayload): Promise<number> {
  if (!social.me) throw new Error(tr('Войди в аккаунт YouCloud'))
  const { data, error } = await supabase.rpc('send_chat_item', {
    recipients,
    p_kind: payload.kind,
    p_service: payload.service,
    p_item_url: payload.itemUrl,
    p_title: payload.title,
    p_artist: payload.artist,
    p_cover_url: payload.coverUrl,
    p_duration_ms: payload.durationMs,
    p_track_count: payload.trackCount,
  })
  if (error) throw error
  void loadInbox().catch(() => {})
  if (chat.activePeerId && recipients.includes(chat.activePeerId)) {
    void loadThread(chat.activePeerId).catch(() => {})
  }
  return Number(data ?? 0)
}

export async function reactToMessage(
  messageId: string,
  peerId: string,
  opts: { emoji?: string | null; clearEmoji?: boolean; rating?: number | null; clearRating?: boolean },
) {
  const uid = social.me?.id
  if (!uid) return
  const list = chat.messages[peerId]
  if (list) {
    chat.messages = {
      ...chat.messages,
      [peerId]: list.map((m) => {
        if (m.id !== messageId) return m
        const cur = m.reactions?.find((r) => r.user_id === uid)
        const nextEmoji = opts.clearEmoji ? null : opts.emoji !== undefined ? opts.emoji : cur?.emoji ?? null
        const nextRating = opts.clearRating ? null : opts.rating !== undefined ? opts.rating : cur?.rating ?? null
        const rest = (m.reactions ?? []).filter((r) => r.user_id !== uid)
        const next = nextEmoji || nextRating ? [...rest, { user_id: uid, emoji: nextEmoji, rating: nextRating }] : rest
        return { ...m, reactions: next }
      }),
    }
  }
  const { data, error } = await supabase.rpc('set_chat_reaction', {
    p_message_id: messageId,
    p_emoji: opts.emoji ?? null,
    p_clear_emoji: Boolean(opts.clearEmoji),
    p_rating: opts.rating ?? null,
    p_clear_rating: Boolean(opts.clearRating),
  })
  if (!error && Array.isArray(data) && chat.messages[peerId]) {
    chat.messages = {
      ...chat.messages,
      [peerId]: chat.messages[peerId].map((m) => (m.id === messageId ? { ...m, reactions: data as ChatReaction[] } : m)),
    }
  }
}

export async function deleteMessage(messageId: string, peerId: string) {
  const { error } = await supabase.rpc('delete_chat_message', { p_message_id: messageId })
  if (error) throw error
  if (chat.messages[peerId]) {
    chat.messages = {
      ...chat.messages,
      [peerId]: chat.messages[peerId].filter((m) => m.id !== messageId),
    }
  }
  void loadInbox().catch(() => {})
}

export function openChat(peerId: string) {
  chat.activePeerId = peerId
  void loadThread(peerId).catch(() => {})
  void markRead(peerId)
  if (typeof innerWidth === 'number' && innerWidth <= 1040) {
    chat.modalOpen = true
  } else {
    chat.modalOpen = false
    if (!app.panelOpen || app.panel !== 'friends') {
      openPanel('friends')
    }
  }
}

export function closeChat() {
  chat.activePeerId = null
  chat.modalOpen = false
}

export function openShareDialog(payload: ChatSharePayload) {
  if (!social.me) {
    toast(tr('Войди в аккаунт YouCloud, чтобы делиться музыкой с друзьями'))
    return
  }
  chat.shareTarget = payload
}

export function closeShareDialog() {
  chat.shareTarget = null
}

let chatChannel: RealtimeChannel | null = null
let chatTimer: ReturnType<typeof setTimeout> | undefined

function watchChat(on: boolean) {
  if (!on) {
    chatChannel?.unsubscribe()
    chatChannel = null
    clearTimeout(chatTimer)
    return
  }
  if (chatChannel) return
  const reload = () => {
    clearTimeout(chatTimer)
    chatTimer = setTimeout(() => {
      loadInbox().catch(() => {})
      const active = chat.activePeerId
      if (active) {
        loadThread(active)
          .then(() => {
            const msgs = chat.messages[active] ?? []
            if (msgs.some((m) => m.sender_id === active && !m.read_at)) {
              void markRead(active)
            }
          })
          .catch(() => {})
      }
    }, 350)
  }
  chatChannel = supabase.channel('yc-chat')
  for (const table of ['chat_messages', 'chat_reactions']) {
    chatChannel.on('postgres_changes', { event: '*', schema: 'public', table }, reload)
  }
  chatChannel.subscribe()
}

let watchingUid: string | null = null
$effect.root(() => {
  $effect(() => {
    const uid = social.me?.id ?? null
    if (uid === watchingUid) return
    watchingUid = uid
    if (uid) {
      untrack(() => {
        loadInbox().catch(() => {})
        watchChat(true)
      })
    } else {
      chat.inbox = { unread_total: 0, new_items: [], threads: [] }
      chat.loaded = false
      chat.activePeerId = null
      chat.modalOpen = false
      chat.messages = {}
      watchChat(false)
    }
  })
})
