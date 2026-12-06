# Brilliant design

This folder is a [Brilliant](https://brilliant.design) project. To edit it, open the folder in the
Brilliant app. Each `.bl` file is one canvas. Edit the canvases in the app, not as text, because the
app overwrites the files.

## Structure

The Kotlin paths below leave out the `fi/tuska/beerclock` folders, as the code does. The paths start
at `shared/src/commonMain/kotlin/`.

- `Styles/default.ds`: the theme. It holds the design tokens for the light and dark modes.
- `Components/`: the master components. Each canvas matches a folder of UI components in the code:
  - `Components` holds the components in `ui/components/`.
  - `Layout` holds the app bars, the bottom navigation and the menu in `ui/layout/`.
  - `Primitives` holds the buttons, chips, and other parts that have no component of their own in the
    code, such as the Material 3 components that the app uses as they are.
- `Screens/`: one canvas per screen in `screens/`, such as `today/HomeScreen.kt`. Each screen is a
  master component, 390 wide. Its dark version and its other states, such as an open dialog, are
  instances of it, so they stay in sync with the light version.
- `Social`: the social preview images for GitHub and LinkedIn. The exported images are in
  `assets/social/` at the repo root.
- `Assets/`: the images that the canvases use, such as the app screenshots and sample drink photos.
- `Explorations/`: design explorations, such as alternatives for a new feature. They are not kept in
  sync with the code and aren't a source for it.

## Images

To replace an image in `Assets/`, save it under a new name. Brilliant caches images by path, so a
new file under an old name keeps showing the old image.

## Keeping the design and the code in sync

The design follows the code by name:

- The token `color.X` is the Material 3 color role `X`, such as `color.primaryContainer`. Its light
  and dark values are `md_theme_light_X` and `md_theme_dark_X` in `ui/theme/Color.kt`. On Android
  12 and later the app uses the dynamic colors of the device instead, so the theme shows the colors
  on iOS and on older Android versions.
- A master component has the same name as its composable in the code. Its variant axes match the
  parameters or the states that change how it looks.
- The sample texts are the texts of the app, from `localization/EnStrings.kt`. The Finnish texts are
  in `localization/FiStrings.kt`.

When you change a color, a component, or a screen in the code, change the design to match, and the
other way round.
