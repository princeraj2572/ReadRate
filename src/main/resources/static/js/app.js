document.querySelector('[data-theme-toggle]')?.addEventListener('click', () => {
  const dark = document.documentElement.classList.toggle('dark')
  localStorage.setItem('theme', dark ? 'dark' : 'light')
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
