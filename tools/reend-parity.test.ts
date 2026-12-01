import { expect, test } from "bun:test"
import { resolve } from "node:path"

// Guards the Kotlin Multiplatform port: every public ReEnd composable in the supplied
// upstream snapshot must appear in ReEndCatalog.kt, and nothing invented may be added.
const root = resolve(import.meta.dir, "..", "third_party", "ReEnd-Native")
const catalogFile = resolve(
  import.meta.dir,
  "..",
  "android/feature/command/src/commonMain/kotlin/io/github/beppe2880/opencodemobile/feature/command/designlab/ReEndCatalog.kt",
)

test("ReEnd catalogue covers every upstream ReEnd composable", async () => {
  const names = new Set<string>()
  for (const module of ["reend-foundation", "reend-components", "reend-patterns"]) {
    for await (const file of new Bun.Glob(`${module}/src/main/java/**/*.kt`).scan({ cwd: root })) {
      const source = await Bun.file(resolve(root, file)).text()
      for (const match of source.matchAll(/@Composable\s+(?:public\s+)?fun (ReEnd[A-Za-z0-9_]+)/g)) {
        names.add(match[1])
      }
    }
  }
  const catalog = await Bun.file(catalogFile).text()
  const listed = new Set([...catalog.matchAll(/CatalogEntry\("[^"]+", "([^"]+)"\)/g)].map(match => match[1]))
  const missing = [...names].filter(name => !listed.has(name)).sort()
  const extra = [...listed].filter(name => !names.has(name)).sort()
  expect(missing).toEqual([])
  expect(extra).toEqual([])
  expect(listed.size).toBe(194)
})
