<script lang="ts">
  import { i18n, setLang, tr, type Lang } from '../lib/i18n.svelte'
  import { transparentInMasaki } from '../lib/masaki.svelte'
  import { plural } from '../lib/format'
  import { SERVICES, type Service } from '../lib/catalog'
  import { openLink } from '../lib/links'
  import { avatarUrl, setShareListening, shownName, signOut, social, socialMessage, type ShowcaseItem, type ShowcaseSlot } from '../lib/social.svelte'
  import AccountForm from '../components/AccountForm.svelte'
  import ShowcasePicker from '../components/ShowcasePicker.svelte'
  import { accounts } from '../lib/accounts.svelte'
  import * as live from '../lib/live'
  import { connect, connectSoundCloud, connectSpotify, disconnect, refreshYouTube } from '../lib/login'
  import { diagnose } from '../lib/services/youtube'
  import { clearAudioCache as clearSpotifyAudioCache } from '../lib/services/spotify'
  import { app, PLAYER_LOOKS, remember, setMultiServiceWave, WAVE_LOOKS, type PlayerLook, type SpotifyAudioPriority, type ThemeMode } from '../lib/state.svelte'
  import { reason, toast } from '../lib/toast.svelte'
  import AppIcon from '../components/AppIcon.svelte'
  import Avatar from '../components/Avatar.svelte'
  import ButtonGroup from '../components/ButtonGroup.svelte'
  import ConnectionCheck from '../components/ConnectionCheck.svelte'
  import ExtensionCard from '../components/ExtensionCard.svelte'
  import HelperCard from '../components/HelperCard.svelte'
  import Cover from '../components/Cover.svelte'
  import Icon from '../components/Icon.svelte'
  import PageHeader from '../components/PageHeader.svelte'
  import ServiceGlyph from '../components/ServiceGlyph.svelte'
  import Slider from '../components/Slider.svelte'
  import Switch from '../components/Switch.svelte'

  const loginHint: Record<Service, string> = {
    sc: tr('Возьму сессию soundcloud.com из этого браузера или открою вход'),
    ya: tr('Откроется вход Яндекс ID, вкладка закроется сама'),
    yt: tr('Вход этого браузера на youtube.com — откроется вход Google'),
    sp: tr('Возьму сессию open.spotify.com из этого браузера или открою вход'),
  }

  const accountName = (svc: Service) =>
    svc === 'sc'
      ? accounts.sc?.name
      : svc === 'ya'
        ? accounts.ya
          ? `${accounts.ya.name}${accounts.ya.plus ? tr(' · Плюс') : tr(' · без Плюса: 30 секунд')}`
          : null
        : svc === 'sp'
          ? accounts.sp?.name
          : accounts.yt
            ? accounts.ytName ?? tr('Вход этого браузера есть, но YouTube отвечает как гостю')
            : null

  let busy = $state<Service | null>(null)
  let ytReport = $state<string[] | null>(null)
  let ytChecking = $state(false)

  async function checkYouTube() {
    ytChecking = true
    try {
      ytReport = await diagnose()
      await refreshYouTube()
    } finally {
      ytChecking = false
    }
  }
  let errors = $state<Partial<Record<Service, string>>>({})
  let pasting = $state<'sc' | 'sp' | null>(null)
  let pasted = $state('')

  async function signIn(svc: Service) {
    busy = svc
    errors[svc] = ''
    try {
      await connect(svc)
    } catch (e) {
      errors[svc] = reason(e)
      toast(errors[svc]!)
    } finally {
      busy = null
    }
  }

  async function usePasted(svc: Service) {
    if (svc !== 'sc' && svc !== 'sp') return
    busy = svc
    errors[svc] = ''
    try {
      if (svc === 'sc') await connectSoundCloud(pasted)
      else await connectSpotify(pasted)
      pasting = null
      pasted = ''
    } catch (e) {
      errors[svc] = reason(e)
    } finally {
      busy = null
    }
  }

  let editingSlot = $state<ShowcaseSlot | null>(null)
  const editingItem = $derived(
    !social.me || !editingSlot ? null : editingSlot === 'fav_artist' ? social.me.fav_artist : editingSlot === 'fav_album' ? social.me.fav_album : social.me.fav_track,
  )

  const showcase = $derived(
    social.me
      ? ([
          ['fav_artist', tr('Исполнитель'), social.me.fav_artist, true],
          ['fav_track', tr('Трек'), social.me.fav_track, false],
          ['fav_album', tr('Альбом'), social.me.fav_album, false],
        ] as [ShowcaseSlot, string, ShowcaseItem | null | undefined, boolean][])
      : [],
  )
  const friendCount = $derived(social.friends.filter((p) => p.relation === 'friend').length)

  /** A new language: the page starts over in it, the services' own words with it. */
  function pickLanguage(lang: Lang) {
    if (lang === i18n.lang) return
    setLang(lang)
    location.reload()
  }

  const transparent = $derived(transparentInMasaki())
  const spotifyPriorityHint = $derived.by(() => {
    const ytConnected = accounts.yt
    const scConnected = !!accounts.sc
    const yaConnected = !!accounts.ya
    if (!ytConnected && !scConnected && !yaConnected) {
      return tr('Ни один сервис воспроизведения не подключён — войди в YouTube Music, SoundCloud или Яндекс Музыку в «Сервисах»')
    }
    if (app.spotifyAudioPriority === 'sc' && !scConnected) {
      return tr('SoundCloud не подключён — треки Spotify будут подбираться через подключённые сервисы')
    }
    if (app.spotifyAudioPriority === 'yt' && !ytConnected) {
      return tr('YouTube Music не подключён — треки Spotify будут подбираться через подключённые сервисы')
    }
    return app.spotifyAudioPriority === 'sc'
      ? tr('Сначала ищет на SoundCloud (с допуском несовпадения имени канала), при отсутствии — YouTube и Яндекс')
      : tr('Сначала ищет на YouTube Music, при отсутствии — SoundCloud и Яндекс')
  })

  const BLUR_PRESETS = [
    { value: 0, label: tr('Чётко') },
    { value: 14, label: tr('Мягко') },
    { value: 30, label: tr('Атмосфера') },
  ]
  function setVideoBlur(px: number) {
    const clamped = Math.max(0, Math.min(48, Math.round(px)))
    app.playerVideoBlur = clamped
    remember('playerVideoBlur', clamped)
  }

  const WAVE_OPACITY_PRESETS = [
    { value: 45, label: tr('Мягко') },
    { value: 78, label: tr('Заметно') },
    { value: 100, label: tr('Плотно') },
  ]
  function setWaveVideoOpacity(pct: number) {
    const clamped = Math.max(15, Math.min(100, Math.round(pct)))
    app.waveVideoOpacity = clamped
    remember('waveVideoOpacity', clamped)
  }

  type NavId = 'account' | 'services' | 'look' | 'library' | 'network' | 'about'
  const navItems: { id: NavId; icon: string; label: string }[] = [
    { id: 'account', icon: 'person', label: tr('Аккаунт') },
    { id: 'services', icon: 'tune', label: tr('Сервисы') },
    { id: 'look', icon: 'palette', label: tr('Оформление и плеер') },
    { id: 'library', icon: 'library_music', label: tr('Медиатека') },
    { id: 'network', icon: 'network_check', label: tr('Связь с сервисами') },
    { id: 'about', icon: 'translate', label: tr('Язык') },
  ]
  let activeNav = $state<NavId>('account')
  let contentEl = $state<HTMLDivElement>()

  function jumpTo(id: NavId) {
    activeNav = id
    contentEl?.querySelector<HTMLElement>(`[data-sec="${id}"]`)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  $effect(() => {
    const root = contentEl
    if (!root) return
    const sections = [...root.querySelectorAll<HTMLElement>('[data-sec]')]
    if (!sections.length) return
    const observer = new IntersectionObserver(
      (entries) => {
        const visible = entries.filter((e) => e.isIntersecting).sort((a, b) => b.intersectionRatio - a.intersectionRatio)[0]
        const id = visible?.target.getAttribute('data-sec') as NavId | null
        if (id) activeNav = id
      },
      { threshold: [0.2, 0.5], rootMargin: '-10% 0px -55% 0px' },
    )
    sections.forEach((s) => observer.observe(s))
    return () => observer.disconnect()
  })
</script>

<PageHeader title={tr('Настройки')} subtitle={tr('Аккаунты, оформление и сайт')} />

<div class="layout">
  <aside class="rail glass rise" aria-label={tr('Разделы')}>
    {#if social.me}
      <div class="rail-me">
        <Avatar name={shownName(social.me)} color={social.me.color} src={avatarUrl(social.me)} size={42} />
        <div class="rail-who">
          <span class="ellipsis rail-name">{shownName(social.me)}</span>
          <span class="ellipsis muted rail-nick">@{social.me.nick}</span>
        </div>
      </div>
    {/if}
    <nav class="seg-list compact rail-nav">
      {#each navItems as item (item.id)}
        <button class="seg-item nav-btn" class:on={activeNav === item.id} onclick={() => jumpTo(item.id)}>
          <Icon name={item.icon} fill={activeNav === item.id} size={20} />
          <span class="ellipsis">{item.label}</span>
        </button>
      {/each}
    </nav>
  </aside>

  <div class="content" bind:this={contentEl}>
    <div class="status-cards">
      <ExtensionCard always />
      <HelperCard />
    </div>

    <section class="card glass rise" data-sec="account">
      {#if social.me}
        {@const me = social.me}
        <div class="me">
          <span class="me-avatar"><Avatar name={shownName(me)} color={me.color} src={avatarUrl(me)} size={80} /></span>
          <div class="me-info">
            <span class="overline">{tr('Аккаунт YouCloud')}</span>
            <h2 class="headline">{shownName(me)}</h2>
            <p class="muted">@{me.nick} · {plural(friendCount, 'друг', 'друга', 'друзей')}</p>
          </div>
          <button class="btn tonal small signout" onclick={() => signOut()}>{tr('Выйти из YouCloud')}</button>
        </div>

        <p class="overline label">{tr('Витрина')}</p>
        <div class="showcase">
          {#each showcase as [slot, label, item, round] (slot)}
            <div class="tile">
              <button
                type="button"
                class="tile-main"
                onclick={() => (item?.link ? openLink(item.link, tr('Витрина: %s', label)) : (editingSlot = slot))}
              >
                <span class="tile-art" class:round>
                  <Cover seed={label + (item?.title ?? '')} color={me.color ?? '#9CC2A2'} src={item?.cover} kind={round ? 'artist' : 'album'} />
                </span>
                <span class="tile-meta">
                  <span class="overline tiny">{label}</span>
                  <span class="ellipsis tile-title">{item?.title ?? tr('Не выбран')}</span>
                  {#if item?.subtitle}<span class="ellipsis muted tile-sub">{item.subtitle}</span>{/if}
                </span>
              </button>
              <button
                type="button"
                class="icon-btn s tile-edit"
                onclick={() => (editingSlot = slot)}
                aria-label={tr('Изменить: %s', label)}
                title={tr('Изменить: %s', label)}
              >
                <Icon name="edit" size={16} />
              </button>
            </div>
          {/each}
        </div>
        <p class="muted small-note">{tr('Нажми на карточку или карандаш, чтобы выбрать любимое для профиля.')}</p>
        <ShowcasePicker slot={editingSlot} current={editingItem} onclose={() => (editingSlot = null)} />

        <div class="seg-list compact inner-seg">
          <div class="seg-item seg-row">
            <div>
              <span class="t-name">{tr('Показывать, что я слушаю')}</span>
              <span class="muted t-sub">{tr('Друзья видят твой трек в реальном времени')}</span>
            </div>
            <Switch
              checked={me.share_listening}
              label={tr('Показывать, что я слушаю')}
              onchange={(v) => setShareListening(v).catch((e) => toast(socialMessage(e)))}
            />
          </div>
        </div>
      {:else}
        <div class="acc-empty">
          <div class="acc-pitch">
            <span class="overline">{tr('Аккаунт YouCloud')}</span>
            <h2 class="headline title acc-title">{tr('Друзья и витрина')}</h2>
            <p class="muted">{tr('Взаимные подписки, лайки на телефоне и статус прослушивания.')}</p>
          </div>
          <AccountForm />
        </div>
      {/if}
    </section>

    <section class="card glass rise" data-sec="services">
      <div class="card-head">
        <div>
          <h2 class="headline title">{tr('Сервисы')}</h2>
          <p class="muted lead">{tr('Токены хранятся только в этом браузере и уходят только в свой сервис — через Worker или расширение.')}</p>
        </div>
      </div>
      <div class="seg-list">
        {#each SERVICES as s (s.id)}
          {@const name = accountName(s.id)}
          <div class="seg-item svc-item">
            <div class="account">
              <span class="glyph" class:on={!!name}><ServiceGlyph service={s.id} size={24} /></span>
              <div class="acc-text">
                <span class="acc-name">{s.name}</span>
                <span class="muted acc-sub" class:err={!!errors[s.id]}>{errors[s.id] || name || loginHint[s.id]}</span>
              </div>
              {#if s.id === 'yt' && name}
                <a class="btn tonal small" href="https://music.youtube.com/" target="_blank" rel="noreferrer">youtube.com</a>
              {:else if name}
                <button class="btn glassy small" onclick={() => disconnect(s.id)}>{tr('Выйти')}</button>
              {:else}
                <button class="btn filled small" disabled={busy === s.id} onclick={() => signIn(s.id)}>
                  <Icon name="login" size={18} />{busy === s.id ? tr('Жду вход…') : tr('Войти')}
                </button>
              {/if}
            </div>

            {#if s.id === 'yt' && accounts.yt && !accounts.ytName}
              <div class="diag">
                <button class="btn tonal small" disabled={ytChecking} onclick={checkYouTube}>
                  <Icon name="network_check" size={18} />{ytChecking ? tr('Проверяю…') : tr('Проверить вход YouTube')}
                </button>
                {#if ytReport}
                  <pre class="report">{ytReport.join('\n')}</pre>
                {/if}
              </div>
            {/if}

            {#if (s.id === 'sc' || s.id === 'sp') && !name}
              {#if pasting === s.id}
                <div class="paste">
                  <label class="tonal-field paste-input">
                    <Icon name="key" size={18} />
                    <input
                      bind:value={pasted}
                      placeholder={s.id === 'sc' ? tr('oauth_token с soundcloud.com') : tr('cookie sp_dc с open.spotify.com')}
                      spellcheck="false"
                      autocomplete="off"
                    />
                  </label>
                  <button class="btn tonal small" disabled={!pasted.trim() || busy === s.id} onclick={() => usePasted(s.id)}>
                    {tr('Подключить')}
                  </button>
                </div>
              {:else}
                <button
                  class="btn text small paste-link"
                  onclick={() => {
                    pasting = s.id === 'sc' ? 'sc' : 'sp'
                    pasted = ''
                  }}
                >
                  {s.id === 'sc' ? tr('Вставить токен вручную') : tr('Вставить cookie sp_dc вручную')}
                </button>
              {/if}
            {/if}
          </div>
        {/each}
      </div>
    </section>

    <section class="card glass rise" data-sec="look">
      <div class="card-head">
        <h2 class="headline title">{tr('Оформление и плеер')}</h2>
      </div>

      <div class="seg-list">
        <div class="seg-item seg-block">
          {#if transparent}
            <p class="muted lead">{tr('Тема, палитра и фон — как в Masaki: сайт лежит на его стекле. Поменять их можно в настройках Masaki.')}</p>
          {:else}
            <p class="overline block-label">{tr('Тема')}</p>
            <ButtonGroup
              options={[
                { value: 'system', label: tr('Системная') },
                { value: 'light', label: tr('Светлая') },
                { value: 'dark', label: tr('Тёмная') },
              ]}
              value={app.theme}
              stretch
              onchange={(v) => {
                if (!v) return
                app.theme = v as ThemeMode
                remember('theme', v)
              }}
            />
          {/if}
        </div>

        <div class="seg-item seg-row">
          <div>
            <span class="t-name">{tr('Цвета из обложки')}</span>
            <span class="muted t-sub">{tr('Сайт перекрашивается под трек, который играет')}</span>
          </div>
          <Switch
            checked={app.coverColors}
            label={tr('Цвета из обложки')}
            onchange={(v) => {
              app.coverColors = v
              remember('coverColors', v)
            }}
          />
        </div>

        {#if !transparent}
          <div class="seg-item seg-row">
            <div>
              <span class="t-name">{tr('Живой фон')}</span>
              <span class="muted t-sub">{tr('Фигуры позади медленно плывут и тянутся за мышью')}</span>
            </div>
            <Switch
              checked={app.liveBackdrop}
              label={tr('Живой фон')}
              onchange={(v) => {
                app.liveBackdrop = v
                remember('liveBackdrop', v)
              }}
            />
          </div>
        {/if}

        <div class="seg-item seg-block">
          <p class="overline block-label">{tr('Полноэкранный плеер')}</p>
          <ButtonGroup
            options={PLAYER_LOOKS.map((v) => ({ value: v.value, label: v.label }))}
            value={app.playerLook}
            stretch
            onchange={(v) => {
              if (!v) return
              app.playerLook = v as PlayerLook
              remember('playerLook', v)
            }}
          />
          <p class="muted t-sub layout-hint">{PLAYER_LOOKS.find((v) => v.value === app.playerLook)?.hint}</p>
        </div>

        <div class="seg-item seg-block">
          <div class="seg-row-inner">
            <div>
              <span class="t-name inline-icon"><Icon name="movie" size={18} />{tr('Видео на фоне плеера')}</span>
              <span class="muted t-sub">{tr('Клипы YouTube и отрывки Яндекс Музыки за плеером — работает вместе с волной и без неё')}</span>
            </div>
            <Switch
              checked={app.playerVideo}
              label={tr('Видео на фоне плеера')}
              onchange={(v) => {
                app.playerVideo = v
                remember('playerVideo', v)
              }}
            />
          </div>

          {#if app.playerVideo}
            <div class="blur-box">
              <div class="blur-head">
                <span class="t-name inline-icon"><Icon name="blur_on" size={18} />{tr('Размытие видео')}</span>
                <span class="blur-badge">{app.playerVideoBlur} px</span>
              </div>
              <Slider
                value={app.playerVideoBlur / 48}
                thickness={14}
                label={tr('Размытие видео')}
                onchange={(f) => setVideoBlur(f * 48)}
                onrelease={(f) => setVideoBlur(f * 48)}
              />
              <div class="presets">
                {#each BLUR_PRESETS as p (p.value)}
                  <button
                    class="chip preset"
                    class:on={app.playerVideoBlur === p.value}
                    onclick={() => setVideoBlur(p.value)}
                  >
                    {p.label} · {p.value} px
                  </button>
                {/each}
              </div>
            </div>

            <div class="sub-toggles">
              <div class="seg-row-inner">
                <div>
                  <span class="t-name">{tr('Клипы и отрывки Яндекс Музыки')}</span>
                  <span class="muted t-sub">{tr('Короткие горизонтальные отрывки клипов артистов')}</span>
                </div>
                <Switch
                  checked={app.videoYandex}
                  label={tr('Клипы и отрывки Яндекс Музыки')}
                  onchange={(v) => {
                    app.videoYandex = v
                    remember('videoYandex', v)
                  }}
                />
              </div>
              <div class="seg-row-inner">
                <div>
                  <span class="t-name">{tr('Клипы с YouTube Music')}</span>
                  <span class="muted t-sub">{tr('Официальные клипы для треков YouTube, Spotify, SoundCloud и Яндекса')}</span>
                </div>
                <Switch
                  checked={app.videoYouTube}
                  label={tr('Клипы с YouTube Music')}
                  onchange={(v) => {
                    app.videoYouTube = v
                    remember('videoYouTube', v)
                  }}
                />
              </div>
            </div>
          {/if}
        </div>

        <div class="seg-item seg-block">
          <div class="seg-row-inner">
            <div>
              <span class="t-name inline-icon"><Icon name="waves" size={18} />{tr('Волна в плеере')}</span>
              <span class="muted t-sub">{tr('За обложкой в полноэкранном плеере — матовая волна её цвета, она движется под музыку')}</span>
            </div>
            <Switch
              checked={app.playerWave}
              label={tr('Волна в плеере')}
              onchange={(v) => {
                app.playerWave = v
                remember('playerWave', v)
              }}
            />
          </div>

          {#if app.playerWave}
            <p class="overline block-label inner-gap">{tr('Вид волны')}</p>
            <ButtonGroup
              options={[...WAVE_LOOKS]}
              value={app.waveLook}
              stretch
              onchange={(v) => {
                if (!v) return
                app.waveLook = v
                remember('waveLook', v)
              }}
            />
            <div class="sub-toggles">
              <div class="seg-row-inner">
                <div>
                  <span class="t-name">{tr('Под музыку')}</span>
                  <span class="muted t-sub">{tr('Бас, гитары, вокал и верхи движут свои слои. Выключено — волна просто спокойно течёт')}</span>
                </div>
                <Switch
                  checked={app.waveHears}
                  label={tr('Под музыку')}
                  onchange={(v) => {
                    app.waveHears = v
                    remember('waveHears', v)
                  }}
                />
              </div>

              {#if app.playerVideo}
                <div class="blur-box">
                  <div class="blur-head">
                    <span class="t-name inline-icon"><Icon name="contrast" size={18} />{tr('Прозрачность поверх видео')}</span>
                    <span class="blur-badge">{app.waveVideoOpacity}%</span>
                  </div>
                  <Slider
                    value={(app.waveVideoOpacity - 15) / 85}
                    thickness={14}
                    label={tr('Прозрачность поверх видео')}
                    onchange={(f) => setWaveVideoOpacity(15 + f * 85)}
                    onrelease={(f) => setWaveVideoOpacity(15 + f * 85)}
                  />
                  <div class="presets">
                    {#each WAVE_OPACITY_PRESETS as p (p.value)}
                      <button
                        class="chip preset"
                        class:on={app.waveVideoOpacity === p.value}
                        onclick={() => setWaveVideoOpacity(p.value)}
                      >
                        {p.label} · {p.value}%
                      </button>
                    {/each}
                  </div>
                </div>

                <div class="seg-row-inner">
                  <div>
                    <span class="t-name">{tr('Подстраивать под яркость видео')}</span>
                    <span class="muted t-sub">{tr('На светлых клипах усиливает контраст волны, на тёмных делает мягче')}</span>
                  </div>
                  <Switch
                    checked={app.waveVideoAuto}
                    label={tr('Подстраивать под яркость видео')}
                    onchange={(v) => {
                      app.waveVideoAuto = v
                      remember('waveVideoAuto', v)
                    }}
                  />
                </div>
              {/if}
            </div>
          {/if}
        </div>
      </div>
    </section>

    <section class="card glass rise" data-sec="library">
      <div class="card-head">
        <h2 class="headline title">{tr('Медиатека')}</h2>
      </div>
      <div class="seg-list">
        <div class="seg-item seg-row">
          <div>
            <span class="t-name">{tr('Трансляции в «Любимом»')}</span>
            <span class="muted t-sub">{tr('Показывать эфиры в списках любимых треков и включать их при воспроизведении списка')}</span>
          </div>
          <Switch
            checked={app.showLiveInLiked}
            label={tr('Трансляции в «Любимом»')}
            onchange={(v) => {
              app.showLiveInLiked = v
              remember('showLiveInLiked', v)
            }}
          />
        </div>

        <div class="seg-item seg-row">
          <div>
            <span class="t-name">{tr('Мультиволна — из всех сервисов')}</span>
            <span class="muted t-sub">{tr('Переключает «Мою волну» на выбор сервисов и смешивает их в общий поток')}</span>
          </div>
          <Switch
            checked={app.multiServiceWave}
            label={tr('Мультиволна — из всех сервисов')}
            onchange={(v) => setMultiServiceWave(v)}
          />
        </div>

        <div class="seg-item seg-block">
          <p class="overline block-label">{tr('Источник звука для Spotify')}</p>
          <ButtonGroup
            options={[
              { value: 'yt', label: 'YouTube' },
              { value: 'sc', label: 'SoundCloud' },
            ]}
            value={app.spotifyAudioPriority}
            stretch
            onchange={(v) => {
              if (!v) return
              app.spotifyAudioPriority = v as SpotifyAudioPriority
              remember('spotifyAudioPriority', v)
              clearSpotifyAudioCache()
            }}
          />
          <p class="muted t-sub layout-hint">{spotifyPriorityHint}</p>
        </div>

        <div class="seg-item seg-row">
          <div>
            <span class="t-name">{tr('Очистить кэш')}</span>
            <span class="muted t-sub">{tr('Кэш страниц и треков очищен').replace(' очищен', '')}</span>
          </div>
          <button
            class="btn tonal small"
            onclick={async () => {
              await live.clearAllCaches()
              toast(tr('Кэш страниц и треков очищен'))
            }}
          >
            <Icon name="delete" size={18} />{tr('Очистить кэш')}
          </button>
        </div>
      </div>
    </section>

    <section class="card glass rise" data-sec="network">
      <div class="card-head">
        <div>
          <h2 class="headline title">{tr('Связь с сервисами')}</h2>
          <p class="muted lead">{tr('Сайт ходит в сервисы через Worker на Cloudflare. Проверка ищет «muse» в каждом и показывает первый трек.')}</p>
        </div>
      </div>
      <ConnectionCheck />
    </section>

    <section class="card glass rise" data-sec="about">
      <div class="seg-list">
        <div class="seg-item seg-block">
          <p class="overline block-label">{tr('Язык')}</p>
          <ButtonGroup
            options={[
              { value: 'ru', label: 'Русский' },
              { value: 'en', label: 'English' },
            ]}
            value={i18n.lang}
            stretch
            onchange={(v) => v && pickLanguage(v as Lang)}
          />
        </div>

        <div class="seg-item seg-block about-item">
          <div class="about-head">
            <AppIcon size={44} />
            <div>
              <h2 class="headline title">{tr('О сайте')}</h2>
              <p class="muted t-sub">{tr('YouCloud Web: SoundCloud, Яндекс Музыка, YouTube Music и Spotify в одном окне — с тем же аккаунтом и «Любимым», что в приложении.')}</p>
            </div>
          </div>
          <a class="btn glassy small gh" href="https://github.com/GXUser7/YouCloud" target="_blank" rel="noreferrer">
            <Icon name="open_in_new" size={18} />{tr('YouCloud на GitHub')}
          </a>
        </div>
      </div>
    </section>
  </div>
</div>

<style>
  .layout {
    margin-top: 24px;
    display: grid;
    grid-template-columns: 248px minmax(0, 1fr);
    gap: var(--gap);
    align-items: start;
  }
  .rail {
    position: sticky;
    top: 8px;
    padding: 12px;
    border-radius: var(--r-2xl);
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .rail-me {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 8px 10px;
    border-radius: var(--r-l);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
  }
  .rail-who {
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .rail-name {
    font-weight: 700;
    font-size: 14px;
  }
  .rail-nick {
    font-size: 12px;
  }
  .nav-btn {
    display: flex;
    align-items: center;
    gap: 10px;
    height: 44px;
    padding: 0 14px;
    font-size: 14px;
    font-weight: 600;
    text-align: left;
    color: var(--on-surface-variant);
    background: color-mix(in oklab, var(--on-surface) 4%, transparent);
    transition:
      background-color 200ms var(--ease-emph),
      color 200ms var(--ease-emph),
      transform var(--d-fast) var(--spring-fast);
  }
  .nav-btn:hover {
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface);
  }
  .nav-btn.on {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
    border-radius: var(--r-full) !important;
  }
  .nav-btn:active {
    transform: scale(0.97);
  }

  .content {
    min-width: 0;
    max-width: 900px;
    display: flex;
    flex-direction: column;
    gap: var(--gap);
  }
  .status-cards {
    --ext-gap: 0;
  }
  .card {
    border-radius: var(--r-2xl);
    padding: 24px;
    display: flex;
    flex-direction: column;
    gap: 16px;
    scroll-margin-top: 16px;
  }
  .card-head {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
  }
  .title {
    font-size: 22px;
  }
  .lead {
    margin-top: 4px;
    font-size: 14px;
  }
  .label {
    margin: 4px 0 0;
  }

  /* ---- Account ---- */
  .me {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 18px;
  }
  .me-avatar :global(.avatar) {
    clip-path: var(--shape-sunny);
  }
  .me-info {
    flex: 1;
    min-width: 180px;
  }
  .me-info h2 {
    font-size: 26px;
    margin: 2px 0;
  }
  .showcase {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 10px;
  }
  .tile {
    display: flex;
    align-items: center;
    gap: 4px;
    min-width: 0;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    transition: background-color 200ms var(--ease-emph), transform var(--d-fast) var(--spring-fast);
  }
  .tile:hover {
    background: color-mix(in oklab, var(--on-surface) 11%, transparent);
  }
  .tile:active {
    transform: scale(0.98);
  }
  .tile-main {
    flex: 1;
    display: flex;
    flex-direction: row;
    align-items: center;
    gap: 12px;
    min-width: 0;
    padding: 10px 0 10px 10px;
    text-align: left;
  }
  .tile-edit {
    flex-shrink: 0;
    width: 32px;
    height: 32px;
    margin-right: 8px;
    background: color-mix(in oklab, var(--surface) 76%, transparent);
    opacity: 0.85;
    transition: opacity 180ms, background-color 180ms;
  }
  .tile:hover .tile-edit,
  .tile-edit:focus-visible {
    opacity: 1;
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .tile-art {
    width: 54px;
    height: 54px;
    flex-shrink: 0;
    border-radius: 14px;
    overflow: hidden;
  }
  .tile-art.round {
    border-radius: 50%;
  }
  .tile-meta {
    display: flex;
    flex-direction: column;
    min-width: 0;
    gap: 2px;
    flex: 1;
  }
  .tiny {
    font-size: 10.5px;
  }
  .tile-title {
    font-weight: 650;
    font-size: 14px;
  }
  .tile-sub {
    font-size: 12px;
  }
  .small-note {
    font-size: 12.5px;
  }
  .inner-seg {
    margin-top: 2px;
  }
  .acc-empty {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(280px, 400px);
    gap: 28px;
    align-items: center;
  }
  .acc-title {
    margin: 4px 0 8px;
  }

  /* ---- Segmented settings items ---- */
  .seg-row,
  .seg-block,
  .svc-item {
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    padding: 16px 18px;
  }
  .seg-row,
  .seg-row-inner {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
  }
  .seg-row > div,
  .seg-row-inner > div {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }
  .seg-block {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .block-label {
    margin: 0;
  }
  .inner-gap {
    margin-top: 8px;
  }
  .t-name {
    font-weight: 650;
    font-size: 15px;
  }
  .inline-icon {
    display: inline-flex;
    align-items: center;
    gap: 8px;
  }
  .t-sub {
    font-size: 13px;
    line-height: 1.4;
  }
  .layout-hint {
    margin-top: 2px;
  }

  /* ---- Video blur controls ---- */
  .blur-box {
    margin-top: 4px;
    padding: 14px 16px;
    border-radius: var(--r-l);
    background: color-mix(in oklab, var(--on-surface) 5%, transparent);
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .blur-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
  }
  .blur-badge {
    padding: 4px 12px;
    border-radius: var(--r-full);
    background: var(--primary-container);
    color: var(--on-primary-container);
    font-size: 13px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
  }
  .presets {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 2px;
  }
  .preset {
    height: 32px;
    padding: 0 12px;
    font-size: 12.5px;
  }
  .preset.on {
    background: var(--primary);
    color: var(--on-primary);
  }
  .sub-toggles {
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding-top: 8px;
    margin-top: 4px;
    border-top: 1px solid var(--glass-line);
  }

  /* ---- Services ---- */
  .svc-item {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .account {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .glyph {
    width: 48px;
    height: 48px;
    clip-path: var(--shape-row);
    display: grid;
    place-items: center;
    background: color-mix(in oklab, var(--on-surface) 9%, transparent);
    color: var(--on-surface-variant);
    flex: none;
    transition:
      clip-path var(--d-slow) var(--spring),
      background-color 280ms var(--ease-emph),
      color 280ms var(--ease-emph);
  }
  .glyph.on {
    clip-path: var(--shape-cookie9);
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .acc-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .acc-name {
    font-weight: 700;
  }
  .acc-sub {
    font-size: 13px;
  }
  .acc-sub.err {
    color: var(--error);
  }
  .diag {
    margin-left: 62px;
  }
  .report {
    margin: 10px 0 0;
    padding: 12px;
    border-radius: var(--r-m);
    background: color-mix(in oklab, var(--on-surface) 7%, transparent);
    font-size: 12px;
    white-space: pre-wrap;
    user-select: all;
  }
  .paste-link {
    align-self: flex-start;
    margin: -4px 0 0 50px;
  }
  .paste {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-left: 62px;
  }
  .paste-input {
    flex: 1;
    min-width: 0;
    height: 40px;
  }
  .paste-input input {
    font-size: 13.5px;
  }

  /* ---- About ---- */
  .about-head {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .gh {
    align-self: flex-start;
  }

  @container page (max-width: 960px) {
    .layout {
      grid-template-columns: minmax(0, 1fr);
    }
    .rail {
      position: static;
      padding: 8px;
    }
    .rail-me {
      display: none;
    }
    .rail-nav {
      flex-direction: row;
      overflow-x: auto;
      scrollbar-width: none;
    }
    .rail-nav::-webkit-scrollbar {
      display: none;
    }
    .nav-btn {
      flex: none;
      border-radius: var(--r-full) !important;
      height: 40px;
    }
  }
  @container page (max-width: 720px) {
    .acc-empty {
      grid-template-columns: minmax(0, 1fr);
    }
    .showcase {
      grid-template-columns: minmax(0, 1fr);
    }
    .diag,
    .paste,
    .paste-link {
      margin-left: 0;
    }
  }
</style>
