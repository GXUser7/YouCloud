<script lang="ts">
  // The extension, handed out by the site itself: a zip to download and drop on the browser's
  // extensions page, which installs it as it is — nothing to unpack. The page waits for the
  // extension's hello and says when it is in; Chrome hands it to this tab without a reload.
  import { tr } from '../lib/i18n.svelte'
  import { onMount } from 'svelte'
  import { EXTENSION_ZIP_URL, extension, extensionHost, LATEST_EXTENSION, onExtension, outdated } from '../lib/extension'
  import { shapePath } from '../lib/shapes'
  import { toast } from '../lib/toast.svelte'
  import Icon from './Icon.svelte'
  import LoadingIndicator from './LoadingIndicator.svelte'

  let {
    why = tr('Яндекс Музыка и звук YouTube работают только с твоего IP — расширение ходит к ним из этого браузера.'),
    always = false,
  }: {
    /** What the extension gives on the page that asks for it. */
    why?: string
    /** Settings: shown also when the extension is in and current, as its status. */
    always?: boolean
  } = $props()

  let version = $state<string | null | undefined>(undefined)
  let downloaded = $state(false)

  onMount(() => {
    extension().then((v) => (version ??= v))
    return onExtension((v) => {
      const arrived = version !== undefined && version !== v
      version = v
      if (arrived) toast(tr('Расширение YouCloud %s подключено', v))
    })
  })

  const ua = navigator.userAgent
  const firefox = /Firefox\//.test(ua)
  const page = /Edg\//.test(ua) ? 'edge://extensions' : /OPR\//.test(ua) ? 'opera://extensions' : /YaBrowser\//.test(ua) ? 'browser://extensions' : 'chrome://extensions'

  // In Masaki the browser is the extension: nothing to download or update.
  const builtIn = $derived(!!version && extensionHost() === 'masaki')
  const update = $derived(!!version && !builtIn && outdated(version))
  // Before 0.5 the extension had no key of its own: the new one comes in beside it, not over it.
  const keyless = $derived(!!version && outdated(version) && version.startsWith('0.4'))
  const shown = $derived(version !== undefined && (always || !version || update))
  const ready = $derived(!!version && !update)

  async function copyPage() {
    try {
      await navigator.clipboard.writeText(page)
      toast(tr('Адрес скопирован — вставь его в новую вкладку'))
    } catch {
      toast(tr('Открой %s в новой вкладке', page))
    }
  }
</script>

