const fs = require('fs')
const path = require('path')
const dir = path.join(__dirname, 'dist', 'assets')
let js = 0, css = 0
for (const f of fs.readdirSync(dir)) {
  const s = fs.statSync(path.join(dir, f)).size
  if (f.endsWith('.js')) js += s
  if (f.endsWith('.css')) css += s
  if (s > 150000) console.log((s / 1024).toFixed(0) + 'KB', f)
}
console.log('TOTAL js:', (js / 1024).toFixed(0) + 'KB', 'css:', (css / 1024).toFixed(0) + 'KB')
