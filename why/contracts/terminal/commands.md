# Interactive commands

Passbird reads a compact command and its optional parameter as one input
line. The [command catalog and usage guide](../../../README.md#usage) specify
the documented forms and their effects, including the command variants for
Nests, Proteins, Yolks, Favorites and Memory. Built-in help exposes the supported
command families.

- Normal password listings show EggIds. A request to copy or view a password
  discloses that password through the selected output channel.
- When configured, destructive changes and import overwrites require an
  explicit confirmation. Empty or declined confirmation leaves the affected
  data unchanged. Secure prompts abort when hidden input is required and
  unavailable.
- `.` replays the original line of the last valid non-repeat command. Aborting
  or failing during execution leaves the command available for retry.
  Unrecognized or syntactically invalid lines do not replace the history.
  On replay, the command prompts again for any answers it needs.
- Guided use starts with the configured login if available, continues with the
  password and offers the Yolk if available. Enter remains available regardless
  of system hotkey support.

Patch and minor releases preserve documented forms, effects, and
safety-relevant input and confirmation rules. Human-facing wording and layout
can evolve while retaining the same available actions and security meaning.
