---
name: app-icons
description: Drawing and replacing colored vector icons of WhereIsMyMoney (account, category and similar ic_*.xml drawables) and checking them in the icon preview file. Use when asked to draw, redraw, replace or fix an icon, its shadows, outlines or details.
---

# Drawing app icons

## Format

Icons are Android VectorDrawable files in `app/src/main/res/drawable`.

- Canvas: `android:viewportWidth="64"`, `android:viewportHeight="64"`, size `512dp` like the other icons
  (Android Studio warns about the size, the other icons use it too).
- Transparent background: no background shape, the app draws its own colored circle behind account icons.
- Style: flat, colorful, Material palette colors, 2-3 tones of one color for light and shade, no gradients.
- Keep the shapes readable at 36dp: the icon is shown that small inside a 54dp circle on the accounts screen.
- Text in logos (e.g. AMERICAN EXPRESS) is drawn with paths; letters as strokes in a fixed cell,
  each letter clipped by its cell (`clip-path`), so diagonal strokes end flat on the baseline.

Names: account icons are `ic_acc_<name>.xml`, numbered variants `ic_acc_<name>1`, `ic_acc_<name>2`...
A new account icon appears in the icon picker only after its name is added to `ACCOUNT_ICON_NAMES`
in `model/defaults/AccountIcons.kt`.
Category icons are `ic_exp_<name>.xml`; a new one goes into `EXPENSE_ICON_NAMES` in `model/defaults/ExpenseIcons.kt`.
That list is grouped by theme, each group starts with a `// <Theme>` comment: add the icon to the group it fits.

## Drawing techniques

- Strokes: `strokeWidth`, `strokeColor`, `strokeLineCap="round"`, `strokeLineJoin="round"` for lines and arrows.
- An arrow is a line plus a filled triangle head, the head is computed along the direction of the last segment.
- Details inside a shape (coin edges, stripes, shadows) must not go outside of it: put them into
  `<group>` with `<clip-path android:pathData="..."/>` equal to the outline of the shape.
  A stroke on the edge of a shape otherwise sticks out by half of its width.
- Connected lines (e.g. chart axes) are one path (`M4,6V59.5H60`) with round join,
  not separate shapes: separate shapes leave a step in the corner.
- Rotated details (banknotes): `<group android:rotation="-14" android:pivotX="..." android:pivotY="...">`.
- Light shapes on a white background (paper, receipts) get a thin gray outline to stay visible.

## Replacing existing icons

- Write the new content into the existing file with the file editing tool, the name stays the same,
  so the new picture appears everywhere the icon is used.
- The previous version stays in git: `git checkout -- app/src/main/res/drawable/<name>.xml` brings it back.
- When the icons were drawn as `<name>_1` copies first, compare the contents before removing the copies.

## Preview

File: `app/src/main/java/ru/glockapps/whereismymoney/preview/IconsPreview.kt`. Never delete it.

- `IconsPreview`: icons from the `iconsToPreview` list, large on white and inside the account circle.
  Put the icons being drawn into this list.
- `AllAccountIconsPreview`: all icons from `ACCOUNT_ICON_NAMES` as in the icon picker.

Steps:

1. Put the icons into `iconsToPreview`.
2. Render `IconsPreview` (and `AllAccountIconsPreview` to compare with the other icons) in Android Studio.
3. Check both sizes: details at 150dp, readability and contrast at 36dp inside the circle.

Do not build the project after adding or changing an icon.

The preview can return two images: the first one is the current version, the second one comes from
the Android Studio cache. If the preview fails with `NoSuchMethodError` after a change of a class,
the cache is stale: render a composable that doesn't use the changed class.
