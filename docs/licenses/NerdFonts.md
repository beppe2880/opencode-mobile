# Nerd Fonts symbols

The symbols-only font of Nerd Fonts is not part of the app: the terminal offers to download it, or
Settings does, straight from the repository of its project. The app keeps only a file with the
checksum below (`DownloadedNerdFonts.kt`) and fits its glyphs to the character cell of the terminal
font in memory, when a terminal or a font sample opens (`SymbolsFont.kt`). An unmodified copy for
the tests is in `android/core/ui/src/androidHostTest/resources`.

| | |
|---|---|
| Version | 3.5.1 |
| Source | <https://github.com/ryanoasis/nerd-fonts/releases/tag/v3.5.1>, commit `b894ea7803af6aade63d60a4381e006098ec9c4d`, `patched-fonts/NerdFontsSymbolsOnly/SymbolsNerdFontMono-Regular.ttf` |
| SHA-256 of the release archive (`NerdFontsSymbolsOnly.tar.xz`, same font) | `01172f37db8543edb102e5cb5c64101c9f4686630804d49b419aa07b23a69996` (as published in `SHA-256.txt`) |
| SHA-256 of the font | `fe471e538392f51910faab985fa8e192a39dd3426125edd15b71b3680df0e749` (checked by `SymbolsFontFileTest`) |

To update it, check the font of the new release against its `SHA-256.txt`, then change the version,
commit, checksum and size in the code, the copy for the tests and this file.

## Icon sets

From the [license audit](https://github.com/ryanoasis/nerd-fonts/blob/v3.5.1/license-audit.md)
of Nerd Fonts:

| Icon set | License |
|---|---|
| [Codicons](https://github.com/microsoft/vscode-codicons), Microsoft | CC BY 4.0 |
| [Devicons](https://github.com/devicons/devicon) | MIT |
| [Font Awesome Free](https://github.com/FortAwesome/Font-Awesome), Fonticons, Inc. | CC BY 4.0 (icons) |
| [Font Awesome Extension](https://github.com/AndreLZGava/font-awesome-extension) | MIT |
| [Font Logos](https://github.com/lukas-w/font-logos) | Unlicense |
| [IEC Power Symbols](https://unicodepowersymbol.com/) | MIT |
| [Material Design Icons](https://github.com/Templarian/MaterialDesign) | Apache 2.0 |
| [Seti-UI](https://github.com/jesseweed/seti-ui), modified by Nerd Fonts | MIT |
| [Octicons](https://github.com/primer/octicons), GitHub | MIT |
| [Pomicons](https://github.com/gabrielelana/pomicons) | SIL OFL 1.1 |
| [Powerline Extra Symbols](https://github.com/ryanoasis/powerline-extra-symbols) | MIT |
| [Powerline Symbols](https://github.com/powerline/powerline) | MIT |
| [Weather Icons](https://github.com/erikflowers/weather-icons), Erik Flowers | SIL OFL 1.1 |

## License of Nerd Fonts

```
The MIT License (MIT)

Copyright (c) 2014 Ryan L McIntyre

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
