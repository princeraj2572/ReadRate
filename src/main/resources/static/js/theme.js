// Runs before the page paints, so the saved theme never flashes.
const saved = localStorage.getItem('theme')
document.documentElement.classList.toggle('dark', saved ? saved === 'dark' : matchMedia('(prefers-color-scheme: dark)').matches)
