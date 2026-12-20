// Makes the Android bundle independent of its install directory. The build emits every chunk and file
// asset under a marker path: imports become relative, asset paths resolve against the importing module.
import { readdir } from "node:fs/promises"
import path from "node:path"

const marker = "/__OPENCODE_ANDROID_ASSETS__/"
const dir = process.argv[2]
if (!dir) throw new Error("usage: bun relocate.ts <bundle dir>")

const escaped = marker.replace(/[/.]/g, "\\$&")
const imports = new RegExp(`(\\bfrom|\\bimport|\\bimport\\(|\\bimport\\.meta\\.require\\()"${escaped}`, "g")
const assets = new RegExp(`"${escaped}`, "g")
const transpiler = new Bun.Transpiler({ loader: "js" })

let files = 0
for (const name of await readdir(dir)) {
  const file = path.join(dir, name)
  const text = await Bun.file(file).text()
  if (!text.includes(marker)) continue
  if (!name.endsWith(".js")) throw new Error(`asset marker in non-script file ${name}`)
  const next = text.replace(imports, '$1"./').replace(assets, 'import.meta.dir+"/')
  if (next.includes(marker)) throw new Error(`unrelocated asset marker in ${name}`)
  transpiler.scan(next)
  await Bun.write(file, next)
  files++
}
console.error(`relocated ${files} files in ${dir}`)
