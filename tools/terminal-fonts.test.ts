import { expect, test } from "bun:test"
import { readFileSync } from "node:fs"
import { runInNewContext } from "node:vm"

const script = readFileSync(new URL("../android/feature/terminal/src/commonMain/composeResources/files/terminal/terminal.js", import.meta.url), "utf8")

/** Opens the page with these font files, [broken] ones refused by the browser, and returns what it drew with. */
async function open(font: string, symbols: string, broken: string[] = []) {
  const { promise: ready, resolve } = Promise.withResolvers<void>()
  const faces: { name: string, descriptors?: { unicodeRange: string } }[] = []
  let fontFamily = ""
  const element = { addEventListener() {}, querySelector: () => element }
  const term = { element, loadAddon() {}, open() {}, onData() {}, onResize() {}, attachCustomKeyEventHandler() {} }
  runInNewContext(script, {
    window: {
      OcTerminal: { font: () => font, symbols: () => symbols, ready: resolve },
      OcTouchSelection: () => ({}),
    },
    document: { ...element, getElementById: () => element, fonts: { add: (face: any) => faces.push(face) } },
    FontFace: class {
      constructor(readonly name: string, _bytes: ArrayBuffer, readonly descriptors: any) {}
      async load() { if (broken.includes(this.name)) throw new Error("refused") }
    },
    Terminal: function (options: { fontFamily: string }) { fontFamily = options.fontFamily; return term },
    FitAddon: { FitAddon: class {} },
    ResizeObserver: class { observe() {} },
    atob, Uint8Array,
  })
  await ready
  return { fontFamily, faces }
}

test("the icons come after the terminal font and never set its measures", async () => {
  const { fontFamily, faces } = await open("AAAA", "AAAA")
  expect(fontFamily).toBe("'App Mono', 'App Symbols', monospace")
  const range = faces.find(face => face.name === "App Symbols")!.descriptors!.unicodeRange
  expect(range).toContain("U+E000-F8FF")
  expect(range).not.toContain("U+20")
})

test("the system font keeps its place before the icons", async () => {
  expect((await open("", "AAAA")).fontFamily).toBe("Menlo, monospace, 'App Symbols'")
})

test("the terminal opens with broken or missing fonts", async () => {
  expect((await open("AAAA", "AAAA", ["App Mono"])).fontFamily).toStartWith("Menlo, monospace")
  expect((await open("AAAA", "AAAA", ["App Mono", "App Symbols"])).faces).toEqual([])
  expect((await open("not base64!", "")).faces).toEqual([])
  expect((await open("", "")).faces).toEqual([])
})
