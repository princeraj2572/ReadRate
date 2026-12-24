document.querySelector('[data-theme-toggle]')?.addEventListener('click', () => {
  const root = document.documentElement
  const flip = () => localStorage.setItem('theme', root.classList.toggle('dark') ? 'dark' : 'light')
  if (!document.startViewTransition) return flip()
  root.style.viewTransitionName = 'root' // fade the whole page
  document.startViewTransition(flip).finished.then(() => { root.style.viewTransitionName = '' })
})

// Books land on a shelf the first time you see it. After that, only new ones do.
document.querySelectorAll('[data-shelf]').forEach((shelf) => {
  const key = 'shelf ' + shelf.dataset.shelf
  const seen = JSON.parse(sessionStorage.getItem(key)) ?? []
  const spines = [...shelf.querySelectorAll('.spine')]
  const landing = spines.filter((s) => !seen.includes(s.href))
  landing.forEach((s, i) => {
    s.style.animationDelay = i * Math.min(35, 800 / landing.length) + 'ms'
    s.classList.add('landing')
  })
  sessionStorage.setItem(key, JSON.stringify(spines.map((s) => s.href)))
})

// A cover flies between a list and its book page. Every other page change is instant.
function flyingCover(url) {
  const path = url && new URL(url).pathname
  if (!path || path === location.pathname) return
  const covers = document.querySelectorAll(/^\/books\/\d+$/.test(path) ? `a[href="${path}"] .cover` : '.book-page .cover')
  return [...covers].find((c) => {
    const box = c.getBoundingClientRect()
    return box.bottom > 0 && box.top < innerHeight
  })
}
function fly(transition, url) {
  const cover = transition && flyingCover(url)
  if (!cover) {
    transition?.skipTransition()
    return
  }
  cover.style.viewTransitionName = 'cover'
  transition.finished.then(() => { cover.style.viewTransitionName = '' })
  return cover
}
addEventListener('pageswap', (e) => fly(e.viewTransition, e.activation?.entry.url))
addEventListener('pagereveal', async (e) => {
  const cover = fly(e.viewTransition, window.navigation?.activation?.from?.url)
  if (!cover) return
  // The old picture stays on top until it has landed (340ms) and the new one has loaded. app.css lets go after 1.5s.
  const picture = cover.querySelector('img')
  picture?.classList.remove('loading')
  await Promise.all([picture?.decode().catch(() => {}), new Promise((done) => setTimeout(done, 340))])
  e.viewTransition.skipTransition()
})

// The cloth cover shows until its picture has loaded, then the picture fades in.
document.querySelectorAll('.cover:not(.large) img').forEach((img) => {
  if (img.complete) return
  img.classList.add('loading')
  img.addEventListener('load', () => img.classList.remove('loading'), { once: true })
})

addEventListener('click', (e) => document.querySelectorAll('.menu[open]').forEach((m) => { if (!m.contains(e.target)) m.open = false }))
addEventListener('keydown', (e) => {
  const menu = e.key === 'Escape' && document.querySelector('.menu[open]')
  if (!menu) return
  menu.open = false
  menu.querySelector('summary').focus()
})

addEventListener('keydown', (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    document.querySelector('#search')?.focus()
  }
})

// Filters apply as soon as they change; without JavaScript the Apply button does it.
document.querySelectorAll('select[data-autosubmit]').forEach((s) => s.addEventListener('change', () => s.form.requestSubmit()))

document.querySelectorAll('form[data-confirm]').forEach((form) => {
  const dialog = document.querySelector('#confirm')
  form.addEventListener('submit', (e) => {
    if (form.dataset.confirmed) return
    e.preventDefault()
    dialog.querySelector('p').textContent = form.dataset.confirm
    dialog.querySelector('[value=yes]').textContent = form.dataset.action
    dialog.returnValue = ''
    dialog.showModal()
    dialog.addEventListener('close', () => {
      if (dialog.returnValue !== 'yes') return
      form.dataset.confirmed = 'yes'
      form.requestSubmit()
    }, { once: true })
  })
})
