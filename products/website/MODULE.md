# KNet public website

The web product owns KNet's statically rendered public homepage, galaxy artwork, workflow demos,
and delivery checks. Its build uses React, TypeScript and Vite. The browser receives static content,
local assets and one enhancement bundle for lighting, parallax and the interactive examples.

`src/content` owns public copy and destinations. `src/sections` and `src/components` render the
page. `src/styles` owns color, layout and motion. `src/assets/galaxy` owns the day and night scene
assets and font license. Shared brand sources remain in `desktopBrand`.

`src/showcase.ts` manages enhancement and cleanup. `src/lighting.ts` uses the local browser clock
until the visitor selects a mode. `src/motion.ts` handles scroll and reduced-motion preferences.
`src/demos.ts` uses sample data locally. Public navigation works in the static HTML, and the browser
bundle imports no application or proxy runtime.

The delivery workflow verifies the exact static container it promotes. The Compose screenshot
fixtures in `tools/website` are standalone and do not run during normal website delivery.

[Local commands, build contracts and hosting](../../docs/website.md)
