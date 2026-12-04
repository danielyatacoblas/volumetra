# Accessibility

Volumetra is meant to be usable with TalkBack, with large fonts and with animations turned off.
This page lists what the app does and how to check it by hand.

## What was done

### Labels
- Every icon button has a localized label: the settings button on Home ("Settings" / "Ajustes") and the back button in Settings ("Back" / "Volver").
- The parcel photo on the ticket is described ("Parcel photo" / "Foto del paquete"); the synthetic demo scene is described as well.
- Decorative graphics have no semantics, so TalkBack skips them: the isometric box illustration, the history thumbnails (the card text already says what the parcel is), the status dots and the pager dots.

### Readouts
- The measurement readout (L × W × H, volume and volumetric weight) is one item. TalkBack reads it in a fixed order, built from the measured values rather than the animated ones: "40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms volumetric" (Spanish: "40,0 por 30,2 por 20,1 centímetros, 4,86 kilogramos de peso volumétrico").
- Ticket rows ("Length, 40.0 cm"), history totals, device-check rows and license entries are each read as one item.

### Live announcement
- When a measurement becomes stable, a polite live region speaks the readout once. Its text changes only on that transition, so new camera frames do not trigger new announcements.

### Structure and state
- Screen titles are headings (Home, Settings, History, About, the onboarding pages, the ticket summary and its volumetric-weight section), so TalkBack's heading navigation jumps between them.
- Status pills ("Pending", "Exported", the guidance pill) expose their text as the state of the item.
- Segmented chips (theme, language, divisor, forced accelerator) are radio buttons with a selected state.
- The onboarding pager says "Page 1 of 3".
- The HUD chip that opens the performance overlay is a button with the action label "Show performance details".

### Touch targets
- Everything tappable is at least 48 dp: buttons, icon buttons, each segmented chip, the "About" and "No AR" text links and the HUD chip.

### Font scale
- No fixed height holds text. The remaining fixed heights hold only the illustration or the photo.
- Rows that could overflow wrap instead: the measure HUD, the divisor and confidence row, the result buttons, the ticket buttons, the volume and weight chip and the history card details.
- The readout headline and its "cm" unit are a single text, so a large font wraps the line instead of pushing the unit off screen.
- The history totals no longer cut values to one line.
- Onboarding pages scroll when the text is taller than the screen.

### Reduced motion
- If `Settings.Global.ANIMATOR_DURATION_SCALE` is 0 (Developer options → Animator duration scale → Animation off, or Accessibility → Remove animations), the theme switches without a cross-fade, the onboarding illustration is drawn complete, the measurement numbers jump to their value and screen changes do not fade.

## Automated checks

`app/src/androidTest/.../AccessibilityTest.kt` (Compose UI tests, run with `./gradlew :app:connectedDebugAndroidTest`):

- `readoutIsReadAsOneDescription`: the merged readout description.
- `stableMeasurementIsAnnouncedOncePolitely`: polite live region, set when the measurement becomes stable and not changed by later frames.
- `settingsHasLabelsHeadingsAndLargeTargets`: back button label, heading, 48 dp chips.
- `homeSettingsButtonHasLabel`: settings button label and size, Home heading.
- `ticketRowsAreMergedAndStatusIsAState`: merged ticket row and status state.

JVM tests in `core/designsystem` (`A11yTest`) cover the readout text in English and Spanish and the reduced-motion check.

## Testing by hand

### TalkBack
1. Settings → Accessibility → TalkBack → on. Swipe right and left to move, double-tap to activate.
2. Home: swipe through. The title is announced as a heading; the settings button says "Settings, button".
3. Tap "See demo". Swipe to the result card and wait: when the measurement is stable you hear the readout once, for example "40.0 by 30.2 by 20.1 centimetres, 4.86 kilograms volumetric". Keep the phone still: it is not repeated.
4. Swipe to the divisor chips: each is announced as a radio button and says whether it is selected.
5. Save, then on the ticket swipe through: each row is one item ("Length, 40.0 cm"), and the status pill says "Pending".
6. Use the reading controls (swipe up then down) set to "Headings" to jump between titles.

### Large font
1. Settings → Display → Font size: largest. On the emulator: `adb shell settings put system font_scale 2.0` (reset with `1.0`).
2. Go through Onboarding, Home, the demo, the ticket, History and Settings. Text should wrap, rows should break onto a second line and nothing should be cut off. Onboarding pages scroll.

### Reduced motion
1. Developer options → Animator duration scale → Animation off, or `adb shell settings put global animator_duration_scale 0` (reset with `1`).
2. Restart the app. Change the theme in Settings: it switches at once. The onboarding illustration appears complete.
