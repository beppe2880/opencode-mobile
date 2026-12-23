// Writes the license notices of the npm packages installed for the OpenCode bundles: a superset of
// what the bundler keeps. Packages without a license file are listed with their declared license.
// Usage: bun third-party-notices.ts <opencode source directory> <output file>
import { readdir } from "node:fs/promises"
import { join } from "node:path"

const [source, output] = process.argv.slice(2)
if (!source || !output) throw new Error("usage: third-party-notices.ts <source> <output>")

// Only stubbed out of the bundles, never shipped (see the patch).
const excluded = /^@anthropic-ai\/claude-agent-sdk/
const store = join(source, "node_modules/.bun")
const packages = new Map<string, { license: string; text: string }>()

async function visit(directory: string) {
  const manifest = await Bun.file(join(directory, "package.json")).json().catch(() => undefined)
  if (!manifest?.name || !manifest.version || excluded.test(manifest.name)) return
  const id = `${manifest.name}@${manifest.version}`
  if (packages.has(id)) return
  const declared = manifest.license ?? manifest.licenses ?? "not declared"
  const files = (await readdir(directory)).filter((file) => /^(licen[cs]e|copying|notice)/i.test(file)).sort()
  const texts = await Promise.all(files.map((file) => Bun.file(join(directory, file)).text().catch(() => "")))
  packages.set(id, {
    license: typeof declared === "string" ? declared : JSON.stringify(declared),
    text: texts.map((text) => text.replaceAll("\r\n", "\n").trim()).filter(Boolean).join("\n\n"),
  })
}

for (const entry of await readdir(store)) {
  const modules = join(store, entry, "node_modules")
  for (const item of await readdir(modules, { withFileTypes: true }).catch(() => [])) {
    if (!item.isDirectory()) continue
    if (!item.name.startsWith("@")) await visit(join(modules, item.name))
    else
      for (const scoped of await readdir(join(modules, item.name), { withFileTypes: true }))
        if (scoped.isDirectory()) await visit(join(modules, item.name, scoped.name))
  }
}
if (packages.size === 0) throw new Error(`no packages found in ${store}`)

const byText = new Map<string, string[]>()
for (const [id, { license, text }] of [...packages].sort(([a], [b]) => (a < b ? -1 : 1))) {
  const key = text || `License: ${license} (the package contains no license file)`
  byText.set(key, [...(byText.get(key) ?? []), `${id} (${license})`])
}
const sections = [...byText].map(([text, ids]) => `${ids.join("\n")}\n\n${text}`)
await Bun.write(output, `Third-party packages of the OpenCode service\n\n${sections.join(`\n\n${"-".repeat(80)}\n\n`)}\n`)
console.error(`${packages.size} packages, ${byText.size} notices in ${output}`)