{#if shown}
  <section class="ext glass rise" class:done={ready}>
    <div class="head">
      <div class="badge" aria-hidden="true">
        <svg class="mark" viewBox="0 0 100 100"><path d={shapePath('cookie9')} /></svg>
        <span class="mark-icon"><Icon name="extension" fill size={ready ? 24 : 32} /></span>
      </div>
      <div class="text">
        {#if builtIn}
          <h2 class="headline">{tr('Встроено в Masaki')}</h2>
          <p class="muted">{tr('Masaki сам ходит в Яндекс и YouTube с твоего IP и входит в сервисы своими вкладками — расширение не нужно.')}</p>
        {:else if ready}
          <div class="title-row">
            <h2 class="headline">{tr('Расширение %s подключено', version ?? '')}</h2>
            <span class="ver">{tr('Подключён')}</span>
          </div>
          <p class="muted">{tr('Яндекс и YouTube идут с твоего IP. Последняя версия — %s.', LATEST_EXTENSION)}</p>
        {:else if update}
          <h2 class="headline">{tr('Обнови расширение')}</h2>
          <p class="muted">{tr('Стоит %s, на сайте — %s. Скачай и перетащи так же, как в первый раз.', version ?? '', LATEST_EXTENSION)}</p>
        {:else}
          <h2 class="headline">{tr('Поставь расширение YouCloud')}</h2>
          <p class="muted">{why}</p>
        {/if}
      </div>
      {#if !builtIn}
        <a class="btn {ready ? 'tonal small' : 'filled large'} action" href={EXTENSION_ZIP_URL} download="youcloud-extension.zip" onclick={() => (downloaded = true)}>
          <Icon name="download" size={ready ? 18 : 22} />{ready ? tr('Скачать снова') : tr('Скачать')}
        </a>
      {/if}
    </div>

    {#if !version || update}
      {#if firefox}
        <ol class="steps">
          <li class:on={downloaded}><span class="n">1</span><span>{tr('Скачай архив — кнопка справа.')}</span></li>
          <li><span class="n">2</span><span>{tr('Открой')} <b>about:debugging#/runtime/this-firefox</b> {tr('и нажми «Загрузить временное дополнение…» — выбери скачанный zip.')}</span></li>
          <li><span class="n">3</span><span>{tr('Firefox держит такое дополнение до перезапуска: потом — снова шаг 2.')}</span></li>
        </ol>
      {:else}
        <ol class="steps">
          <li class:on={downloaded}>
            <span class="n">{#if downloaded}<Icon name="check" size={18} weight={700} />{:else}1{/if}</span>
            <span>{tr('Скачай')} <b>youcloud-extension.zip</b> {tr('— кнопка справа.')}</span>
          </li>
          <li>
            <span class="n">2</span>
            <span>{tr('Открой')} <b>{page}</b> {tr('в новой вкладке и включи')} <b>{tr('«Режим разработчика»')}</b> {tr('справа вверху.')}</span>
            <button class="btn text small" onclick={copyPage}><Icon name="content_copy" size={18} />{tr('Адрес')}</button>
          </li>
          <li>
            <span class="n">3</span>
            <span>{tr('Перетащи скачанный zip на ту страницу — прямо из значка загрузок')} <Icon name="download" size={16} /> {tr('в углу браузера. Распаковывать не нужно.')}</span>
          </li>
        </ol>
        {#if keyless}
          <p class="note"><Icon name="warning" size={18} />{tr('Старое «YouCloud — домашний IP» там же удали: новое встанет рядом, а не поверх.')}</p>
        {/if}
        <p class="wait">
          {#if downloaded}<LoadingIndicator size={28} contained={false} />{tr('Жду расширение — вернись сюда, оно подключится само')}{:else}{tr('Не перетаскивается? Распакуй архив и нажми «Загрузить распакованное расширение» — выбери папку.')}{/if}
        </p>
      {/if}
    {/if}
  </section>
{/if}

<style>
  .ext {
    margin-top: var(--ext-gap, var(--gap, 24px));
    border-radius: var(--r-2xl);
    padding: 22px 24px;
    display: flex;
    flex-direction: column;
    gap: 16px;
  }
  .ext.done {
    padding: 16px 20px;
    gap: 12px;
  }
  .head {
    display: flex;
    align-items: center;
    gap: 18px;
  }
  .badge {
    position: relative;
    width: 76px;
    height: 76px;
    flex: none;
    display: grid;
    place-items: center;
  }
  .done .badge {
    width: 52px;
    height: 52px;
  }
  .mark {
    width: 100%;
    height: 100%;
    animation: turn 24s linear infinite;
  }
  .mark path {
    fill: var(--primary-container);
    transition: fill 400ms var(--ease-emph);
  }
  .done .mark path {
    fill: var(--primary);
  }
  .mark-icon {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: var(--on-primary-container);
  }
  .done .mark-icon {
    color: var(--on-primary);
  }
  @keyframes turn {
    to {
      transform: rotate(360deg);
    }
  }
  .text {
    flex: 1;
    min-width: 0;
  }
  .title-row {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 2px;
  }
  h2 {
    font-size: 22px;
    margin-bottom: 4px;
  }
  .done h2 {
    font-size: 18px;
    margin-bottom: 0;
  }
  .done p {
    font-size: 13.5px;
  }
  .ver {
    display: inline-flex;
    align-items: center;
    height: 24px;
    padding: 0 10px;
    border-radius: var(--r-full);
    background: color-mix(in oklab, var(--primary) 18%, transparent);
    color: var(--primary);
    font-size: 11.5px;
    font-weight: 700;
  }
  .action {
    flex: none;
  }
  /* Horizontal M3E segmented group (24/8/4). */
  .steps {
    list-style: none;
    margin: 0;
    padding: 0;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 4px;
  }
  .steps li {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
    padding: 16px;
    border-radius: var(--r-xs);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
    font-size: 13.5px;
    line-height: 1.45;
    transition: background-color 300ms var(--ease-emph);
  }
  .steps li:first-child {
    border-radius: var(--r-xl) var(--r-xs) var(--r-xs) var(--r-xl);
  }
  .steps li:last-child {
    border-radius: var(--r-xs) var(--r-xl) var(--r-xl) var(--r-xs);
  }
  .steps li.on {
    background: color-mix(in oklab, var(--primary) 16%, transparent);
  }
  .steps .n {
    width: 30px;
    height: 30px;
    border-radius: 50%;
    display: grid;
    place-items: center;
    font-weight: 800;
    font-size: 13px;
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }
  .steps li.on .n {
    background: var(--primary);
    color: var(--on-primary);
  }
  .steps b {
    font-weight: 700;
    color: var(--on-surface);
  }
  .steps :global(.icon) {
    vertical-align: -3px;
  }
  .steps .btn {
    margin: -4px 0 -6px -10px;
  }
  .note,
  .wait {
    display: flex;
    align-items: center;
    gap: 10px;
    font-size: 13px;
    color: var(--on-surface-variant);
    margin: 0;
  }
  .note {
    color: var(--on-surface);
  }
  @media (max-width: 900px) {
    .steps {
      grid-template-columns: minmax(0, 1fr);
    }
    .steps li:first-child {
      border-radius: var(--r-xl) var(--r-xl) var(--r-xs) var(--r-xs);
    }
    .steps li:last-child {
      border-radius: var(--r-xs) var(--r-xs) var(--r-xl) var(--r-xl);
    }
  }
  @media (max-width: 600px) {
    .head {
      flex-wrap: wrap;
      align-items: flex-start;
      gap: 14px;
    }
    .badge {
      width: 52px;
      height: 52px;
    }
    .text {
      flex: 1 1 calc(100% - 70px);
    }
    .action {
      width: 100%;
      justify-content: center;
    }
  }
</style>
