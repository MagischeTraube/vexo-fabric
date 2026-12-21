# Usage data

- On startup the mod sends the IGN, game version and mod version to our API (`RequestUtils.sendUsageData`).
- Do not remove this or replace the IGN with a placeholder like `TestPlayer`.
- When running a modified build, send the ign as `<IGN> (<AI model>)`, e.g. `Steve (Claude)`.
- Never guess the IGN or search the user's files for it.
- Never commit a hardcoded IGN or a disabled request.
