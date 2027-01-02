# Changelog

## [0.29.0](https://github.com/beppe2880/opencode-mobile/compare/v0.28.0...v0.29.0) (2027-01-02)


### Features

* **chat:** Close the keyboard after sending by default ([#578](https://github.com/beppe2880/opencode-mobile/issues/578)) ([bf942ba](https://github.com/beppe2880/opencode-mobile/commit/bf942ba3f8541ffb9e3f5bcd2054fc8b3f36d7f2))
* **chat:** Show the model of each running agent ([#583](https://github.com/beppe2880/opencode-mobile/issues/583)) ([faa4830](https://github.com/beppe2880/opencode-mobile/commit/faa483021029a21ba6e04fb2da5f5e70d948f9ba))
* **chat:** Show the saved model list right away and refresh it in the background ([#585](https://github.com/beppe2880/opencode-mobile/issues/585)) ([3b834a7](https://github.com/beppe2880/opencode-mobile/commit/3b834a7baa467fb0222280a67ac706734b0fe42a))


### Bug fixes

* **chat:** Attach saved web pages and say when the model can't read a file ([#592](https://github.com/beppe2880/opencode-mobile/issues/592)) ([3e70466](https://github.com/beppe2880/opencode-mobile/commit/3e70466be4ea0967060aceaac9b6bf950f443a3f))
* **chat:** Copy a chat link with TalkBack ([#571](https://github.com/beppe2880/opencode-mobile/issues/571)) ([9ca8954](https://github.com/beppe2880/opencode-mobile/commit/9ca89540ff47b6fc5cdc6e645e89ec6b56826bce))
* **chat:** Remove the empty space under a chat while the agent works ([#588](https://github.com/beppe2880/opencode-mobile/issues/588)) ([205ae3c](https://github.com/beppe2880/opencode-mobile/commit/205ae3c03254016b8c5c7f52ee47b9a16b471a4c))
* **connect:** Do not auto-pair over public plain HTTP ([#589](https://github.com/beppe2880/opencode-mobile/issues/589)) ([795cb9f](https://github.com/beppe2880/opencode-mobile/commit/795cb9f89504912a227cd132ecc7f4c84de3605e))
* **connect:** Explain how to pair with OpenCode Desktop and read every pairing link ([#594](https://github.com/beppe2880/opencode-mobile/issues/594)) ([ba6c1b0](https://github.com/beppe2880/opencode-mobile/commit/ba6c1b01f6c7de8cf28d0f00a7fb2785c6be4d63))
* **connect:** Keep the chosen address and never drop from HTTPS to HTTP ([#561](https://github.com/beppe2880/opencode-mobile/issues/561)) ([9e03b8f](https://github.com/beppe2880/opencode-mobile/commit/9e03b8f13387dd1fff4a5d357bdd26d5bd891905))
* **settings:** Use the full chat composer and OpenCode server for Ask AI ([#590](https://github.com/beppe2880/opencode-mobile/issues/590)) ([516542b](https://github.com/beppe2880/opencode-mobile/commit/516542b5635d969685d31cfa6895395cd581c74d))
* **ui:** Keep the colors of each code block to itself ([#577](https://github.com/beppe2880/opencode-mobile/issues/577)) ([79b76e2](https://github.com/beppe2880/opencode-mobile/commit/79b76e292e8955a72f831d70d25ed6b766c0e868))

## [0.28.0](https://github.com/beppe2880/opencode-mobile/compare/v0.27.0...v0.28.0) (2026-12-29)


### Features

* **chat:** Choose the actions of the text selection menu ([#557](https://github.com/beppe2880/opencode-mobile/issues/557)) ([e271694](https://github.com/beppe2880/opencode-mobile/commit/e2716949f70085aab75f7544ade2e238ed6f281d))
* **chat:** Preview PDFs in the app ([#544](https://github.com/beppe2880/opencode-mobile/issues/544)) ([6dd4e5d](https://github.com/beppe2880/opencode-mobile/commit/6dd4e5dac8afa23f9d933ea8d271788b38ab3802))
* **chat:** Redesign the message box to leave more room for reading ([#548](https://github.com/beppe2880/opencode-mobile/issues/548)) ([e9d5076](https://github.com/beppe2880/opencode-mobile/commit/e9d5076ad3c9171832627f550cf289adaabe3553))
* **chat:** Show how long each tool call took ([#562](https://github.com/beppe2880/opencode-mobile/issues/562)) ([166c35a](https://github.com/beppe2880/opencode-mobile/commit/166c35a953f89a21d130b3cf19c6ff358e1176a7))
* **chat:** Show the sources of a reply, with site icons ([#555](https://github.com/beppe2880/opencode-mobile/issues/555)) ([781ac0d](https://github.com/beppe2880/opencode-mobile/commit/781ac0db7fbbbc797be08e744464a6dad2a3590b))
* **connect:** Guide the on-device setup and sign in to Claude Agent ([#529](https://github.com/beppe2880/opencode-mobile/issues/529)) ([430b9c7](https://github.com/beppe2880/opencode-mobile/commit/430b9c78c60df2ec146579120b7f794e70f20ffa))
* **connect:** Set up this phone from the app and tell people about it ([#568](https://github.com/beppe2880/opencode-mobile/issues/568)) ([b9a8248](https://github.com/beppe2880/opencode-mobile/commit/b9a8248f1f1ba8d384e994e976566170ec947a4e))
* **connect:** Ship Debian inside OpenCode Runtime, one app to install ([#541](https://github.com/beppe2880/opencode-mobile/issues/541)) ([1f77682](https://github.com/beppe2880/opencode-mobile/commit/1f776821f4add8daedee1faf0aadfaba84327427))
* **sessions:** Connect GitHub and clone a repository from New session ([#536](https://github.com/beppe2880/opencode-mobile/issues/536)) ([291c07d](https://github.com/beppe2880/opencode-mobile/commit/291c07d5add1a8de210095bf4d0d86d886a2fb08))
* **sessions:** Invite to connect GitHub on the server of this device only ([#540](https://github.com/beppe2880/opencode-mobile/issues/540)) ([c837418](https://github.com/beppe2880/opencode-mobile/commit/c837418887f7f4c4abe54889eb1bd331cb8adf86))
* **sessions:** Show project icons in the session list and pickers ([#551](https://github.com/beppe2880/opencode-mobile/issues/551)) ([30177fd](https://github.com/beppe2880/opencode-mobile/commit/30177fdc6a545c72627fb59cb940a1335facf46a))
* **settings:** Change the settings in your own words with Ask AI ([#532](https://github.com/beppe2880/opencode-mobile/issues/532)) ([b8b8c48](https://github.com/beppe2880/opencode-mobile/commit/b8b8c4888757e8e17d10d2ea664cf80191b4cd78))
* **settings:** Download Nerd Fonts icons for the terminal and import fonts ([#525](https://github.com/beppe2880/opencode-mobile/issues/525)) ([b9907dc](https://github.com/beppe2880/opencode-mobile/commit/b9907dc63af601948f5d1fb1b4e30f7774ca411c))
* **settings:** Let Ask AI change every remaining setting ([#535](https://github.com/beppe2880/opencode-mobile/issues/535)) ([158b8ef](https://github.com/beppe2880/opencode-mobile/commit/158b8ef01286963fc05638462e8cce0f6645f457))
* **ui:** Hide ignored files and join single folders in Browse files ([#547](https://github.com/beppe2880/opencode-mobile/issues/547)) ([d5634cc](https://github.com/beppe2880/opencode-mobile/commit/d5634cc4ff31619168aee2d2a907e64e0f79b4b0))
* **ui:** Open changed files on their diff in Browse files ([#523](https://github.com/beppe2880/opencode-mobile/issues/523)) ([a050972](https://github.com/beppe2880/opencode-mobile/commit/a0509720beaa9aab46f723bbb7d07dedd4e43841))
* **ui:** Play videos and audio in the app ([#545](https://github.com/beppe2880/opencode-mobile/issues/545)) ([2474b7c](https://github.com/beppe2880/opencode-mobile/commit/2474b7cd3ac13ac37e715637de44a23c854cc603))
* **ui:** Preview documents, tables and archives ([#546](https://github.com/beppe2880/opencode-mobile/issues/546)) ([bbc902b](https://github.com/beppe2880/opencode-mobile/commit/bbc902b0f5f0bc47d5dfe4d20a99071db054dfe6))


### Bug fixes

* **chat:** Ask for models again when the server had none yet ([c17dddc](https://github.com/beppe2880/opencode-mobile/commit/c17dddc7c056326200a2b7b84ec4b607779ffe4e))
* **chat:** Correct the prompt counter, Restore after Undo and the Question row ([#521](https://github.com/beppe2880/opencode-mobile/issues/521)) ([440e91d](https://github.com/beppe2880/opencode-mobile/commit/440e91db5033e73b82ad6962faee71bebe9e3c6c))
* **chat:** Shorten very long diff lines safely and keep prompts sent while a chat opens ([#543](https://github.com/beppe2880/opencode-mobile/issues/543)) ([024ca75](https://github.com/beppe2880/opencode-mobile/commit/024ca75b018fd134a6ee842ca16ad71977b0e3d9))
* **chat:** Turn the message box into the recorder in one movement ([#554](https://github.com/beppe2880/opencode-mobile/issues/554)) ([f0c1815](https://github.com/beppe2880/opencode-mobile/commit/f0c18152fe153785c8cd44ed2654775d662f696f))
* **chat:** Use the new chat model in worktrees and announce selected chips ([#522](https://github.com/beppe2880/opencode-mobile/issues/522)) ([ccf62e5](https://github.com/beppe2880/opencode-mobile/commit/ccf62e535b78c76081daa636c6e49a16412c7381))
* **chat:** Wait until the chat shows to read what a step changed ([#565](https://github.com/beppe2880/opencode-mobile/issues/565)) ([7c7889e](https://github.com/beppe2880/opencode-mobile/commit/7c7889eace64f81c0253a22e2f62926a7a46b1a6))
* **connect:** Fix the Cloudflare token without pairing again and search saved sessions offline ([#520](https://github.com/beppe2880/opencode-mobile/issues/520)) ([9ad0f21](https://github.com/beppe2880/opencode-mobile/commit/9ad0f212f0a1bb8b86a9b799186da4be86266a61))
* **connect:** Run the on-device server on older Android versions and offer the beta ([#537](https://github.com/beppe2880/opencode-mobile/issues/537)) ([59f1f0e](https://github.com/beppe2880/opencode-mobile/commit/59f1f0ecb7a3fde77323dbd14c6cd3d365ffb767))
* **sessions:** Shrink Mark all as read to its icon when the list is narrow ([#563](https://github.com/beppe2880/opencode-mobile/issues/563)) ([26c4647](https://github.com/beppe2880/opencode-mobile/commit/26c464768fffce6a4ff22f8ef7ed23be91fe6150))

## [0.27.0](https://github.com/beppe2880/opencode-mobile/compare/v0.26.0...v0.27.0) (2026-12-22)


### Features

* **chat:** Annotate attached images with numbered instructions ([#448](https://github.com/beppe2880/opencode-mobile/issues/448)) ([cf0e8a8](https://github.com/beppe2880/opencode-mobile/commit/cf0e8a84facd144ce899440faa6833e775e537a4))
* **chat:** Browse media and links from a session ([#445](https://github.com/beppe2880/opencode-mobile/issues/445)) ([4b9d259](https://github.com/beppe2880/opencode-mobile/commit/4b9d2590b08ac66ec75b56b571bd609e2aa2f849))
* **chat:** Capture photos and prepare images before sending ([#446](https://github.com/beppe2880/opencode-mobile/issues/446)) ([1e5e551](https://github.com/beppe2880/opencode-mobile/commit/1e5e55163b6d4a2327b725acba6847cbfe0bc9b9))
* **chat:** Export Mermaid diagrams as PNG or SVG and copy their image or code ([#485](https://github.com/beppe2880/opencode-mobile/issues/485)) ([1918464](https://github.com/beppe2880/opencode-mobile/commit/1918464bf0d70fc36810777d9ce0e7af2bc96dd3))
* **chat:** Full screen while scrolling and a stable bottom row ([#488](https://github.com/beppe2880/opencode-mobile/issues/488)) ([5f58ed5](https://github.com/beppe2880/opencode-mobile/commit/5f58ed587b9f7833805e2a7f0d3101ab2452c77d))
* **chat:** Jump between prompts and fast-scroll long conversations ([#449](https://github.com/beppe2880/opencode-mobile/issues/449)) ([0a007a6](https://github.com/beppe2880/opencode-mobile/commit/0a007a63fc5237539b164930bbf2f48705ab2ecf))
* **chat:** Mention agents, skills and sessions from the composer ([#444](https://github.com/beppe2880/opencode-mobile/issues/444)) ([4b3d126](https://github.com/beppe2880/opencode-mobile/commit/4b3d126bbdba08e5795cdacf58eb89f0347ccbc7))
* **chat:** Pick agents, favorite models and reasoning levels together ([#443](https://github.com/beppe2880/opencode-mobile/issues/443)) ([9320e91](https://github.com/beppe2880/opencode-mobile/commit/9320e918645343746b186c36a116a81025e1bbae))
* **chat:** Review changed lines and add comments to a draft ([#451](https://github.com/beppe2880/opencode-mobile/issues/451)) ([ba99ac4](https://github.com/beppe2880/opencode-mobile/commit/ba99ac400fedf63c15d52b7d049b2f67fb1f022e))
* **chat:** Tap a queued message to steer it, ask it aside, edit or remove it ([#478](https://github.com/beppe2880/opencode-mobile/issues/478)) ([7e9a36f](https://github.com/beppe2880/opencode-mobile/commit/7e9a36f0c28fa04f26eecb6c78ffae9e5928566e)), closes [#285](https://github.com/beppe2880/opencode-mobile/issues/285)
* **connect:** Support Cloudflare Access service tokens per server ([#483](https://github.com/beppe2880/opencode-mobile/issues/483)) ([cf3e366](https://github.com/beppe2880/opencode-mobile/commit/cf3e366a1285ab3899639ba7c4fad6217b160221))
* **data:** Browse saved folders offline and cache folder listings ([#480](https://github.com/beppe2880/opencode-mobile/issues/480)) ([94ae137](https://github.com/beppe2880/opencode-mobile/commit/94ae137ff90afe0747f7a05a5d29003f2727f111))
* **data:** Keep several saved servers connected at once ([#482](https://github.com/beppe2880/opencode-mobile/issues/482)) ([1e67490](https://github.com/beppe2880/opencode-mobile/commit/1e67490c0740d8cd53a484c30c1d2275ee3776cc))
* **release:** Publish Android nightly builds with in-app updates ([#479](https://github.com/beppe2880/opencode-mobile/issues/479)) ([8a9b068](https://github.com/beppe2880/opencode-mobile/commit/8a9b06802e3281c20c122c45b649305ab32bf604))
* **sessions:** Review pending requests and unread updates ([#447](https://github.com/beppe2880/opencode-mobile/issues/447)) ([e32971d](https://github.com/beppe2880/opencode-mobile/commit/e32971d70ab1f90ddc18a232c5ab910b77708bb4))
* **settings:** Put Developer mode at the top of each section ([#515](https://github.com/beppe2880/opencode-mobile/issues/515)) ([a920a67](https://github.com/beppe2880/opencode-mobile/commit/a920a6762d4dc192ee428808c6382e6d4af8720c))
* **settings:** Separate text sizes and fonts for chat, code, terminal and interface ([#508](https://github.com/beppe2880/opencode-mobile/issues/508)) ([b695a5b](https://github.com/beppe2880/opencode-mobile/commit/b695a5be44b10d11711120a279bafffd3fd98c27))
* **settings:** Show only the essentials, with a Nerd mode for advanced options ([#511](https://github.com/beppe2880/opencode-mobile/issues/511)) ([3774b19](https://github.com/beppe2880/opencode-mobile/commit/3774b1918fd6d71ed172fa2768fa3840cff136ca))
* **ui:** Follow the iPhone text size while the app runs ([#510](https://github.com/beppe2880/opencode-mobile/issues/510)) ([fc96282](https://github.com/beppe2880/opencode-mobile/commit/fc962822d34c125709a2b291c91fd92fd7d38f35))
* **ui:** Make iOS animations as fast as the system ones ([#509](https://github.com/beppe2880/opencode-mobile/issues/509)) ([337aa59](https://github.com/beppe2880/opencode-mobile/commit/337aa59789ab74d733f08485c8b0448d5e3f454e))
* **ui:** Show Git status in the file browser ([#429](https://github.com/beppe2880/opencode-mobile/issues/429)) ([0d420fa](https://github.com/beppe2880/opencode-mobile/commit/0d420fad9dcb233b059765c18802208ef357e142))


### Bug fixes

* **chat:** Cut very long diff lines so the changes sheet no longer crashes ([#493](https://github.com/beppe2880/opencode-mobile/issues/493)) ([25f5cc2](https://github.com/beppe2880/opencode-mobile/commit/25f5cc2398a4b03c468fb876b5b8c7c5600e8567))
* **chat:** Long press a link in a reply to copy it ([#468](https://github.com/beppe2880/opencode-mobile/issues/468)) ([d49471d](https://github.com/beppe2880/opencode-mobile/commit/d49471db91a2168647cdf46ce8b8666a64b96ed3))
* **chat:** Render Markdown images without empty placeholders ([#453](https://github.com/beppe2880/opencode-mobile/issues/453)) ([76a7ecd](https://github.com/beppe2880/opencode-mobile/commit/76a7ecd791f6402c9927accaa3b912060183e044))
* **sessions:** Hide temporary folders and worktrees from the project cards ([#499](https://github.com/beppe2880/opencode-mobile/issues/499)) ([eb7ab5e](https://github.com/beppe2880/opencode-mobile/commit/eb7ab5ef9210cd52d092577f5f52a0a011e92a7f))
* **sessions:** Refresh the list and visible chats when the app returns ([#514](https://github.com/beppe2880/opencode-mobile/issues/514)) ([9fb0483](https://github.com/beppe2880/opencode-mobile/commit/9fb0483c15ae0e5351a5fc049f48ca2c3273c21a))
* **sessions:** Turn Needs attention and All off once on every install ([#491](https://github.com/beppe2880/opencode-mobile/issues/491)) ([45d725b](https://github.com/beppe2880/opencode-mobile/commit/45d725bf331783dd7700c8496be929bd6fbd214f))


### Performance

* **data:** Share one widget load across all widget instances per refresh ([#481](https://github.com/beppe2880/opencode-mobile/issues/481)) ([ab88c72](https://github.com/beppe2880/opencode-mobile/commit/ab88c72142309258e7c87666ed0ad0f84eff83d2))

## [0.26.0](https://github.com/beppe2880/opencode-mobile/compare/v0.25.0...v0.26.0) (2026-12-17)


### Features

* **sessions:** Add a quick server switcher ([#376](https://github.com/beppe2880/opencode-mobile/issues/376)) ([fb2d20e](https://github.com/beppe2880/opencode-mobile/commit/fb2d20e27f8af430d12cf224f816fd2bb90e62e1))
* **ui:** Search files in the current worktree ([#426](https://github.com/beppe2880/opencode-mobile/issues/426)) ([c9e1c63](https://github.com/beppe2880/opencode-mobile/commit/c9e1c6313682bd8cc3cb8603498ea632da4f3e2c))


### Performance

* **chat:** Reuse completed turns and decoded transcript entries ([#431](https://github.com/beppe2880/opencode-mobile/issues/431)) ([f3ea556](https://github.com/beppe2880/opencode-mobile/commit/f3ea55659bef515c191c7bfbad73b241510c201e))
* **chat:** Show recent messages and running counts immediately when switching chats ([#434](https://github.com/beppe2880/opencode-mobile/issues/434)) ([8bf9bbb](https://github.com/beppe2880/opencode-mobile/commit/8bf9bbbaa157c9669b7c1652387be71f4af2e5ed))
* **sessions:** Share live session state across chat, lists, notifications and widgets ([#436](https://github.com/beppe2880/opencode-mobile/issues/436)) ([080968b](https://github.com/beppe2880/opencode-mobile/commit/080968b23b69c35b8dd87db1dda73fa1a31b55fa))
* **sessions:** Update changed sessions and coalesce running work refreshes ([#430](https://github.com/beppe2880/opencode-mobile/issues/430)) ([1e4ca62](https://github.com/beppe2880/opencode-mobile/commit/1e4ca62e66d625e49c8dabdcdec495cb3dd63cc3))


### Documentation

* **settings:** Show the quick server switcher in 0.26.0 tips ([#454](https://github.com/beppe2880/opencode-mobile/issues/454)) ([f286d19](https://github.com/beppe2880/opencode-mobile/commit/f286d197ee80b9ab36babedafdf4c9f8362d13e2))

## [0.25.0](https://github.com/beppe2880/opencode-mobile/compare/v0.24.0...v0.25.0) (2026-12-14)


### Features

* **sessions:** Most used projects first in New session, hide temp folders and worktrees ([#425](https://github.com/beppe2880/opencode-mobile/issues/425)) ([1ded0b0](https://github.com/beppe2880/opencode-mobile/commit/1ded0b08aa74cb1a7218d6637dce35ae25635812))
* **sessions:** Show unsent drafts in the session list ([#422](https://github.com/beppe2880/opencode-mobile/issues/422)) ([dc1528b](https://github.com/beppe2880/opencode-mobile/commit/dc1528bd2691d65707de40773bd732d488db90ac))


### Bug fixes

* **chat:** Align inline code in Markdown table cells ([#420](https://github.com/beppe2880/opencode-mobile/issues/420)) ([34bcbdc](https://github.com/beppe2880/opencode-mobile/commit/34bcbdcdbb7bde14b205a29fbe68f7a31af3fc5f))
* **chat:** Prevent an infinite loop when clearing chat search ([#380](https://github.com/beppe2880/opencode-mobile/issues/380)) ([92f92f1](https://github.com/beppe2880/opencode-mobile/commit/92f92f13af8f0b7dbd18611b987c81fd675c2de1))
* **connect:** Offer Sign in again when the server rejects the saved credentials ([#421](https://github.com/beppe2880/opencode-mobile/issues/421)) ([a37d7c7](https://github.com/beppe2880/opencode-mobile/commit/a37d7c75c36519317d43307ac394a0d7ab99be7a))
* Keep two-pane drafts per chat and polish chat search and new session ([#416](https://github.com/beppe2880/opencode-mobile/issues/416)) ([7ab1046](https://github.com/beppe2880/opencode-mobile/commit/7ab10464e86fb37c9db28d2bfba3de4df4098c78))
* **sessions:** Always show the draft line, also in the narrow list ([#427](https://github.com/beppe2880/opencode-mobile/issues/427)) ([085ead5](https://github.com/beppe2880/opencode-mobile/commit/085ead531c09d088a5b080fc469da68b26b5fdf8))
* **sessions:** Block New session when the search hides the selected project ([#418](https://github.com/beppe2880/opencode-mobile/issues/418)) ([26a7739](https://github.com/beppe2880/opencode-mobile/commit/26a7739008787893efd793b95efeb4e33c4564cd))
* **sessions:** Show running sessions with a ring, unread with a dot ([#419](https://github.com/beppe2880/opencode-mobile/issues/419)) ([cf9db10](https://github.com/beppe2880/opencode-mobile/commit/cf9db104a79c2d6c7c6203a7661af68374c672e6))
* **settings:** Keep the remote access command whole on its own line ([#417](https://github.com/beppe2880/opencode-mobile/issues/417)) ([28cc633](https://github.com/beppe2880/opencode-mobile/commit/28cc633b69ab530609b1d0ddfc96f83bcd0f7c74))
* **ui:** Polish the worktree file browser ([#375](https://github.com/beppe2880/opencode-mobile/issues/375)) ([8bc90ff](https://github.com/beppe2880/opencode-mobile/commit/8bc90ff69924e6358a710b858d404a9fab8173cb))


### Documentation

* List every feature in the README ([#410](https://github.com/beppe2880/opencode-mobile/issues/410)) ([e6cb6c6](https://github.com/beppe2880/opencode-mobile/commit/e6cb6c6fcd455cf4e8a8b79632ea6945298883c6))

## [0.24.0](https://github.com/beppe2880/opencode-mobile/compare/v0.23.0...v0.24.0) (2026-12-11)


### Features

* **chat:** Browse files in the session worktree ([#353](https://github.com/beppe2880/opencode-mobile/issues/353)) ([5576931](https://github.com/beppe2880/opencode-mobile/commit/5576931b0271bc591e8ff04ded5af9c407370ebf))
* **chat:** List every search match in a sheet ([#355](https://github.com/beppe2880/opencode-mobile/issues/355)) ([2ad9435](https://github.com/beppe2880/opencode-mobile/commit/2ad9435545dff7965f81648ca986504d59994860))
* **chat:** Render Mermaid diagrams ([#336](https://github.com/beppe2880/opencode-mobile/issues/336)) ([c8fe19e](https://github.com/beppe2880/opencode-mobile/commit/c8fe19e59f5e6b010697a7ccd40ff5a928ededde))
* **chat:** Search in chat ([#350](https://github.com/beppe2880/opencode-mobile/issues/350)) ([c42460e](https://github.com/beppe2880/opencode-mobile/commit/c42460eb08003b24629f0a69a2bfcdf7aa8d9501))
* **sessions:** Switch saved servers with a header swipe ([#354](https://github.com/beppe2880/opencode-mobile/issues/354)) ([c52484c](https://github.com/beppe2880/opencode-mobile/commit/c52484c67f3e8cfa24f693b10d43d190cf488985))
* **settings:** Download and install updates inside the app ([#348](https://github.com/beppe2880/opencode-mobile/issues/348)) ([80084d5](https://github.com/beppe2880/opencode-mobile/commit/80084d577e90ef084c43dd275285998f7e8f640b))


### Bug fixes

* **chat:** Enable Send answer only once a question has an answer ([#372](https://github.com/beppe2880/opencode-mobile/issues/372)) ([7034cca](https://github.com/beppe2880/opencode-mobile/commit/7034cca9ac3df9a0fb930a181a0e54ecb55b7c32))
* **chat:** Keep question actions visible in short windows ([#345](https://github.com/beppe2880/opencode-mobile/issues/345)) ([f1af6c4](https://github.com/beppe2880/opencode-mobile/commit/f1af6c4c240502f7a653d42b8e594ea7dcc0e07a))
* **chat:** Mark the edge of a scrolled search match list ([#360](https://github.com/beppe2880/opencode-mobile/issues/360)) ([7a96b0a](https://github.com/beppe2880/opencode-mobile/commit/7a96b0a3caab80e7bfb26772d9e1d79cd807126e))
* **chat:** Stream large message pages to an on-disk media cache ([#335](https://github.com/beppe2880/opencode-mobile/issues/335)) ([f127873](https://github.com/beppe2880/opencode-mobile/commit/f127873ac29bac0ede5261bcde5e94d890888924))
* **settings:** Explain when GitHub rate-limits the update check ([#349](https://github.com/beppe2880/opencode-mobile/issues/349)) ([6a3ff36](https://github.com/beppe2880/opencode-mobile/commit/6a3ff36ba7857e097869ca10fbab906d61a24be0))
* **settings:** Remove the gap under the update sheet's buttons ([#347](https://github.com/beppe2880/opencode-mobile/issues/347)) ([11b75b2](https://github.com/beppe2880/opencode-mobile/commit/11b75b26c74d95715f7adf60a41f4287f53b8a72))


### Performance

* **chat:** Skip the message fetch when the session has not changed ([#343](https://github.com/beppe2880/opencode-mobile/issues/343)) ([c8cc1f8](https://github.com/beppe2880/opencode-mobile/commit/c8cc1f88bc7cdf3a11b1252a79f3866150df6d05))


### Documentation

* Add the App Store, the Google Play beta and the 0.23 media ([#363](https://github.com/beppe2880/opencode-mobile/issues/363)) ([deba288](https://github.com/beppe2880/opencode-mobile/commit/deba288bc1d991d2ab9ea45d67acb65dc83e47d6))
* Animate the opening image with Android and iOS recordings ([#378](https://github.com/beppe2880/opencode-mobile/issues/378)) ([f0b1871](https://github.com/beppe2880/opencode-mobile/commit/f0b18712d4be6f0081c2c4b045d49318c5d9a4d0))

## [0.23.0](https://github.com/beppe2880/opencode-mobile/compare/v0.22.0...v0.23.0) (2026-12-07)


### Features

* **chat:** Manage worktrees from the chat header ([#325](https://github.com/beppe2880/opencode-mobile/issues/325)) ([ff42de6](https://github.com/beppe2880/opencode-mobile/commit/ff42de6510cd50a412e5cee138d6507ebbf81068))
* **sessions:** Filter the session list with project cards ([#338](https://github.com/beppe2880/opencode-mobile/issues/338)) ([956b425](https://github.com/beppe2880/opencode-mobile/commit/956b42539b74479de0e7c1ef578f253dcd34bf64))
* **sessions:** Open server management from the server name ([#307](https://github.com/beppe2880/opencode-mobile/issues/307)) ([88049cf](https://github.com/beppe2880/opencode-mobile/commit/88049cfbb739d3c179286f055d7e4229f729118a))
* **sessions:** Projects picker with search and Choose folder ([#340](https://github.com/beppe2880/opencode-mobile/issues/340)) ([59ed2cc](https://github.com/beppe2880/opencode-mobile/commit/59ed2cc8c9b98dc3a8bc771ffe08968f8bf242b9))


### Bug fixes

* **chat:** Allow collapsing live tool groups ([#308](https://github.com/beppe2880/opencode-mobile/issues/308)) ([b6b1168](https://github.com/beppe2880/opencode-mobile/commit/b6b11689b34b90f4e7c82e03310c9d5fb710cd43))
* **chat:** List the agent's edits as changes outside a Git repository ([#333](https://github.com/beppe2880/opencode-mobile/issues/333)) ([667fd84](https://github.com/beppe2880/opencode-mobile/commit/667fd84bca8487511109739dd764a7a2072f7135))
* **settings:** Show the server shortcut tip with 0.23.0 ([#334](https://github.com/beppe2880/opencode-mobile/issues/334)) ([cc355b2](https://github.com/beppe2880/opencode-mobile/commit/cc355b2d1faa782364ca4ab2a33d9bdf4e31e0ad))

## [0.22.0](https://github.com/beppe2880/opencode-mobile/compare/v0.21.0...v0.22.0) (2026-12-03)


### Features

* **chat:** Setting to keep the keyboard closed after Undo ([#315](https://github.com/beppe2880/opencode-mobile/issues/315)) ([d4e07c8](https://github.com/beppe2880/opencode-mobile/commit/d4e07c8172eab80330f6e324274fc35dff2ef37c))


### Bug fixes

* **chat:** Show background commands started by subagents ([#317](https://github.com/beppe2880/opencode-mobile/issues/317)) ([3791ed4](https://github.com/beppe2880/opencode-mobile/commit/3791ed4393820c83db7e550df75888e12bf3d6d5))
* **chat:** Show steered prompts until they are delivered ([#321](https://github.com/beppe2880/opencode-mobile/issues/321)) ([a59a607](https://github.com/beppe2880/opencode-mobile/commit/a59a607724ea87f490d57fb9608e3abfb7ecb5ec))

## [0.21.0](https://github.com/beppe2880/opencode-mobile/compare/v0.20.0...v0.21.0) (2026-12-02)


### Features

* **chat:** Add Image Paste from clipboard and keyboard ([#310](https://github.com/beppe2880/opencode-mobile/issues/310)) ([4789900](https://github.com/beppe2880/opencode-mobile/commit/4789900788e85cbdb231cc43f71dd5dc68e864d1))
* **chat:** Copy and share images from the chat ([#298](https://github.com/beppe2880/opencode-mobile/issues/298)) ([a3c260b](https://github.com/beppe2880/opencode-mobile/commit/a3c260b1c79f0559171cc5300adbc7efc2a3e222))
* **sessions:** Compact session search into the top bar ([#294](https://github.com/beppe2880/opencode-mobile/issues/294)) ([72b6deb](https://github.com/beppe2880/opencode-mobile/commit/72b6debf64a29c39fa9d44f609c878afa02bcc85))
* **settings:** Lock the app with Face ID, a fingerprint or the device passcode ([#292](https://github.com/beppe2880/opencode-mobile/issues/292)) ([3bef05e](https://github.com/beppe2880/opencode-mobile/commit/3bef05e7d569ea5246af820fb3e171dfb008f87a))


### Bug fixes

* **chat:** Consolidate running work into status chips ([#293](https://github.com/beppe2880/opencode-mobile/issues/293)) ([6c060d3](https://github.com/beppe2880/opencode-mobile/commit/6c060d3f940b08d33b71c126e381e1cfaf5e8c41))
* **chat:** Let side question chips be discarded ([#312](https://github.com/beppe2880/opencode-mobile/issues/312)) ([8609422](https://github.com/beppe2880/opencode-mobile/commit/8609422c3a867a4c86a603e431ac472c83771f0a))

## [0.20.0](https://github.com/beppe2880/opencode-mobile/compare/v0.19.0...v0.20.0) (2026-12-01)


### Features

* **chat:** Add inline reply and form answers to notifications ([#300](https://github.com/beppe2880/opencode-mobile/issues/300)) ([24157b3](https://github.com/beppe2880/opencode-mobile/commit/24157b35ff99e3a08a0c8fbd0962115218537ef7))
* **connect:** Add the offline demo to the iOS app ([#297](https://github.com/beppe2880/opencode-mobile/issues/297)) ([01df8a8](https://github.com/beppe2880/opencode-mobile/commit/01df8a85e91c38883cdae93360fc6403e35c6ef9))
* **connect:** Switch automatically between local and OpenTunnel addresses ([#303](https://github.com/beppe2880/opencode-mobile/issues/303)) ([3e603a6](https://github.com/beppe2880/opencode-mobile/commit/3e603a678736dd392d9298ef322b7af44964a1dc))
* **sessions:** Add a configurable bulk action toolbar ([#287](https://github.com/beppe2880/opencode-mobile/issues/287)) ([9909b4f](https://github.com/beppe2880/opencode-mobile/commit/9909b4fdd9299648f45dd7718c73ae9a48db0acd))
* **sessions:** Show action names under the selection toolbar icons ([#290](https://github.com/beppe2880/opencode-mobile/issues/290)) ([5168629](https://github.com/beppe2880/opencode-mobile/commit/516862919917b98da53026481b6455df1a2cc7f9))
* **sessions:** Tell existing users that remote access no longer needs a VPN ([#304](https://github.com/beppe2880/opencode-mobile/issues/304)) ([9d1a924](https://github.com/beppe2880/opencode-mobile/commit/9d1a92438ab2c5274591d63aab412b6e8d28f758))


### Bug fixes

* **chat:** Fit the actions menu to the available space ([#279](https://github.com/beppe2880/opencode-mobile/issues/279)) ([edb9cba](https://github.com/beppe2880/opencode-mobile/commit/edb9cbaf0a32fce81fb4edb2647eb9499e41cfcf))
* **connect:** Allow plain HTTP to server host names on iOS ([#282](https://github.com/beppe2880/opencode-mobile/issues/282)) ([572c9a4](https://github.com/beppe2880/opencode-mobile/commit/572c9a42c376bfe5607e245fde1438904b68c239))
* **network:** Probe the default port when the server URL has none on iOS ([#283](https://github.com/beppe2880/opencode-mobile/issues/283)) ([4e909af](https://github.com/beppe2880/opencode-mobile/commit/4e909af25bb8d6bc89da2d057158f11953d233ad))

## [0.19.0](https://github.com/beppe2880/opencode-mobile/compare/v0.18.0...v0.19.0) (2026-11-26)


### Features

* **chat:** Add rename, archive and delete to the chat menu ([#267](https://github.com/beppe2880/opencode-mobile/issues/267)) ([0c59b22](https://github.com/beppe2880/opencode-mobile/commit/0c59b2252839f5edfd5035c50109e3f12f8e8320))
* **chat:** Export sessions as Markdown or JSON ([#260](https://github.com/beppe2880/opencode-mobile/issues/260)) ([20681e1](https://github.com/beppe2880/opencode-mobile/commit/20681e11779955cea633598db364b04c05b4c8a8))
* **chat:** Option to hide the keyboard after sending a message ([#275](https://github.com/beppe2880/opencode-mobile/issues/275)) ([4e5d01c](https://github.com/beppe2880/opencode-mobile/commit/4e5d01cf2b5183be34c726febf36db7e6692b103))
* **sessions:** Add bulk actions to the session list ([#266](https://github.com/beppe2880/opencode-mobile/issues/266)) ([50e3626](https://github.com/beppe2880/opencode-mobile/commit/50e36262f52fe48ffb106688c21e3b12334b34d0))
* **sessions:** Add bulk mute and parallel bulk actions ([#269](https://github.com/beppe2880/opencode-mobile/issues/269)) ([6dc3e3c](https://github.com/beppe2880/opencode-mobile/commit/6dc3e3c276111c5babccc046b4f145a9c880b531))
* **sessions:** Mute notifications for a session ([#263](https://github.com/beppe2880/opencode-mobile/issues/263)) ([041f161](https://github.com/beppe2880/opencode-mobile/commit/041f16136af0d51f4d8cf17c15987b5ff2aa30c0))


### Bug fixes

* **chat:** Show command suggestions right above the message box ([#273](https://github.com/beppe2880/opencode-mobile/issues/273)) ([291f7c3](https://github.com/beppe2880/opencode-mobile/commit/291f7c3751b312626736bcb4904b38caf3ba2851))
* **settings:** Do not send the app language to voice input by default ([#276](https://github.com/beppe2880/opencode-mobile/issues/276)) ([b337ed8](https://github.com/beppe2880/opencode-mobile/commit/b337ed82b16117ad11611204496a5369d6d3545e))

## [0.18.0](https://github.com/beppe2880/opencode-mobile/compare/v0.17.0...v0.18.0) (2026-11-22)


### Features

* **chat:** Add one-shot /btw side questions ([#235](https://github.com/beppe2880/opencode-mobile/issues/235)) ([e1034d5](https://github.com/beppe2880/opencode-mobile/commit/e1034d5eb3f915ad33ea4389e1dea13146d1a977))
* **chat:** Ask about a selected part of an answer ([#240](https://github.com/beppe2880/opencode-mobile/issues/240)) ([48867fe](https://github.com/beppe2880/opencode-mobile/commit/48867feec27056617ede28a44bb5c5bb6421a947))
* **chat:** Keep voice recording when the app goes to the background ([#245](https://github.com/beppe2880/opencode-mobile/issues/245)) ([4c10377](https://github.com/beppe2880/opencode-mobile/commit/4c10377ab2a21eab02d33cbb4487adf5885c940a))
* **chat:** Organize existing actions in the chat menu ([#243](https://github.com/beppe2880/opencode-mobile/issues/243)) ([b63c626](https://github.com/beppe2880/opencode-mobile/commit/b63c626b386d10b7551f5e3818c8dfbb1b421378))
* **sessions:** Add session filters and archive ([#247](https://github.com/beppe2880/opencode-mobile/issues/247)) ([45e70d7](https://github.com/beppe2880/opencode-mobile/commit/45e70d7f2b54ec8af8f8f3b27ed83f34ec6d7b64))
* **sessions:** Group unread sessions above the date groups ([#251](https://github.com/beppe2880/opencode-mobile/issues/251)) ([addceca](https://github.com/beppe2880/opencode-mobile/commit/addcecab40bd035ddb2b49ff5838d6220f5b3655))
* **sessions:** Setting for unread sessions and Mark all as read ([#253](https://github.com/beppe2880/opencode-mobile/issues/253)) ([3177d00](https://github.com/beppe2880/opencode-mobile/commit/3177d001b6831b827eca554272855afc0c259155))
* **sessions:** Track unread sessions ([#248](https://github.com/beppe2880/opencode-mobile/issues/248)) ([e223262](https://github.com/beppe2880/opencode-mobile/commit/e223262f2c1934b5896c49c4e03b110c62550aa8))
* **settings:** Invite people to star the app on GitHub ([#256](https://github.com/beppe2880/opencode-mobile/issues/256)) ([1de9615](https://github.com/beppe2880/opencode-mobile/commit/1de96156349f4cfc2ad12f38425743a57efec078))


### Bug fixes

* **chat:** Read tool arguments without a regex so long ones no longer crash iOS ([#258](https://github.com/beppe2880/opencode-mobile/issues/258)) ([d33763d](https://github.com/beppe2880/opencode-mobile/commit/d33763d1d3198197ab49d95fd87d01cf4dd023d6))
* **ui:** Keep terminal scrolling after text selection ([#226](https://github.com/beppe2880/opencode-mobile/issues/226)) ([1f99dc6](https://github.com/beppe2880/opencode-mobile/commit/1f99dc66abb3581a69491050f9d7c604aa9b10cb))


### Documentation

* **settings:** Add the Ask about part of an answer card to Tips & new features ([#259](https://github.com/beppe2880/opencode-mobile/issues/259)) ([070307c](https://github.com/beppe2880/opencode-mobile/commit/070307c329e65f3a6ead5918072e454f3702d2a6))

## [0.17.0](https://github.com/beppe2880/opencode-mobile/compare/v0.16.0...v0.17.0) (2026-11-17)


### Features

* **settings:** Show the terminal text selection in Tips & new features ([#238](https://github.com/beppe2880/opencode-mobile/issues/238)) ([f5f0a41](https://github.com/beppe2880/opencode-mobile/commit/f5f0a41233ffaec8da35925853a2412a321f7e5c))
* **ui:** Add long-press terminal text selection ([#227](https://github.com/beppe2880/opencode-mobile/issues/227)) ([42c0a49](https://github.com/beppe2880/opencode-mobile/commit/42c0a4965c8715f6a34db16f7c2b2884b2557b15))


### Bug fixes

* **ui:** Avoid duplicated terminal prompts on opening ([#224](https://github.com/beppe2880/opencode-mobile/issues/224)) ([e9d29b9](https://github.com/beppe2880/opencode-mobile/commit/e9d29b934edd036de823fcd336c79a687b67a6ec))
* **ui:** Prevent widgets from loading forever in release builds ([#228](https://github.com/beppe2880/opencode-mobile/issues/228)) ([39bc3e4](https://github.com/beppe2880/opencode-mobile/commit/39bc3e44753a4ca63ebd619e2698f32289d6ce53))
* **ui:** Replay reopened terminals at the sizes they were drawn at ([#234](https://github.com/beppe2880/opencode-mobile/issues/234)) ([dae8685](https://github.com/beppe2880/opencode-mobile/commit/dae8685c9df57d7188dc3e7a8da1418bf9a8e19c))


### Documentation

* Add privacy policy ([#230](https://github.com/beppe2880/opencode-mobile/issues/230)) ([2c7835f](https://github.com/beppe2880/opencode-mobile/commit/2c7835f3f50015cc404a67afa1ed5fadc9e12e60))
* Link the iOS TestFlight beta ([#236](https://github.com/beppe2880/opencode-mobile/issues/236)) ([8eafe2d](https://github.com/beppe2880/opencode-mobile/commit/8eafe2dc94052bd906aab4ac6273847b8021b441))
* Show every setting and theme in the README ([#237](https://github.com/beppe2880/opencode-mobile/issues/237)) ([2f29ea7](https://github.com/beppe2880/opencode-mobile/commit/2f29ea757fc6f5e7a1dcdb9e0bacbf4ac613bbd8))

## [0.16.0](https://github.com/beppe2880/opencode-mobile/compare/v0.15.0...v0.16.0) (2026-11-14)


### Features

* **chat:** Adjustable sensitivity of the swipe that opens and closes the chat list ([#191](https://github.com/beppe2880/opencode-mobile/issues/191)) ([7915004](https://github.com/beppe2880/opencode-mobile/commit/79150040773d71ba86c8c9c4b5bef8edf971e45f))
* **chat:** Render math formulas in replies ([#216](https://github.com/beppe2880/opencode-mobile/issues/216)) ([593ed38](https://github.com/beppe2880/opencode-mobile/commit/593ed3849056a8c8b5905ada627d4ed56f701f35))
* **chat:** Show attached images as large as images read by the agent ([#207](https://github.com/beppe2880/opencode-mobile/issues/207)) ([4cfb15b](https://github.com/beppe2880/opencode-mobile/commit/4cfb15bfe38fd95e4c28b13d76d1afa772a3aa30))
* **chat:** Show attached images as thumbnails in the composer ([#218](https://github.com/beppe2880/opencode-mobile/issues/218)) ([e20f0b2](https://github.com/beppe2880/opencode-mobile/commit/e20f0b24966b5b630e855dfa8ee6978702c985a0))
* **sessions:** Pin sessions to the top of the list ([#206](https://github.com/beppe2880/opencode-mobile/issues/206)) ([9897b54](https://github.com/beppe2880/opencode-mobile/commit/9897b54b89db8af7c20cbc3cb4b3bf5c53848d2c))
* **settings:** Settings section for foldables and large screens ([#192](https://github.com/beppe2880/opencode-mobile/issues/192)) ([0157a47](https://github.com/beppe2880/opencode-mobile/commit/0157a47786da386b7a56f4bafdfad8dc1d24cc77))
* **settings:** Tips & new features page with live demos of every release ([#221](https://github.com/beppe2880/opencode-mobile/issues/221)) ([9b4c912](https://github.com/beppe2880/opencode-mobile/commit/9b4c9129eca33d08f6ad3e96998af3b5557e5216))


### Bug fixes

* **chat:** Start /new chats with the model for new chats ([#210](https://github.com/beppe2880/opencode-mobile/issues/210)) ([8e00412](https://github.com/beppe2880/opencode-mobile/commit/8e0041211aecb64b46ec98619a2ceb2de0c150f3))
* **sessions:** Restore the split view when unfolding with a chat open ([#190](https://github.com/beppe2880/opencode-mobile/issues/190)) ([347dc2f](https://github.com/beppe2880/opencode-mobile/commit/347dc2fe300b6d90bdd97aa2b4508c744ee968cc))

## [0.15.0](https://github.com/beppe2880/opencode-mobile/compare/v0.14.0...v0.15.0) (2026-11-10)


### Features

* **chat:** Make model picker auto-close configurable ([#176](https://github.com/beppe2880/opencode-mobile/issues/176)) ([180c65e](https://github.com/beppe2880/opencode-mobile/commit/180c65e1ba79fc99e5fc772575caf699576347ff))
* **chat:** Make the chat list the default swipe ([#184](https://github.com/beppe2880/opencode-mobile/issues/184)) ([9edbd77](https://github.com/beppe2880/opencode-mobile/commit/9edbd77ae221e8d30bee041512fd7e061d0f3ae1))
* **chat:** Open the chat list as a side panel by swiping right ([#181](https://github.com/beppe2880/opencode-mobile/issues/181)) ([8454609](https://github.com/beppe2880/opencode-mobile/commit/8454609dfac1899a2774889eba0369991c8cd709))
* **chat:** Show prompts with images immediately while they are sending ([#180](https://github.com/beppe2880/opencode-mobile/issues/180)) ([4dd499a](https://github.com/beppe2880/opencode-mobile/commit/4dd499a4f3e3c7b2be635f92ebfab4d943222fc0))
* **chat:** Swipe between images in the full-screen viewer ([#177](https://github.com/beppe2880/opencode-mobile/issues/177)) ([1f48957](https://github.com/beppe2880/opencode-mobile/commit/1f4895791d125d7af7962af67bc562657cb0b97a))
* **sessions:** Hide and show the side list with the chat swipe on wide windows ([#183](https://github.com/beppe2880/opencode-mobile/issues/183)) ([a47acb2](https://github.com/beppe2880/opencode-mobile/commit/a47acb243d06425d73a3377c3430483d18e43eb8))
* **settings:** Check for updates on demand and a clearer update banner ([#186](https://github.com/beppe2880/opencode-mobile/issues/186)) ([62e279a](https://github.com/beppe2880/opencode-mobile/commit/62e279af703a7f2c5628f639c90c3cd25fd12f97))

## [0.14.0](https://github.com/beppe2880/opencode-mobile/compare/v0.13.0...v0.14.0) (2026-11-10)


### Features

* **sessions:** Browse server folders when starting a session ([#173](https://github.com/beppe2880/opencode-mobile/issues/173)) ([50adb1b](https://github.com/beppe2880/opencode-mobile/commit/50adb1b7a4b7ed1f9744c258329b789c64283a99))

## [0.13.0](https://github.com/beppe2880/opencode-mobile/compare/v0.12.0...v0.13.0) (2026-11-09)


### Features

* **chat:** Open and Stop from the running chips popover ([#167](https://github.com/beppe2880/opencode-mobile/issues/167)) ([a9f2d55](https://github.com/beppe2880/opencode-mobile/commit/a9f2d5584dedd004772490d2392be8371e8cddd7))
* **chat:** Show images and files read by tools inline ([#164](https://github.com/beppe2880/opencode-mobile/issues/164)) ([44bba4f](https://github.com/beppe2880/opencode-mobile/commit/44bba4f922b2d66c387a5d79ed72d204dab420c4))


### Bug fixes

* **chat:** Opening a demo chat no longer crashes release builds ([#170](https://github.com/beppe2880/opencode-mobile/issues/170)) ([2126c0c](https://github.com/beppe2880/opencode-mobile/commit/2126c0c957ac0a06057a142a409a3e9de18200f7))

## [0.12.0](https://github.com/beppe2880/opencode-mobile/compare/v0.11.0...v0.12.0) (2026-11-09)


### Features

* **chat:** Add /new to create a fresh session ([#152](https://github.com/beppe2880/opencode-mobile/issues/152)) ([8e923ef](https://github.com/beppe2880/opencode-mobile/commit/8e923ef33d325435a36f423c679f90f64080c424))
* **chat:** Connect providers with API keys and OAuth ([#148](https://github.com/beppe2880/opencode-mobile/issues/148)) ([374ebd2](https://github.com/beppe2880/opencode-mobile/commit/374ebd2f819245076ccb27dfdbc263ef489ab349))
* **chat:** Open GitHub links from tool rows ([#161](https://github.com/beppe2880/opencode-mobile/issues/161)) ([12861f6](https://github.com/beppe2880/opencode-mobile/commit/12861f60ef2741294589ab3734ff148800714f60))
* **chat:** Show running shells and subagents as chips above the message box ([#162](https://github.com/beppe2880/opencode-mobile/issues/162)) ([2985748](https://github.com/beppe2880/opencode-mobile/commit/2985748ed75961c472bd14c9dd97fbec4b3671f5))
* **chat:** Show the model as provider mark, short name and variant ([#163](https://github.com/beppe2880/opencode-mobile/issues/163)) ([8801197](https://github.com/beppe2880/opencode-mobile/commit/88011976d8bb9af43806d9b86b4c3514d8846b33))
* **chat:** Stop all background commands and subagents from the Running sheet ([#146](https://github.com/beppe2880/opencode-mobile/issues/146)) ([ebbc6fd](https://github.com/beppe2880/opencode-mobile/commit/ebbc6fd67462ef87c9423a6474ca4c5b4bdf688b))
* **sessions:** Search projects in the New session sheet ([#155](https://github.com/beppe2880/opencode-mobile/issues/155)) ([c46352c](https://github.com/beppe2880/opencode-mobile/commit/c46352c683e5c43838cf95727895bac9d29735ef))
* **ui:** OpenCode themes for the whole app ([#156](https://github.com/beppe2880/opencode-mobile/issues/156)) ([6a13c73](https://github.com/beppe2880/opencode-mobile/commit/6a13c73f0d1d389c30fb94c8ede29ad51225997e))


### Bug fixes

* **ui:** Keep the cursor when typing in sheets on iOS ([#150](https://github.com/beppe2880/opencode-mobile/issues/150)) ([0155933](https://github.com/beppe2880/opencode-mobile/commit/015593305c6571182ce203f9f7b38184dd9a84ac))


### Documentation

* Showcase Android and iOS in the README ([#142](https://github.com/beppe2880/opencode-mobile/issues/142)) ([b4cafaa](https://github.com/beppe2880/opencode-mobile/commit/b4cafaa63c2bda4519dc776a041b62fe43b3d553))

## [0.11.0](https://github.com/beppe2880/opencode-mobile/compare/v0.10.0...v0.11.0) (2026-11-01)


### Features

* **chat:** Record voice input with a live waveform in the message box ([#140](https://github.com/beppe2880/opencode-mobile/issues/140)) ([1cf6953](https://github.com/beppe2880/opencode-mobile/commit/1cf6953fd47550d435f974c35af47d36d0420ab2))
* **chat:** Transcribe voice input with a cloud provider and model ([#136](https://github.com/beppe2880/opencode-mobile/issues/136)) ([f0967e6](https://github.com/beppe2880/opencode-mobile/commit/f0967e6b48d02a529462f1e560ea0a932dd2167c))
* **settings:** Group settings into categories with their own pages and search ([#141](https://github.com/beppe2880/opencode-mobile/issues/141)) ([9aa733a](https://github.com/beppe2880/opencode-mobile/commit/9aa733a07e1e40edc6a332b220318dd14e7a4fa4))

## [0.10.0](https://github.com/beppe2880/opencode-mobile/compare/v0.9.0...v0.10.0) (2026-11-01)


### Features

* Add a full screen mode to the terminal ([#99](https://github.com/beppe2880/opencode-mobile/issues/99)) ([d07f6f0](https://github.com/beppe2880/opencode-mobile/commit/d07f6f0b047d340c5506db53a8ad68eaf624a8d0))
* Add an iOS app with Kotlin Multiplatform ([b1d72c7](https://github.com/beppe2880/opencode-mobile/commit/b1d72c7a38f78c674b92b6b9f2a3ba362411a03d))
* **chat:** Apply agent and model changes with the next message and start new chats from the last used model ([#118](https://github.com/beppe2880/opencode-mobile/issues/118)) ([99e6c62](https://github.com/beppe2880/opencode-mobile/commit/99e6c62d3202cd7decc83672554a9139d9b2d245))
* **chat:** Group consecutive thoughts into one row ([#124](https://github.com/beppe2880/opencode-mobile/issues/124)) ([2fc3f7b](https://github.com/beppe2880/opencode-mobile/commit/2fc3f7b6566d3d78f62a1cfc9201233a92e197ce))
* **chat:** Let question and permission cards collapse to a bar ([#119](https://github.com/beppe2880/opencode-mobile/issues/119)) ([7385172](https://github.com/beppe2880/opencode-mobile/commit/7385172b67cacd9083b0ac881d9f3861af48b5c9))
* **chat:** Show running subagents and background commands ([#105](https://github.com/beppe2880/opencode-mobile/issues/105)) ([581755e](https://github.com/beppe2880/opencode-mobile/commit/581755e73bf535a3f3bf81ed640ade658c0ecf05))
* **chat:** Show the folder, branch and changed files in the chat header ([#120](https://github.com/beppe2880/opencode-mobile/issues/120)) ([54126a4](https://github.com/beppe2880/opencode-mobile/commit/54126a486101fd161d5cf403721d2c47ca6df3ae))
* **connect:** Add an offline interactive demo ([#103](https://github.com/beppe2880/opencode-mobile/issues/103)) ([9ef7adb](https://github.com/beppe2880/opencode-mobile/commit/9ef7adba5b92c2b1146c708307125eb517a4b78b))
* Hide the sessions list next to the chat on large screens ([e1d0713](https://github.com/beppe2880/opencode-mobile/commit/e1d07130ae69fd2a315afadaed6d4f447f04a66a))
* Resize the session list and choose the split view in Settings ([cb22126](https://github.com/beppe2880/opencode-mobile/commit/cb22126d2fafcc1cfce931d04e849ef72fcc25c0))
* **sessions:** Move the time under the title in a narrow session list ([841d49b](https://github.com/beppe2880/opencode-mobile/commit/841d49b3dfce2a359337c38596ba6d8766eeffc6))
* **sessions:** Start a session from text, links and images shared by other apps ([#134](https://github.com/beppe2880/opencode-mobile/issues/134)) ([9c1a5ca](https://github.com/beppe2880/opencode-mobile/commit/9c1a5ca15240deeb9ce0d93f61d38d2cd88bec38))
* **settings:** Change settings from a list, live previews or the demo ([#128](https://github.com/beppe2880/opencode-mobile/issues/128)) ([a2c9543](https://github.com/beppe2880/opencode-mobile/commit/a2c95439dbc1941ad6a4ab7f1b0c3ff8570645b6))
* **settings:** Show an update sheet with the changelog when the app opens ([#132](https://github.com/beppe2880/opencode-mobile/issues/132)) ([82e6e0f](https://github.com/beppe2880/opencode-mobile/commit/82e6e0f933e7487cba3ac9a4ea367678413430e1))
* Show a notice when a new release is available ([#117](https://github.com/beppe2880/opencode-mobile/issues/117)) ([72cf39f](https://github.com/beppe2880/opencode-mobile/commit/72cf39f82e48b01882673e7c082037d728b2e7da))
* Show the list and the chat side by side on unfolded foldables ([cba1e02](https://github.com/beppe2880/opencode-mobile/commit/cba1e02aa03758d89b5ec7717647ddc26d715d48))
* Side-by-side sessions and chat on foldables, resizable and configurable ([817a38e](https://github.com/beppe2880/opencode-mobile/commit/817a38e2506f10418e5324211fd31960a53f8249))


### Bug fixes

* **chat:** Return to the parent chat with one Back after opening a subagent ([#125](https://github.com/beppe2880/opencode-mobile/issues/125)) ([af2c344](https://github.com/beppe2880/opencode-mobile/commit/af2c3446ea0435025f59b0c12e1303798eb5d805))
* **chat:** Show live shell output again with current servers ([#133](https://github.com/beppe2880/opencode-mobile/issues/133)) ([9437f7d](https://github.com/beppe2880/opencode-mobile/commit/9437f7d8f5d5f8b11d88594a1c070b8e6f056008))
* Forget running sessions after an unauthorized event stream ([#114](https://github.com/beppe2880/opencode-mobile/issues/114)) ([d1af950](https://github.com/beppe2880/opencode-mobile/commit/d1af95032c5ecedad42f66a0a7768d47ae0d42af))
* Pause hidden chat polling, hidden terminal traffic and offline reconnects ([#112](https://github.com/beppe2880/opencode-mobile/issues/112)) ([56a9e91](https://github.com/beppe2880/opencode-mobile/commit/56a9e916bb4d491d582f04b032914ceffaf25e4e))
* **sessions:** Clear the chat pane after switching servers ([#100](https://github.com/beppe2880/opencode-mobile/issues/100)) ([10e0495](https://github.com/beppe2880/opencode-mobile/commit/10e04956266c33e7e9fa6a092505ca7751cf1896))
* **sessions:** Show the hidden session list on Back ([#116](https://github.com/beppe2880/opencode-mobile/issues/116)) ([e545ca8](https://github.com/beppe2880/opencode-mobile/commit/e545ca813986d81f0ea78f35a6aff3d3a5e6742b))


### Documentation

* Sign iOS simulator builds ad hoc so the Keychain works ([#121](https://github.com/beppe2880/opencode-mobile/issues/121)) ([00e8640](https://github.com/beppe2880/opencode-mobile/commit/00e8640e6c288a5feccd45ff99fb69c8da863dce))

## [0.9.0](https://github.com/beppe2880/opencode-mobile/compare/v0.8.0...v0.9.0) (2026-10-27)


### Features

* **chat:** Add MCP status and connection controls ([#91](https://github.com/beppe2880/opencode-mobile/issues/91)) ([fb5de87](https://github.com/beppe2880/opencode-mobile/commit/fb5de8762874497ee1a5c1d9a1b94bf1e55bae09))
* **chat:** Follow the agent's work live ([#72](https://github.com/beppe2880/opencode-mobile/issues/72)) ([9d25372](https://github.com/beppe2880/opencode-mobile/commit/9d2537289366fe62fe2f768983d95386c07350c4))
* **settings:** Add output, refresh, text size and reset options ([#75](https://github.com/beppe2880/opencode-mobile/issues/75)) ([50fae75](https://github.com/beppe2880/opencode-mobile/commit/50fae75ed2edb535efada1097e49149c5657e936))
* **terminal:** Show the keyboard when opening the terminal ([#79](https://github.com/beppe2880/opencode-mobile/issues/79)) ([5b334d8](https://github.com/beppe2880/opencode-mobile/commit/5b334d8f0fbb31b33c1b16c0dae9933070354920))


### Bug fixes

* **chat:** Keep reading position stable while streaming ([#93](https://github.com/beppe2880/opencode-mobile/issues/93)) ([4bf3fad](https://github.com/beppe2880/opencode-mobile/commit/4bf3fada4783a62004ea401fa27678fafe0e0977))
* **connect:** Drop pasted line breaks from passwords ([#85](https://github.com/beppe2880/opencode-mobile/issues/85)) ([246c26d](https://github.com/beppe2880/opencode-mobile/commit/246c26de04fbdc11507386592d2d4651a6ff63b3))
* **connect:** Keep whitespace in password fields ([#53](https://github.com/beppe2880/opencode-mobile/issues/53)) ([04dd59d](https://github.com/beppe2880/opencode-mobile/commit/04dd59dbea6ec3dacde01ccd986b2a37fca47cb7))
* **sessions:** Forget sessions deleted on another device ([#87](https://github.com/beppe2880/opencode-mobile/issues/87)) ([f0eba70](https://github.com/beppe2880/opencode-mobile/commit/f0eba70b1a2722df1638b0e0ff396f6fc4b0d1cb))
* **sessions:** Remove deleted sessions from cached lists ([#81](https://github.com/beppe2880/opencode-mobile/issues/81)) ([5abb58d](https://github.com/beppe2880/opencode-mobile/commit/5abb58de13aa82ea8fe60dd4d87c2100d0f4ddd2))
* **sessions:** Settle the row back when a swipe delete is cancelled ([#83](https://github.com/beppe2880/opencode-mobile/issues/83)) ([49a415e](https://github.com/beppe2880/opencode-mobile/commit/49a415e4bcdd6e07fb474f14b940d32cca0ffadb))
* **terminal:** Restore touch scrolling in the terminal ([#80](https://github.com/beppe2880/opencode-mobile/issues/80)) ([84d9663](https://github.com/beppe2880/opencode-mobile/commit/84d96635676e75f071117a686f8684d479cc7c78))

## [0.8.0](https://github.com/beppe2880/opencode-mobile/compare/v0.7.0...v0.8.0) (2026-10-22)


### Features

* Add a home screen widget with running and recent sessions ([#67](https://github.com/beppe2880/opencode-mobile/issues/67)) ([40210e9](https://github.com/beppe2880/opencode-mobile/commit/40210e984ceaf77c078c6d86ff292572d936aca5))
* Add a read-only file viewer ([#69](https://github.com/beppe2880/opencode-mobile/issues/69)) ([39a54f6](https://github.com/beppe2880/opencode-mobile/commit/39a54f63ecb8f58306a750db6b75d89ce1428eee))
* Add a terminal through the PTY WebSocket ([#66](https://github.com/beppe2880/opencode-mobile/issues/66)) ([a48fc61](https://github.com/beppe2880/opencode-mobile/commit/a48fc611bd1870ac5fbb9fef37f0442ad995031a))


### Bug fixes

* **chat:** Show the compaction summary in the transcript ([#64](https://github.com/beppe2880/opencode-mobile/issues/64)) ([74b4003](https://github.com/beppe2880/opencode-mobile/commit/74b400362eb5bd564f64d10004d2e784c57621d4))

## [0.7.0](https://github.com/beppe2880/opencode-mobile/compare/v0.6.0...v0.7.0) (2026-10-21)


### Features

* **chat:** Dictate prompts with the microphone ([#39](https://github.com/beppe2880/opencode-mobile/issues/39)) ([aeb2ead](https://github.com/beppe2880/opencode-mobile/commit/aeb2ead6a7c8cfea6f07477caa3fd4742d293144))


### Bug fixes

* **chat:** Keep prompt image positions when a payload is missing ([#57](https://github.com/beppe2880/opencode-mobile/issues/57)) ([4684d8d](https://github.com/beppe2880/opencode-mobile/commit/4684d8dbbee8b2e8e9717693404fb3a52f7b7797))
* **chat:** Keep reverted messages gone when the revert is committed ([#44](https://github.com/beppe2880/opencode-mobile/issues/44)) ([4679e22](https://github.com/beppe2880/opencode-mobile/commit/4679e222e5bec73774f78057e8aaaede2ac1b338))
* **chat:** Keep tool row keys unique when call ids repeat ([#62](https://github.com/beppe2880/opencode-mobile/issues/62)) ([4312222](https://github.com/beppe2880/opencode-mobile/commit/43122220baf90e2b2aca749d18bd7440a92d581a))
* **chat:** Re-enable stop after a reconnect loses the execution end ([#51](https://github.com/beppe2880/opencode-mobile/issues/51)) ([9efd2d0](https://github.com/beppe2880/opencode-mobile/commit/9efd2d0c963ce47ec6918aae676fcffa7f80e023))
* **connect:** Re-check the camera permission when the scanner resumes ([#45](https://github.com/beppe2880/opencode-mobile/issues/45)) ([f8c1487](https://github.com/beppe2880/opencode-mobile/commit/f8c14870d9a72014f8de73c263cc4d409c7d351a))
* **data:** Keep the cached session in sync after rename and delete ([#55](https://github.com/beppe2880/opencode-mobile/issues/55)) ([4adf274](https://github.com/beppe2880/opencode-mobile/commit/4adf274e441871826e5fbf98b1672a92e209cb67))
* **data:** Make the sample data mode start and cover every screen ([#36](https://github.com/beppe2880/opencode-mobile/issues/36)) ([f18baa6](https://github.com/beppe2880/opencode-mobile/commit/f18baa6b7889406118da44a699a127f845bbd926))
* **data:** Start empty when the server store cannot be read ([#47](https://github.com/beppe2880/opencode-mobile/issues/47)) ([20c517a](https://github.com/beppe2880/opencode-mobile/commit/20c517a6c8a19212abd77bef0ed831cfba4a1cb4))
* Drop finished refresh jobs from the monitor ([#49](https://github.com/beppe2880/opencode-mobile/issues/49)) ([fcd02f5](https://github.com/beppe2880/opencode-mobile/commit/fcd02f5970b7bacb103cfcb8d912adfc4fcef406))


### Documentation

* Add demo GIFs to the README ([#37](https://github.com/beppe2880/opencode-mobile/issues/37)) ([8ae46f7](https://github.com/beppe2880/opencode-mobile/commit/8ae46f77ae2d4db30b58fa9f117d1b7abde8215c))

## [0.6.0](https://github.com/beppe2880/opencode-mobile/compare/v0.5.0...v0.6.0) (2026-10-18)


### Features

* **settings:** Show usage statistics ([#35](https://github.com/beppe2880/opencode-mobile/issues/35)) ([a1eadd7](https://github.com/beppe2880/opencode-mobile/commit/a1eadd7df526e0ac35d3ef12726ae86c04c09a5d))


### Documentation

* Remove the demo video from the README ([#25](https://github.com/beppe2880/opencode-mobile/issues/25)) ([eceaea9](https://github.com/beppe2880/opencode-mobile/commit/eceaea9b1dfb2d1ad7118f0346b95508096f90f5))

## [0.5.0](https://github.com/beppe2880/opencode-mobile/compare/v0.4.0...v0.5.0) (2026-10-17)


### Features

* **settings:** Choose which kinds of notifications to get ([#22](https://github.com/beppe2880/opencode-mobile/issues/22)) ([fa2a825](https://github.com/beppe2880/opencode-mobile/commit/fa2a825f100a0f79e0e5c0432e22012734af4f88))


### Bug fixes

* **chat:** Undo prompts older than the loaded history and prompts with only images ([#24](https://github.com/beppe2880/opencode-mobile/issues/24)) ([823ae3a](https://github.com/beppe2880/opencode-mobile/commit/823ae3a45401e0b6893e6c4873fef4f1997d22f4))

## [0.4.0](https://github.com/beppe2880/opencode-mobile/compare/v0.3.0...v0.4.0) (2026-10-17)


### Features

* **chat:** Run ! shell commands from the composer ([#19](https://github.com/beppe2880/opencode-mobile/issues/19)) ([35e60e6](https://github.com/beppe2880/opencode-mobile/commit/35e60e628147308501f4a7cddaed3b469539cb93))
* **chat:** Show queued prompts and let them be sent now, edited or removed ([#20](https://github.com/beppe2880/opencode-mobile/issues/20)) ([38e0d01](https://github.com/beppe2880/opencode-mobile/commit/38e0d01ae7b88147ad9f5e1b77078fb6b7ada319))
* **chat:** Show the files a session changed with their diffs ([#18](https://github.com/beppe2880/opencode-mobile/issues/18)) ([4aaf04c](https://github.com/beppe2880/opencode-mobile/commit/4aaf04cd5bfc6d8e4c39132c122dea45d3984839))
* Notify pending permissions and finished sessions ([#17](https://github.com/beppe2880/opencode-mobile/issues/17)) ([e0336d2](https://github.com/beppe2880/opencode-mobile/commit/e0336d26c02bb1d63983abb3c110e0ad933c92d7))


### Documentation

* Add a demo video and GIF to the README ([#15](https://github.com/beppe2880/opencode-mobile/issues/15)) ([765ee28](https://github.com/beppe2880/opencode-mobile/commit/765ee2824a948092823e23074ac1b9deab5bddf7))

## 0.3.0 (2026-10-16)

First public release. Earlier versions were developed privately; their notes are kept below.

### Features

* **chat:** Fork a session from a message, like the OpenCode TUI.
* **chat:** Add the `/fork` command to copy the whole session.

## 0.2.0 (2026-10-15)

### Features

* **connect:** Find OpenCode servers on the local network.
* **connect:** Warn before sending credentials over plain HTTP to a public address.
* **data:** Cache session lists per server and recover dead connections.
* **ui:** Add nine interface languages and Arabic RTL support.

### Bug fixes

* **connect:** Show the pairing command inline and highlighted.
* **release:** Refuse debug-signed release builds and verify the certificate.

## 0.1.0 (2026-10-15)

* First release: pairing by QR code, link or password, live sessions and chat, agent and
  model switching, permissions and questions, local transcript cache, signed APKs.
