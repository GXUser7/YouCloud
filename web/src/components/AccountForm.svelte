<script lang="ts">
  // Signing in to YouCloud, or making an account: a nick and a password, no email — the same
  // account as in the app. A new account gets a recovery code, shown once.
  import { tr } from '../lib/i18n.svelte'
  import { nickAvailable, signIn, signUp, socialMessage } from '../lib/social.svelte'
  import { toast } from '../lib/toast.svelte'
  import ButtonGroup from './ButtonGroup.svelte'
  import Icon from './Icon.svelte'

  const COLORS = ['#9CC2A2', '#DDAE7A', '#E57373', '#64B5F6', '#BA68C8', '#4DB6AC', '#FFB74D', '#F06292']

  let mode = $state<'in' | 'up'>('in')
  let nick = $state('')
  let password = $state('')
  let name = $state('')
  let color = $state(COLORS[Math.floor(Math.random() * COLORS.length)])
  let busy = $state(false)
  let error = $state('')
  let code = $state<string | null>(null)
  let free = $state<boolean | null>(null)
  let nickTimer: ReturnType<typeof setTimeout>

  const nickValid = $derived(/^[a-z0-9_.]{3,20}$/.test(nick.trim().toLowerCase()))

  function nickTyped() {
    free = null
    clearTimeout(nickTimer)
    if (mode !== 'up' || !nickValid) return
    nickTimer = setTimeout(() => nickAvailable(nick).then((v) => (free = v)).catch(() => {}), 400)
  }

  async function submit(e: SubmitEvent) {
    e.preventDefault()
    busy = true
    error = ''
    try {
      if (mode === 'in') await signIn(nick, password)
      else code = await signUp(nick, password, name || nick, color)
    } catch (err) {
      error = socialMessage(err)
    } finally {
      busy = false
    }
  }

  async function copyCode() {
    if (!code) return
    try {
      await navigator.clipboard?.writeText(code)
      toast(tr('Код скопирован'))
    } catch {
      toast(tr('Не получилось скопировать ссылку'))
    }
  }
</script>

{#if code}
  <div class="code">
    <div class="code-head">
      <span class="code-icon"><Icon name="key" size={24} /></span>
      <div>
        <h3 class="headline">{tr('Код восстановления')}</h3>
        <p class="muted">{tr('Почты у аккаунта нет — без этого кода забытый пароль не вернуть. Сохрани его, он показывается один раз.')}</p>
      </div>
    </div>
    <div class="code-box">{code}</div>
    <button class="btn tonal" onclick={copyCode}><Icon name="content_copy" size={20} />{tr('Скопировать')}</button>
  </div>
{:else}
  <form class="form" onsubmit={submit}>
    <ButtonGroup
      options={[
        { value: 'in', label: tr('Вход') },
        { value: 'up', label: tr('Новый аккаунт') },
      ]}
      value={mode}
      stretch
      onchange={(v) => {
        if (v) mode = v as 'in' | 'up'
        error = ''
        nickTyped()
      }}
    />
    <label class="tonal-field field">
      <Icon name="alternate_email" size={20} />
      <input bind:value={nick} oninput={nickTyped} placeholder={tr('Ник')} autocomplete="username" spellcheck="false" />
      {#if mode === 'up' && nick}
        <span class="hint" class:bad={!nickValid || free === false}>
          {!nickValid ? '3–20: a-z, 0-9, _ .' : free === false ? tr('занят') : free ? tr('свободен') : ''}
        </span>
      {/if}
    </label>
    {#if mode === 'up'}
      <label class="tonal-field field">
        <Icon name="person" size={20} />
        <input bind:value={name} placeholder={tr('Имя (видят друзья)')} maxlength="40" />
      </label>
    {/if}
    <label class="tonal-field field">
      <Icon name="lock" size={20} />
      <input bind:value={password} type="password" placeholder={tr('Пароль')} autocomplete={mode === 'in' ? 'current-password' : 'new-password'} />
    </label>
    {#if mode === 'up'}
      <div class="colors-wrap">
        <span class="overline">{tr('Цвет аватара')}</span>
        <div class="colors" role="radiogroup" aria-label={tr('Цвет аватара')}>
          {#each COLORS as c (c)}
            {@const on = c === color}
            <button type="button" class="swatch" class:on style:--c={c} onclick={() => (color = c)} aria-label={tr('Цвет %s', c)}>
              {#if on}<Icon name="check" size={16} weight={700} />{/if}
            </button>
          {/each}
        </div>
      </div>
    {/if}
    {#if error}<p class="error">{error}</p>{/if}
    <button class="btn filled large" type="submit" disabled={busy || !nickValid || password.length < 6 || (mode === 'up' && free === false)}>
      <Icon name="login" />{busy ? tr('Секунду…') : mode === 'in' ? tr('Войти') : tr('Создать аккаунт')}
    </button>
    <p class="muted small">{tr('Тот же аккаунт, что в приложении YouCloud. Забыл пароль — восстанови его кодом в приложении.')}</p>
  </form>
{/if}

<style>
  .form,
  .code {
    display: flex;
    flex-direction: column;
    gap: 12px;
    width: 100%;
    max-width: 440px;
  }
  .field {
    height: 52px;
  }
  .hint {
    font-size: 12px;
    font-weight: 700;
    color: var(--primary);
    white-space: nowrap;
  }
  .hint.bad,
  .error {
    color: var(--error);
  }
  .error {
    font-size: 13.5px;
    font-weight: 600;
    padding: 8px 14px;
    border-radius: var(--r-m);
    background: color-mix(in oklab, var(--error) 14%, transparent);
  }
  .colors-wrap {
    display: flex;
    flex-direction: column;
    gap: 8px;
    padding: 4px 2px;
  }
  .colors {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
  .swatch {
    width: 34px;
    height: 34px;
    display: grid;
    place-items: center;
    background: var(--c);
    color: #19120d;
    clip-path: var(--shape-circle);
    transition:
      clip-path var(--d-slow) var(--spring),
      transform var(--d-fast) var(--spring-fast);
  }
  .swatch:hover {
    transform: scale(1.08);
  }
  .swatch.on {
    clip-path: var(--shape-cookie9);
    transform: scale(1.1);
  }
  .small {
    font-size: 12.5px;
    line-height: 1.45;
  }
  .code {
    padding: 20px;
    border-radius: var(--r-xl);
    background: color-mix(in oklab, var(--on-surface) 6%, transparent);
  }
  .code-head {
    display: flex;
    align-items: flex-start;
    gap: 14px;
  }
  .code-icon {
    width: 44px;
    height: 44px;
    flex: none;
    display: grid;
    place-items: center;
    clip-path: var(--shape-cookie9);
    background: var(--primary-container);
    color: var(--on-primary-container);
  }
  .code-head h3 {
    font-size: 20px;
    margin-bottom: 4px;
  }
  .code-head p {
    font-size: 13.5px;
  }
  .code-box {
    font-family: var(--font-display);
    font-size: 24px;
    letter-spacing: 0.08em;
    font-variant-numeric: tabular-nums;
    padding: 16px;
    border-radius: var(--r-l);
    background: var(--primary-container);
    color: var(--on-primary-container);
    text-align: center;
    user-select: all;
  }
</style>
