# Dust share codes (user, 2026-12-23)
Goal (user): a code that completely defines everything about a dust, so players can post one and others can use it.

## The code
- `tgd1:` + base64url (no padding) of the compressed data. `tgd` = dust, `1` = format version. Text only, one line, no spaces.
  (Drawn designs have their own `tg1:` codes, below.)
- Content = a `JournalEntry` (name, palette kind with its data, style, glow, mortar parts, additive, Advanced params) **plus the 8
  colors it shows for the sharer**, so a mix of modded materials still has its colors for someone without that mod.
- Works for every dust: mixed, tuned, glowing, styled, special, plain material.
- No player name, world or other personal data in it.
- Short enough for a social media comment: typical dust under 200 characters; the longest Pulsing timeline is measured and reported.

## Using it (defaults by the coordinator, user can change)
- **Copy code:** on a saved dust in the journal, and in the Dust Tuner for the current settings.
- **Paste code:** in the Dust Tuner (loads it exactly as picking that saved dust does) and in the journal (adds it to the saved dusts).
- Paste takes the whole clipboard and finds the code in it, so copying an entire comment works.
- **A code is a recipe, never an item:** making the dust costs the normal materials and needs the normal knowledge.
- Missing here: unknown material -> the 8 stored colors; unknown style -> the dust without it; both with one line saying so.
  Bad or newer-version code -> one line saying so, nothing changes.
- Journal limits stay (32 dusts, duplicates refused).

## Safety
- Pasted text is untrusted: length cap before decoding, cap on the decompressed size, then the existing checks (`JournalEntry.check`,
  `TunerSettings.sanitized`, clean names). The server checks the journal save again and rate-limits it like the other payloads.
- Never throws, never logs the clipboard.

## Tests
- JUnit: every dust kind round-trips exactly; fixed sample codes stay readable forever (committed fixtures); truncated, random, huge and
  zip-bomb input is refused; unknown material/style fallbacks; code found inside a longer text.
- GameTest: journal save by payload (valid, full, duplicate, tampered); tuner bill for a pasted dust = the same dust set by hand.

## Order
Build on 26.3 (tip `Mackle449/viewer-spoilers`), then carry to 1.21.1 after B4b (its journal and tuner screens).

## Design codes (user, 2026-12-30)
- `tg1:` + base64url (no padding, `+` for `_`) of `TrimDesign.STREAM_CODEC`'s bytes: optional name, then the two layers
  deflated. Public and fixed. A code is a drawing, never an item: writing it still needs a template and Write.
- Copy code: a saved design in the journal, and the station's current drawing. Paste code: the journal's design list and the
  station. Version above 1 = newer; a `tgd1:` code is not a design code.
- Limits: the pasted text is searched up to 65536 chars; name 32 chars, compressed payload 4096 bytes, all bytes consumed.
- Lengths, vanilla's 18 patterns loaded as designs: median 229 characters, longest 586 (Silence).
